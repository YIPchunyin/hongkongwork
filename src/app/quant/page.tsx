'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/components/AuthProvider';
import EquityChart from '@/components/EquityChart';

type StrategyId = 'ma_cross' | 'rsi' | 'momentum' | 'bollinger';
type Sig = 'buy' | 'sell' | 'hold';

interface Metrics {
  totalReturn: number;
  annualReturn: number;
  maxDrawdown: number;
  winRate: number;
  tradeCount: number;
  sharpe: number;
  volatility: number;
  benchmarkReturn: number;
  days: number;
}

interface Trade {
  entryDate: string;
  exitDate: string | null;
  entryPrice: number;
  exitPrice: number | null;
  pnlPct: number | null;
}

interface BacktestData {
  result: {
    equity: { date: string; value: number }[];
    benchmark: { date: string; value: number }[];
    trades: Trade[];
    metrics: Metrics;
  };
  barsCount: number;
  lastDate: string;
  lastPrice: number;
}

interface SignalRow {
  symbol: string;
  code: string;
  name: string;
  signal: { ma: Sig; rsi: Sig } | null;
  error?: string;
}

const STRATEGY_META: {
  id: StrategyId;
  name: string;
  desc: string;
  params: { key: string; label: string; def: number; min: number; max: number; step?: number }[];
}[] = [
  {
    id: 'ma_cross',
    name: '雙均線交叉',
    desc: '快線上穿慢線買入，下穿賣出',
    params: [
      { key: 'fast', label: '快線', def: 5, min: 2, max: 60 },
      { key: 'slow', label: '慢線', def: 20, min: 5, max: 250 },
    ],
  },
  {
    id: 'rsi',
    name: 'RSI 超買超賣',
    desc: 'RSI 跌到買入線買入，升到賣出線賣出',
    params: [
      { key: 'period', label: '週期', def: 14, min: 5, max: 30 },
      { key: 'buyBelow', label: '買入線', def: 30, min: 10, max: 49 },
      { key: 'sellAbove', label: '賣出線', def: 70, min: 51, max: 90 },
    ],
  },
  {
    id: 'momentum',
    name: '動量策略',
    desc: 'N 日收益轉正買入，轉負賣出',
    params: [{ key: 'lookback', label: '回看天數', def: 20, min: 5, max: 120 }],
  },
  {
    id: 'bollinger',
    name: '布林帶',
    desc: '跌破下軌買入，回到中軌賣出',
    params: [
      { key: 'period', label: '週期', def: 20, min: 5, max: 60 },
      { key: 'mult', label: '倍數', def: 2, min: 1, max: 3, step: 0.5 },
    ],
  },
];

const RANGES: [string, string][] = [
  ['1y', '1年'],
  ['2y', '2年'],
  ['5y', '5年'],
  ['10y', '10年'],
  ['max', '全部'],
];

const fmtPct = (v: number | null, digits = 1): string => {
  if (v === null || !Number.isFinite(v)) return '--';
  const s = v.toFixed(digits);
  return v > 0 ? '+' + s : s;
};

const pctTone = (v: number) => (v > 0 ? 'text-red-500' : v < 0 ? 'text-green-600' : 'text-gray-500');

function SigBadge({ sig, label }: { sig: Sig; label: string }) {
  const map: Record<Sig, { text: string; cls: string }> = {
    buy: { text: '買入', cls: 'bg-red-50 text-red-600 border-red-200' },
    sell: { text: '賣出', cls: 'bg-green-50 text-green-600 border-green-200' },
    hold: { text: '觀望', cls: 'bg-gray-50 text-gray-400 border-gray-200' },
  };
  const m = map[sig];
  return (
    <span className={'inline-flex items-center gap-0.5 rounded-full border px-1.5 py-0.5 text-[10px] font-medium ' + m.cls}>
      {label && <span className="opacity-60">{label}</span>}
      {m.text}
    </span>
  );
}

function overallOf(ma: Sig, rsi: Sig): Sig {
  const vals = [ma, rsi];
  if (vals.includes('buy') && vals.includes('sell')) return 'hold';
  if (vals.includes('buy')) return 'buy';
  if (vals.includes('sell')) return 'sell';
  return 'hold';
}

export default function QuantPage() {
  const { user, loading } = useAuth();

  const [code, setCode] = useState('00700');
  const [range, setRange] = useState('5y');
  const [strategy, setStrategy] = useState<StrategyId>('ma_cross');
  const [params, setParams] = useState<Record<string, number>>({ fast: 5, slow: 20 });
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');
  const [data, setData] = useState<BacktestData | null>(null);

  const [signals, setSignals] = useState<SignalRow[]>([]);
  const [signalsLoading, setSignalsLoading] = useState(false);
  const [signalsAt, setSignalsAt] = useState('');

  const meta = STRATEGY_META.find((m) => m.id === strategy)!;

  const switchStrategy = (id: StrategyId) => {
    setStrategy(id);
    const next: Record<string, number> = {};
    for (const p of STRATEGY_META.find((m) => m.id === id)!.params) next[p.key] = p.def;
    setParams(next);
  };

  const runBacktest = async () => {
    if (running) return;
    setRunning(true);
    setError('');
    try {
      const res = await fetch('/api/quant/backtest', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code, range, strategy, params }),
      });
      const json = await res.json();
      if (json.success) setData(json.data);
      else setError(json.error || '回测失败');
    } catch {
      setError('网络不太稳，稍后再试');
    } finally {
      setRunning(false);
    }
  };

  const loadSignals = async () => {
    setSignalsLoading(true);
    try {
      const res = await fetch('/api/quant/signals', { cache: 'no-store' });
      const json = await res.json();
      if (json.success) {
        setSignals(json.data.items);
        setSignalsAt(json.data.updatedAt);
      }
    } catch {
      /* ignore */
    } finally {
      setSignalsLoading(false);
    }
  };

  useEffect(() => {
    if (user) loadSignals();
  }, [user]);

  if (!loading && !user) {
    return <div className="py-20 text-center text-gray-500">请先登录</div>;
  }

  const metrics = data?.result.metrics;

  return (
    <div className="min-h-[calc(100vh-8rem)] bg-gradient-to-br from-slate-50 via-white to-indigo-50/40 pb-24">
      <div className="mx-auto max-w-3xl px-4 pt-5">
        <div className="flex items-end justify-between">
          <div>
            <h1 className="flex items-center gap-2 text-xl font-bold text-gray-900">🧮 量化策略</h1>
            <p className="mt-1 text-[11px] text-gray-400">回測只是歷史研究，不保證未來收益</p>
          </div>
          <Link href="/stocks" className="text-xs font-medium text-blue-500 hover:text-blue-600">
            去加自選股 →
          </Link>
        </div>

        {/* 回测设置 */}
        <div className="mt-4 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <h2 className="text-sm font-bold text-gray-800">回測設置</h2>

          <div className="mt-3 flex items-center gap-2">
            <label className="flex-shrink-0 text-xs text-gray-500">代號</label>
            <input
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/[^0-9]/g, '').slice(0, 5))}
              inputMode="numeric"
              placeholder="00700"
              className="w-24 rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-400 focus:ring-2 focus:ring-blue-100"
            />
            <span className="text-xs text-gray-300">.HK</span>
            <div className="ml-auto flex flex-wrap gap-1">
              {RANGES.map(([v, label]) => (
                <button
                  key={v}
                  type="button"
                  onClick={() => setRange(v)}
                  className={'rounded-lg px-2.5 py-1.5 text-xs font-medium transition-colors ' + (range === v ? 'bg-blue-600 text-white' : 'bg-gray-100 text-gray-500 hover:bg-gray-200')}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          <div className="mt-3">
            <div className="flex flex-wrap gap-1.5">
              {STRATEGY_META.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => switchStrategy(m.id)}
                  className={'rounded-lg border px-2.5 py-1.5 text-xs font-medium transition-colors ' + (strategy === m.id ? 'border-blue-500 bg-blue-50 text-blue-600' : 'border-gray-200 text-gray-500 hover:bg-gray-50')}
                >
                  {m.name}
                </button>
              ))}
            </div>
            <p className="mt-1.5 text-[11px] text-gray-400">{meta.desc}</p>

            {meta.params.length > 0 && (
              <div className="mt-2 flex flex-wrap gap-2">
                {meta.params.map((p) => (
                  <label key={p.key} className="flex items-center gap-1.5 rounded-lg bg-gray-50 px-2.5 py-1.5">
                    <span className="text-[11px] text-gray-500">{p.label}</span>
                    <input
                      type="number"
                      value={params[p.key] ?? p.def}
                      min={p.min}
                      max={p.max}
                      step={p.step || 1}
                      onChange={(e) => {
                        const v = Number(e.target.value);
                        setParams((prev) => ({ ...prev, [p.key]: Number.isFinite(v) ? v : p.def }));
                      }}
                      className="w-14 rounded-md border border-gray-200 bg-white px-1.5 py-1 text-right text-xs outline-none focus:border-blue-400"
                    />
                  </label>
                ))}
              </div>
            )}
          </div>

          <button
            type="button"
            onClick={runBacktest}
            disabled={running}
            className="mt-3 w-full rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 py-2.5 text-sm font-bold text-white shadow-sm transition active:scale-[0.99] disabled:opacity-60"
          >
            {running ? '回測中…' : '開始回測'}
          </button>

          {error && <p className="mt-2 text-xs text-amber-600">{error}</p>}
        </div>

        {/* 回测结果 */}
        {data && metrics && (
          <div className="mt-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
            <div className="flex items-baseline justify-between">
              <h2 className="text-sm font-bold text-gray-800">
                {code}.HK · {meta.name}
              </h2>
              <span className="text-[10px] text-gray-400">
                {data.barsCount} 根日線 · 截至 {data.lastDate}
              </span>
            </div>

            <div className="mt-3 grid grid-cols-3 gap-2">
              {[
                { label: '總回報', value: fmtPct(metrics.totalReturn * 100) + '%', sub: '買入持有 ' + fmtPct(metrics.benchmarkReturn * 100) + '%', cls: pctTone(metrics.totalReturn) },
                { label: '年化回報', value: fmtPct(metrics.annualReturn * 100) + '%', sub: '按 ' + metrics.days + ' 個交易日', cls: pctTone(metrics.annualReturn) },
                { label: '最大回撤', value: fmtPct(metrics.maxDrawdown * 100) + '%', sub: '越小越好', cls: 'text-gray-800' },
                { label: '勝率', value: (metrics.winRate * 100).toFixed(0) + '%', sub: metrics.tradeCount + ' 筆交易', cls: 'text-gray-800' },
                { label: '夏普比率', value: metrics.sharpe.toFixed(2), sub: '波動 ' + fmtPct(metrics.volatility * 100) + '%', cls: pctTone(metrics.sharpe) },
                { label: '結算倍數', value: (metrics.totalReturn + 1).toFixed(2) + '×', sub: '本金翻倍計', cls: pctTone(metrics.totalReturn) },
              ].map((m) => (
                <div key={m.label} className="rounded-xl bg-gray-50 px-2.5 py-2.5">
                  <p className="text-[10px] text-gray-400">{m.label}</p>
                  <p className={'mt-0.5 text-sm font-black sm:text-base ' + m.cls}>{m.value}</p>
                  <p className="mt-0.5 truncate text-[9px] text-gray-400">{m.sub}</p>
                </div>
              ))}
            </div>

            <div className="mt-4 h-56">
              <EquityChart
                labels={data.result.equity.map((e) => e.date)}
                strategy={data.result.equity.map((e) => e.value)}
                benchmark={data.result.benchmark.map((e) => e.value)}
              />
            </div>

            {data.result.trades.length > 0 && (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full text-left">
                  <thead>
                    <tr className="text-[10px] text-gray-400">
                      <th className="py-1.5 pr-2 font-medium">買入</th>
                      <th className="py-1.5 pr-2 font-medium">賣出</th>
                      <th className="py-1.5 pr-2 text-right font-medium">買入價</th>
                      <th className="py-1.5 pr-2 text-right font-medium">賣出價</th>
                      <th className="py-1.5 text-right font-medium">盈虧</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.result.trades.slice(-10).reverse().map((t, i) => (
                      <tr key={i} className="border-t border-gray-50 text-xs text-gray-600">
                        <td className="py-1.5 pr-2 text-gray-500">{t.entryDate.slice(2)}</td>
                        <td className="py-1.5 pr-2 text-gray-500">{t.exitDate ? t.exitDate.slice(2) : '持有中'}</td>
                        <td className="py-1.5 pr-2 text-right">{t.entryPrice.toFixed(3)}</td>
                        <td className="py-1.5 pr-2 text-right">{t.exitPrice !== null ? t.exitPrice.toFixed(3) : '--'}</td>
                        <td className={'py-1.5 text-right font-semibold ' + pctTone(t.pnlPct ?? 0)}>{fmtPct(t.pnlPct)}%</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        {/* 每日信号 */}
        <div className="mt-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold text-gray-800">📡 自選股信號</h2>
            <button
              type="button"
              onClick={loadSignals}
              disabled={signalsLoading}
              className="flex items-center gap-1 rounded-lg bg-gray-100 px-2.5 py-1.5 text-xs font-medium text-gray-500 transition hover:bg-gray-200 disabled:opacity-50"
            >
              <svg className={'h-3.5 w-3.5 ' + (signalsLoading ? 'animate-spin' : '')} fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v6h6M20 20v-6h-6M20 8a8 8 0 00-14.9-3M4 16a8 8 0 0014.9 3" />
              </svg>
              刷新
            </button>
          </div>
          <p className="mt-0.5 text-[10px] text-gray-400">
            雙均線 5/20 + RSI 14 · {signalsAt ? '更新於 ' + new Date(signalsAt).toLocaleTimeString('zh-HK', { hour: '2-digit', minute: '2-digit' }) : '未更新'}
          </p>

          {signals.length === 0 ? (
            <p className="mt-3 rounded-xl bg-gray-50 px-3 py-4 text-center text-xs text-gray-400">
              還沒有自選股，先去「<Link href="/stocks" className="text-blue-500">港股行情</Link>」加幾隻
            </p>
          ) : (
            <div className="mt-2 divide-y divide-gray-50">
              {signals.map((s) => {
                const sig = s.signal;
                const overall = sig ? overallOf(sig.ma, sig.rsi) : 'hold';
                return (
                  <div key={s.symbol} className="flex items-center gap-2 py-2.5">
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-medium text-gray-800">{s.name || s.code}</p>
                      <p className="text-[10px] text-gray-400">{s.code}.HK</p>
                    </div>
                    <div className="flex flex-shrink-0 items-center gap-1.5">
                      {sig ? (
                        <>
                          <SigBadge sig={sig.ma} label="均線" />
                          <SigBadge sig={sig.rsi} label="RSI" />
                          <span className={'rounded-full px-2 py-0.5 text-[10px] font-bold ' + (overall === 'buy' ? 'bg-red-500 text-white' : overall === 'sell' ? 'bg-green-500 text-white' : 'bg-gray-200 text-gray-500')}>
                            {overall === 'buy' ? '偏多' : overall === 'sell' ? '偏空' : '中性'}
                          </span>
                        </>
                      ) : (
                        <span className="text-[10px] text-amber-500">{s.error || '信號不可用'}</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        <p className="mt-5 text-center text-[10px] leading-relaxed text-gray-300">
          信號基於日線收盤價，可能滯後；本工具僅供研究，不構成投資建議
        </p>
      </div>
    </div>
  );
}
