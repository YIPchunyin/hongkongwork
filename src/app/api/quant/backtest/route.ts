import { NextRequest, NextResponse } from 'next/server';
import { requireAuth } from '@/lib/apiAuth';
import { fetchDailyBars } from '@/lib/stockData';
import { runBacktest, type StrategyId } from '@/lib/quant';

export const dynamic = 'force-dynamic';

const STRATEGIES: StrategyId[] = ['ma_cross', 'rsi', 'momentum', 'bollinger'];
const RANGES = ['1y', '2y', '5y', '10y', 'max'];

/** 跑一次回测 */
export async function POST(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    const body = await request.json();
    const code = String(body.code || '').trim();
    const range = String(body.range || '5y');
    const strategy = String(body.strategy || 'ma_cross') as StrategyId;
    const params = body.params && typeof body.params === 'object' ? body.params : {};

    if (!/^\d{4,5}$/.test(code)) {
      return NextResponse.json({ success: false, error: '股票代码应该是 4-5 位数字' }, { status: 400 });
    }
    if (!RANGES.includes(range)) {
      return NextResponse.json({ success: false, error: '时间范围不对' }, { status: 400 });
    }
    if (!STRATEGIES.includes(strategy)) {
      return NextResponse.json({ success: false, error: '策略不存在' }, { status: 400 });
    }

    const bars = await fetchDailyBars(code, range);
    const result = runBacktest(bars, strategy, params);

    return NextResponse.json({
      success: true,
      data: {
        code,
        strategy,
        params,
        result,
        barsCount: bars.length,
        lastDate: bars[bars.length - 1].date,
        lastPrice: bars[bars.length - 1].adjClose,
      },
    });
  } catch (error) {
    console.error('回测失败:', error);
    const message = error instanceof Error ? error.message : '未知错误';
    return NextResponse.json({ success: false, error: '回测失败：' + message }, { status: 502 });
  }
}
