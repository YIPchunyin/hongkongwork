import { NextRequest, NextResponse } from 'next/server';
import connectDB from '@/lib/mongodb';
import StockWatch from '@/lib/models/StockWatch';
import { requireAuth } from '@/lib/apiAuth';
import { fetchDailyBars } from '@/lib/stockData';
import { latestSignals, type DailySignal } from '@/lib/quant';

export const dynamic = 'force-dynamic';

interface WatchItem {
  symbol: string;
  code: string;
  name: string;
}

const chunk = <T,>(arr: T[], size: number): T[][] => {
  const out: T[][] = [];
  for (let i = 0; i < arr.length; i += size) out.push(arr.slice(i, i + size));
  return out;
};

/** 对自选股逐个算最新技术信号 */
export async function GET(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    await connectDB();
    const doc = await StockWatch.findOne({ userId: auth.payload.userId }).lean();
    const items: WatchItem[] = (doc?.items || []).map((i: any) => ({
      symbol: String(i.symbol),
      code: String(i.code),
      name: String(i.name || ''),
    }));

    if (items.length === 0) {
      return NextResponse.json({ success: true, data: { items: [] } });
    }

    const rows: {
      symbol: string;
      code: string;
      name: string;
      signal: DailySignal | null;
      error?: string;
    }[] = [];

    // 每次并发 4 个，防止把行情源打爆
    for (const group of chunk(items, 4)) {
      const settled = await Promise.allSettled(
        group.map(async (item) => {
          const bars = await fetchDailyBars(item.code, '2y');
          return { item, signal: latestSignals(bars) };
        })
      );
      for (const s of settled) {
        if (s.status === 'fulfilled') {
          rows.push({
            symbol: s.value.item.symbol,
            code: s.value.item.code,
            name: s.value.item.name,
            signal: s.value.signal,
          });
        } else {
          const item = group[settled.indexOf(s)];
          rows.push({ symbol: item.symbol, code: item.code, name: item.name, signal: null, error: '行情源暂时拿不到' });
        }
      }
    }

    return NextResponse.json({
      success: true,
      data: { items: rows, updatedAt: new Date().toISOString() },
    });
  } catch (error) {
    console.error('信号计算失败:', error);
    return NextResponse.json({ success: false, error: '信号计算失败' }, { status: 502 });
  }
}
