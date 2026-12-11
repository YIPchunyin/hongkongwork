import { NextRequest, NextResponse } from 'next/server';
import connectDB from '@/lib/mongodb';
import StockWatch from '@/lib/models/StockWatch';
import { requireAuth } from '@/lib/apiAuth';
import { fetchQuotes } from '@/lib/stockQuote';

export const dynamic = 'force-dynamic';

const MAX_ITEMS = 50;
const SYMBOL_RE = /^\d+\.\d{4,6}$/;

/** 自选股列表 + 实时报价 */
export async function GET(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    await connectDB();
    const doc = await StockWatch.findOne({ userId: auth.payload.userId }).lean();
    const items = (doc?.items || []).map((i: any) => ({
      symbol: String(i.symbol),
      code: String(i.code),
      name: String(i.name || ''),
    }));

    if (items.length === 0) {
      return NextResponse.json({
        success: true,
        data: { items: [], updatedAt: new Date().toISOString() },
      });
    }

    const quotes = await fetchQuotes(items);
    return NextResponse.json({
      success: true,
      data: { items: quotes, updatedAt: new Date().toISOString() },
    });
  } catch (error) {
    console.error('获取自选股失败:', error);
    return NextResponse.json({ success: false, error: '行情获取失败，稍后再试' }, { status: 502 });
  }
}

/** 加入自选 */
export async function POST(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    const body = await request.json();
    const symbol = String(body.symbol || '');
    const code = String(body.code || '');
    const name = String(body.name || '').slice(0, 40);

    if (!SYMBOL_RE.test(symbol) || !/^\d{4,6}$/.test(code)) {
      return NextResponse.json({ success: false, error: '股票代码不正确' }, { status: 400 });
    }

    await connectDB();
    const doc = await StockWatch.findOne({ userId: auth.payload.userId });

    if (!doc) {
      await StockWatch.create({ userId: auth.payload.userId, items: [{ symbol, code, name }] });
    } else {
      if (doc.items.some((i) => i.symbol === symbol)) {
        return NextResponse.json({ success: true, data: { duplicated: true } });
      }
      if (doc.items.length >= MAX_ITEMS) {
        return NextResponse.json({ success: false, error: `最多只能加 ${MAX_ITEMS} 只` }, { status: 400 });
      }
      doc.items.push({ symbol, code, name });
      await doc.save();
    }

    return NextResponse.json({ success: true });
  } catch (error) {
    console.error('加入自选股失败:', error);
    return NextResponse.json({ success: false, error: '保存失败' }, { status: 500 });
  }
}

/** 移出自选 */
export async function DELETE(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    const symbol = new URL(request.url).searchParams.get('symbol') || '';
    if (!SYMBOL_RE.test(symbol)) {
      return NextResponse.json({ success: false, error: '参数不正确' }, { status: 400 });
    }

    await connectDB();
    await StockWatch.updateOne(
      { userId: auth.payload.userId },
      { $pull: { items: { symbol } } }
    );
    return NextResponse.json({ success: true });
  } catch (error) {
    console.error('移除自选股失败:', error);
    return NextResponse.json({ success: false, error: '删除失败' }, { status: 500 });
  }
}
