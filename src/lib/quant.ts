/** 量化策略引擎：指标、信号、回测。只做研究，不做实盘。 */

export interface Bar {
  date: string;
  open: number;
  high: number;
  low: number;
  close: number;
  adjClose: number;
  volume: number;
}

export type StrategyId = 'ma_cross' | 'rsi' | 'momentum' | 'bollinger';

export interface StrategyParams {
  fast?: number;
  slow?: number;
  period?: number;
  buyBelow?: number;
  sellAbove?: number;
  lookback?: number;
  mult?: number;
}

export interface Trade {
  entryDate: string;
  exitDate: string | null;
  entryPrice: number;
  exitPrice: number | null;
  pnlPct: number | null;
}

export interface BacktestResult {
  equity: { date: string; value: number }[];
  benchmark: { date: string; value: number }[];
  signals: { date: string; action: 'buy' | 'sell' }[];
  trades: Trade[];
  metrics: {
    totalReturn: number;
    annualReturn: number;
    maxDrawdown: number;
    winRate: number;
    tradeCount: number;
    sharpe: number;
    volatility: number;
    benchmarkReturn: number;
    days: number;
  };
}

/** 简单移动平均，前面 period-1 个为 null */
export function sma(values: number[], period: number): (number | null)[] {
  const out: (number | null)[] = new Array(values.length).fill(null);
  let sum = 0;
  for (let i = 0; i < values.length; i++) {
    sum += values[i];
    if (i >= period) sum -= values[i - period];
    if (i >= period - 1) out[i] = sum / period;
  }
  return out;
}

/** Wilder RSI */
export function rsi(values: number[], period: number): (number | null)[] {
  const out: (number | null)[] = new Array(values.length).fill(null);
  if (values.length <= period) return out;
  let gain = 0;
  let loss = 0;
  for (let i = 1; i <= period; i++) {
    const d = values[i] - values[i - 1];
    if (d >= 0) gain += d;
    else loss -= d;
  }
  let avgGain = gain / period;
  let avgLoss = loss / period;
  out[period] = avgLoss === 0 ? 100 : 100 - 100 / (1 + avgGain / avgLoss);
  for (let i = period + 1; i < values.length; i++) {
    const d = values[i] - values[i - 1];
    avgGain = (avgGain * (period - 1) + Math.max(d, 0)) / period;
    avgLoss = (avgLoss * (period - 1) + Math.max(-d, 0)) / period;
    out[i] = avgLoss === 0 ? 100 : 100 - 100 / (1 + avgGain / avgLoss);
  }
  return out;
}

/** 布林带 */
export function bollinger(
  values: number[],
  period: number,
  mult: number
): { mid: number | null; upper: number | null; lower: number | null }[] {
  const mid = sma(values, period);
  return values.map((_, i) => {
    if (mid[i] === null || i < period - 1) return { mid: null, upper: null, lower: null };
    let variance = 0;
    for (let j = i - period + 1; j <= i; j++) {
      variance += Math.pow(values[j] - (mid[i] as number), 2);
    }
    const sd = Math.sqrt(variance / period);
    return { mid: mid[i], upper: (mid[i] as number) + mult * sd, lower: (mid[i] as number) - mult * sd };
  });
}

/** 每个 bar 的期望持仓（在下一根生效，避免未来函数）：1 持仓，0 空仓 */
function desiredPosition(
  bars: Bar[],
  strategy: StrategyId,
  p: StrategyParams
): number[] {
  const closes = bars.map((b) => b.close);
  const n = bars.length;
  const out = new Array(n).fill(0);

  if (strategy === 'ma_cross') {
    const fast = sma(closes, p.fast || 5);
    const slow = sma(closes, p.slow || 20);
    for (let i = 0; i < n; i++) {
      if (fast[i] !== null && slow[i] !== null) out[i] = (fast[i] as number) > (slow[i] as number) ? 1 : 0;
    }
    return out;
  }

  if (strategy === 'rsi') {
    const r = rsi(closes, p.period || 14);
    const buyBelow = p.buyBelow ?? 30;
    const sellAbove = p.sellAbove ?? 70;
    let holding = 0;
    for (let i = 0; i < n; i++) {
      const v = r[i];
      if (v === null) {
        out[i] = holding;
        continue;
      }
      if (holding === 0 && v <= buyBelow) holding = 1;
      else if (holding === 1 && v >= sellAbove) holding = 0;
      out[i] = holding;
    }
    return out;
  }

  if (strategy === 'momentum') {
    const lookback = p.lookback || 20;
    let holding = 0;
    for (let i = 0; i < n; i++) {
      if (i >= lookback) {
        const ret = closes[i] / closes[i - lookback] - 1;
        if (holding === 0 && ret > 0) holding = 1;
        else if (holding === 1 && ret < 0) holding = 0;
      }
      out[i] = holding;
    }
    return out;
  }

  if (strategy === 'bollinger') {
    const bands = bollinger(closes, p.period || 20, p.mult || 2);
    let holding = 0;
    for (let i = 0; i < n; i++) {
      const b = bands[i];
      if (b.lower === null) {
        out[i] = holding;
        continue;
      }
      if (holding === 0 && closes[i] < (b.lower as number)) holding = 1;
      else if (holding === 1 && closes[i] > (b.mid as number)) holding = 0;
      out[i] = holding;
    }
    return out;
  }

  return out;
}

export function runBacktest(bars: Bar[], strategy: StrategyId, params: StrategyParams): BacktestResult {
  const n = bars.length;
  if (n < 60) throw new Error('数据太少，至少需要 60 个交易日');

  const desired = desiredPosition(bars, strategy, params);

  // 持仓从下一根开始：position[i] = desired[i-1]
  const position = new Array(n).fill(0);
  for (let i = 1; i < n; i++) position[i] = desired[i - 1];

  const equity: { date: string; value: number }[] = [];
  const benchmark: { date: string; value: number }[] = [];
  const signals: { date: string; action: 'buy' | 'sell' }[] = [];
  const trades: Trade[] = [];

  let value = 1;
  let prevPosition = 0;
  let entry: { date: string; price: number } | null = null;

  for (let i = 0; i < n; i++) {
    if (i > 0) {
      if (position[i] === 1 && prevPosition === 0) {
        entry = { date: bars[i].date, price: bars[i].adjClose };
        signals.push({ date: bars[i].date, action: 'buy' });
      } else if (position[i] === 0 && prevPosition === 1 && entry) {
        trades.push({
          entryDate: entry.date,
          exitDate: bars[i].date,
          entryPrice: entry.price,
          exitPrice: bars[i].adjClose,
          pnlPct: (bars[i].adjClose / entry.price - 1) * 100,
        });
        signals.push({ date: bars[i].date, action: 'sell' });
        entry = null;
      }
      if (position[i] === 1) value *= bars[i].adjClose / bars[i - 1].adjClose;
    }
    equity.push({ date: bars[i].date, value });
    benchmark.push({ date: bars[i].date, value: bars[i].adjClose / bars[0].adjClose });
    prevPosition = position[i];
  }
  if (entry) {
    trades.push({
      entryDate: entry.date,
      exitDate: null,
      entryPrice: entry.price,
      exitPrice: null,
      pnlPct: (bars[n - 1].adjClose / entry.price - 1) * 100,
    });
  }

  // 指标
  const days = Math.max(1, n - 1);
  const totalReturn = value - 1;
  const annualReturn = Math.pow(value, 252 / days) - 1;
  const benchmarkReturn = benchmark[benchmark.length - 1].value - 1;

  let peak = 0;
  let maxDrawdown = 0;
  for (const p of equity) {
    if (p.value > peak) peak = p.value;
    const dd = peak > 0 ? (p.value - peak) / peak : 0;
    if (dd < maxDrawdown) maxDrawdown = dd;
  }

  const dailyReturns: number[] = [];
  for (let i = 1; i < n; i++) dailyReturns.push(equity[i].value / equity[i - 1].value - 1);
  const mean = dailyReturns.reduce((a, b) => a + b, 0) / dailyReturns.length;
  const variance = dailyReturns.reduce((a, b) => a + Math.pow(b - mean, 2), 0) / dailyReturns.length;
  const sd = Math.sqrt(variance);
  const sharpe = sd > 0 ? (mean / sd) * Math.sqrt(252) : 0;
  const volatility = sd * Math.sqrt(252);

  const closed = trades.filter((t) => t.exitPrice !== null && t.pnlPct !== null);
  const winRate = closed.length > 0 ? closed.filter((t) => (t.pnlPct as number) > 0).length / closed.length : 0;

  return {
    equity,
    benchmark,
    signals,
    trades: trades.slice(-30),
    metrics: {
      totalReturn,
      annualReturn,
      maxDrawdown,
      winRate,
      tradeCount: trades.length,
      sharpe,
      volatility,
      benchmarkReturn,
      days,
    },
  };
}

export interface DailySignal {
  ma: 'buy' | 'sell' | 'hold';
  rsi: 'buy' | 'sell' | 'hold';
}

/** 最新一根的技术信号：双均线 5/20 + RSI 14 */
export function latestSignals(bars: Bar[]): DailySignal {
  if (bars.length < 30) return { ma: 'hold', rsi: 'hold' };
  const closes = bars.map((b) => b.close);
  const f = sma(closes, 5);
  const s = sma(closes, 20);
  const r = rsi(closes, 14);

  const lastF = f[f.length - 1];
  const lastS = s[s.length - 1];
  const lastR = r[r.length - 1];

  const ma: DailySignal['ma'] =
    lastF === null || lastS === null ? 'hold' : (lastF as number) > (lastS as number) ? 'buy' : 'sell';
  const rsiSig: DailySignal['rsi'] =
    lastR === null ? 'hold' : (lastR as number) <= 30 ? 'buy' : (lastR as number) >= 70 ? 'sell' : 'hold';

  return { ma, rsi: rsiSig };
}
