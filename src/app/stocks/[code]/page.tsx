'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import type { LbExtras } from '@/lib/longbridge';

interface Detail {
  code: string;
  quote: {
    price: number | null;
    change: number | null;
    changePct: number | null;
    open: number | null;
    high: number | null;
    low: number | null;
    prevClose: number | null;
    volume: number | null;
    turnover: number | null;
  } | null;
  company: {
    name: string;
    companyName: string;
    category: string;
    chairman: string;
    manager: string;
    listingDate: string;
    website: string;
    employees: string;
  } | null;
  valuation: {
    pe: number | null;
    pb: number | null;
    dvdYld: number | null;
    peMedian: number | null;
    peHigh: number | null;
    peLow: number | null;
  } | null;
  dividends: { desc: string; exDate: string; paymentDate: string }[];
  forecast: {
    median: number | null;
    mean: number | null;
    low: number | null;
    high: number | null;
    institutions: number;
    up: number;
    down: number;
    windowEnd: string;
  } | null;
  consensus: {
    periodText: string;
    details: { name: string; actual: string; estimate: string; compDesc: string }[];
  } | null;
  extras?: LbExtras;
  financials: {
    roe: number | null;
    profitYoY: number | null;
    revenueYoY: number | null;
    grossMargin: number | null;
    debtRatio: number | null;
    epsTtm: number | null;
    peTtm: number | null;
    pbTtm: number | null;
    divYield: number | null;
    reportDate: string;
  } | null;
  tech: {
    ma5: number | null;
    ma20: number | null;
    ma60: number | null;
    rsi14: number | null;
    high52w: number | null;
    low52w: number | null;
    momentum3m: number | null;
    momentum6m: number | null;
    volAnnual: number | null;
    maxDrawdown: number | null;
    slopePerDay: number | null;
    projected20d: number | null;
    projectedPct20d: number | null;
  } | null;
  sparkline: { date: string; close: number }[];
  scores: {
    value: number;
    quality: number;
    momentum: number;
    lowVol: number;
    liquidity: number;
    total: number;
    tier: 'core' | 'watch' | 'pass';
    reasons: string[];
  } | null;
  advice: string[];
}

const TIER: Record<string, { label: string; color: string; bg: string; emoji: string }> = {
  core: { label: '核心关注', color: '#059669', bg: '#ecfdf5', emoji: '🌟' },
  watch: { label: '观察', color: '#d97706', bg: '#fffbeb', emoji: '👀' },
  pass: { label: '暂不关注', color: '#6b7280', bg: '#f9fafb', emoji: '💤' },
};

const FACTORS = [
  { key: 'quality', label: '质量' },
  { key: 'value', label: '价值' },
  { key: 'momentum', label: '动量' },
  { key: 'liquidity', label: '流动' },
  { key: 'lowVol', label: '低波' },
] as const;

const fmt = (v: number | null | undefined, d = 2): string =>
  v === null || v === undefined || !Number.isFinite(v) ? '--' : v.toFixed(d);

const fmtPct = (v: number | null | undefined): string => {
  if (v === null || v === undefined || !Number.isFinite(v)) return '--';
  return (v > 0 ? '+' : '') + (v * 100).toFixed(2) + '%';
};

const fmtBig = (v: number | null | undefined): string => {
  if (v === null || v === undefined || !Number.isFinite(v)) return '--';
  if (v >= 1e11) return (v / 1e11).toFixed(2) + '千億';
  if (v >= 1e8) return (v / 1e8).toFixed(2) + '億';
  if (v >= 1e4) return (v / 1e4).toFixed(1) + '萬';
  return Math.round(v).toString();
};

function Sparkline({ points }: { points: { date: string; close: number }[] }) {
  if (points.length < 2) return null;
  const W = 320;
  const H = 90;
  const P = 4;
  const min = Math.min(...points.map((p) => p.close));
  const max = Math.max(...points.map((p) => p.close));
  const range = max - min || 1;
  const xy = points.map((p, i) => {
    const x = P + (i / (points.length - 1)) * (W - P * 2);
    const y = H - P - ((p.close - min) / range) * (H - P * 2);
    return [x, y] as const;
  });
  const line = xy.map(([x, y]) => x.toFixed(1) + ',' + y.toFixed(1)).join(' ');
  const area = `M${xy[0][0].toFixed(1)},${(H - P).toFixed(1)} L` + line.replace(/ /g, ' L') + ` L${xy[xy.length - 1][0].toFixed(1)},${(H - P).toFixed(1)} Z`;
  const up = points[points.length - 1].close >= points[0].close;
  const color = up ? '#059669' : '#dc2626';
  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="w-full h-24" preserveAspectRatio="none">
      <path d={area} fill={color} opacity={0.08} />
      <polyline points={line} fill="none" stroke={color} strokeWidth={2} strokeLinejoin="round" strokeLinecap="round" />
    </svg>
  );
}

function Card({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="rounded-2xl bg-white border border-gray-100 shadow-sm p-3 sm:p-4">
      <h3 className="text-sm font-bold text-gray-700 mb-2">{title}</h3>
      {children}
    </div>
  );
}

function KV({ label, value, tone }: { label: string; value: string; tone?: string }) {
  return (
    <div className="rounded-lg bg-gray-50 py-1.5 px-1 text-center">
      <p className="text-[9px] text-gray-400">{label}</p>
      <p className="text-xs font-bold" style={{ color: tone || '#374151' }}>{value}</p>
    </div>
  );
}

export default function StockDetailPage() {
  const params = useParams<{ code: string }>();
  const code = (params?.code || '').toString();
  const [data, setData] = useState<Detail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!code) return;
    setLoading(true);
    setError('');
    fetch('/api/stocks/' + encodeURIComponent(code))
      .then((r) => r.json())
      .then((j) => {
        if (j.success) setData(j.data);
        else setError(j.error || '获取失败');
      })
      .catch(() => setError('网络错误'))
      .finally(() => setLoading(false));
  }, [code]);

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center min-h-[60vh] gap-3">
        <div className="w-10 h-10 border-4 border-emerald-200 border-t-emerald-600 rounded-full animate-spin" />
        <p className="text-xs text-gray-400">首次加载需聚合多路数据，约 5~15 秒...</p>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="text-center py-20">
        <p className="text-gray-500 mb-4">{error || '未找到该股票'}</p>
        <Link href="/screen" className="text-emerald-600 text-sm font-medium">← 返回选股</Link>
      </div>
    );
  }

  const tier = TIER[data.scores?.tier ?? 'pass'];
  const q = data.quote;
  const t = data.tech;
  const f = data.financials;
  const v = data.valuation;
  const name = data.company?.name || code;
  const price = q?.price ?? null;
  const red = '#dc2626';
  const green = '#059669';

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-white to-emerald-50/40 pb-24 md:pb-10">
      <div className="max-w-3xl mx-auto px-3 sm:px-4 py-4">
        {/* 头部 */}
        <div className="flex items-start justify-between mb-2">
          <div className="min-w-0">
            <Link href="/screen" className="text-xs text-gray-400 hover:text-emerald-600">← 返回选股</Link>
            <h1 className="text-xl sm:text-2xl font-black text-gray-800 truncate">{name}</h1>
            <p className="text-xs text-gray-400">{code}.HK{data.company?.category ? ' · ' + data.company.category : ''}</p>
          </div>
          {data.scores && (
            <div className="text-right flex-shrink-0">
              <span className="inline-block text-[10px] px-2 py-1 rounded-full font-bold" style={{ color: tier.color, backgroundColor: tier.bg }}>
                {tier.emoji} {tier.label}
              </span>
              <p className="text-2xl font-black mt-1" style={{ color: tier.color }}>{data.scores.total.toFixed(0)}</p>
              <p className="text-[9px] text-gray-400 -mt-0.5">综合评分</p>
            </div>
          )}
        </div>

        {/* 价格 */}
        {q && (
          <div className="flex items-baseline gap-2 mb-2">
            <span className="text-2xl font-black text-gray-900">HK$ {fmt(price, 3)}</span>
            <span className="text-sm font-bold" style={{ color: (q.changePct ?? 0) >= 0 ? red : green }}>
              {(q.changePct ?? 0) >= 0 ? '+' : ''}{fmt(q.change, 3)}（{fmtPct(q.changePct === null ? null : q.changePct / 100)}）
            </span>
            <span className="text-[10px] text-gray-400 ml-auto">52周 {fmt(t?.low52w, 2)} ~ {fmt(t?.high52w, 2)}</span>
          </div>
        )}

        {/* 走势 */}
        {data.sparkline.length > 1 && (
          <div className="rounded-2xl bg-white border border-gray-100 shadow-sm p-3 mb-3">
            <div className="flex justify-between text-[10px] text-gray-400 mb-1">
              <span>{data.sparkline[0].date}</span>
              <span>{data.sparkline[data.sparkline.length - 1].date}</span>
            </div>
            <Sparkline points={data.sparkline} />
          </div>
        )}

        {/* 因子得分 */}
        {data.scores && (
          <Card title="📐 五因子得分">
            <div className="flex items-center gap-1.5">
              {FACTORS.map((fk) => (
                <div key={fk.key} className="flex-1">
                  <div className="h-2 bg-gray-100 rounded-full overflow-hidden">
                    <div className="h-full rounded-full" style={{ width: data.scores![fk.key] + '%', background: 'linear-gradient(90deg,#10B981,#059669)' }} />
                  </div>
                  <p className="text-[9px] text-gray-400 text-center mt-0.5">{fk.label} {data.scores![fk.key]}</p>
                </div>
              ))}
            </div>
            {data.scores.reasons.length > 0 && (
              <p className="text-[11px] text-gray-500 mt-2">入选理由：{data.scores.reasons.join('；')}</p>
            )}
          </Card>
        )}

        {/* 购买建议 */}
        <Card title="💡 购买建议（模型生成）">
          <ul className="space-y-1.5">
            {data.advice.map((a, i) => (
              <li key={i} className="text-xs text-gray-600 leading-relaxed">· {a}</li>
            ))}
          </ul>
        </Card>

        {/* 行情数据 */}
        {q && (
          <Card title="📊 行情数据">
            <div className="grid grid-cols-4 gap-1.5">
              <KV label="今开" value={fmt(q.open, 3)} />
              <KV label="最高" value={fmt(q.high, 3)} tone={red} />
              <KV label="最低" value={fmt(q.low, 3)} tone={green} />
              <KV label="昨收" value={fmt(q.prevClose, 3)} />
              <KV label="成交量" value={fmtBig(q.volume)} />
              <KV label="成交额" value={fmtBig(q.turnover)} />
              <KV label="3个月" value={fmtPct(t?.momentum3m)} tone={(t?.momentum3m ?? 0) >= 0 ? red : green} />
              <KV label="6个月" value={fmtPct(t?.momentum6m)} tone={(t?.momentum6m ?? 0) >= 0 ? red : green} />
            </div>
          </Card>
        )}

        {/* 技术面 */}
        {t && (
          <Card title="📈 技术面">
            <div className="grid grid-cols-4 gap-1.5">
              <KV label="MA5" value={fmt(t.ma5, 2)} />
              <KV label="MA20" value={fmt(t.ma20, 2)} />
              <KV label="MA60" value={fmt(t.ma60, 2)} />
              <KV label="RSI14" value={fmt(t.rsi14, 0)} tone={t.rsi14 !== null && t.rsi14 >= 70 ? red : t.rsi14 !== null && t.rsi14 <= 30 ? green : undefined} />
              <KV label="年化波动" value={fmt(t.volAnnual === null ? null : t.volAnnual * 100, 1) + '%'} />
              <KV label="最大回撤" value={fmtPct(t.maxDrawdown)} tone={green} />
              <KV label="趋势斜率" value={(t.slopePerDay ?? 0) > 0 ? '+' + fmt(t.slopePerDay, 3) + '/日' : fmt(t.slopePerDay, 3) + '/日'} />
              <KV label="20日投影" value={fmt(t.projected20d, 2)} />
            </div>
          </Card>
        )}

        {/* 估值 */}
        {(v || f) && (
          <Card title="💰 估值">
            <div className="grid grid-cols-4 gap-1.5">
              <KV label="PE (TTM)" value={fmt(f?.peTtm ?? v?.pe, 2)} />
              <KV label="PB" value={fmt(f?.pbTtm ?? v?.pb, 2)} />
              <KV label="股息率" value={fmt(f?.divYield ?? v?.dvdYld, 2) + '%'} />
              <KV label="EPS TTM" value={fmt(f?.epsTtm, 2)} />
            </div>
            {v && v.peMedian !== null && (
              <p className="text-[10px] text-gray-400 mt-2">
                PE 历史中位 {fmt(v.peMedian, 1)}（合理区间 {fmt(v.peLow, 1)} ~ {fmt(v.peHigh, 1)}）
              </p>
            )}
          </Card>
        )}

        {/* 财务 */}
        {f && (
          <Card title="🏦 基本面（最新财报）">
            <div className="grid grid-cols-4 gap-1.5">
              <KV label="ROE" value={fmt(f.roe, 1) + '%'} />
              <KV label="净利同比" value={fmtPct(f.profitYoY === null ? null : f.profitYoY / 100)} tone={(f.profitYoY ?? 0) >= 0 ? red : green} />
              <KV label="营收同比" value={fmtPct(f.revenueYoY === null ? null : f.revenueYoY / 100)} tone={(f.revenueYoY ?? 0) >= 0 ? red : green} />
              <KV label="毛利率" value={fmt(f.grossMargin, 1) + '%'} />
              <KV label="负债率" value={fmt(f.debtRatio, 1) + '%'} />
            </div>
            {f.reportDate && <p className="text-[10px] text-gray-400 mt-2">报告期：{f.reportDate}</p>}
          </Card>
        )}

        {/* 未来预测 */}
        {(data.forecast || data.consensus || t?.projected20d !== null) && (
          <Card title="🔮 未来预测">
            {data.forecast && (
              <div className="mb-3">
                <p className="text-[11px] font-bold text-gray-600 mb-1.5">
                  分析师一致预期{data.forecast.institutions > 0 ? `（${data.forecast.institutions} 家机构）` : ''}
                </p>
                <div className="grid grid-cols-4 gap-1.5">
                  <KV label="EPS 中位" value={fmt(data.forecast.median, 2)} />
                  <KV label="EPS 均值" value={fmt(data.forecast.mean, 2)} />
                  <KV label="最低预期" value={fmt(data.forecast.low, 2)} />
                  <KV label="最高预期" value={fmt(data.forecast.high, 2)} />
                </div>
                <p className="text-[10px] text-gray-400 mt-1.5">
                  {(data.forecast.up > 0 || data.forecast.down > 0) ? `上调 ${data.forecast.up} 家 · 下调 ${data.forecast.down} 家` : ''}
                  {data.forecast.windowEnd ? (data.forecast.up > 0 || data.forecast.down > 0 ? ' · 预测窗口至 ' : '预测窗口至 ') + data.forecast.windowEnd : ''}
                </p>
              </div>
            )}
            {data.consensus && (
              <div className="mb-3">
                <p className="text-[11px] font-bold text-gray-600 mb-1.5">一致预期明细（{data.consensus.periodText}）</p>
                <div className="space-y-1">
                  {data.consensus.details.slice(0, 6).map((d) => (
                    <div key={d.name} className="flex justify-between text-[11px] text-gray-600 border-b border-gray-50 pb-1">
                      <span>{d.name}</span>
                      <span className="text-gray-400">{d.actual || '--'} → 预期 {d.estimate || '--'} {d.compDesc ? '· ' + d.compDesc : ''}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
            {t && t.projected20d !== null && (
              <div>
                <p className="text-[11px] font-bold text-gray-600 mb-1.5">趋势外推（统计模型，非预测保证）</p>
                <p className="text-xs text-gray-600">
                  按最近 60 个交易日的线性趋势，未来 20 个交易日投影价约{' '}
                  <b>{fmt(t.projected20d, 2)}</b>（{fmtPct(t.projectedPct20d)}）。
                  这是纯数学外推，不包含任何基本面判断，仅作参考。
                </p>
              </div>
            )}
          </Card>
        )}

        {/* 分红 */}
        {data.dividends.length > 0 && (
          <Card title="🧧 分红记录">
            <div className="space-y-1">
              {data.dividends.map((d, i) => (
                <div key={i} className="flex justify-between text-[11px] text-gray-600 border-b border-gray-50 pb-1">
                  <span className="truncate">{d.desc}</span>
                  <span className="text-gray-400 flex-shrink-0 ml-2">除净 {d.exDate || '--'} · 派息 {d.paymentDate || '--'}</span>
                </div>
              ))}
            </div>
          </Card>
        )}

        {/* 盘口五档 */}
        {data.extras?.depth && (data.extras.depth.ask.length > 0 || data.extras.depth.bid.length > 0) && (
          <Card title="📊 盘口五档">
            <div className="grid grid-cols-2 gap-2">
              <div className="space-y-1">
                {[...data.extras.depth.ask].reverse().map((l) => (
                  <div key={'a' + l.position} className="flex items-center justify-between rounded bg-red-50/50 px-1.5 py-1 text-[10px]">
                    <span className="w-7 text-gray-400">卖{l.position || '--'}</span>
                    <span className="font-bold" style={{ color: red }}>{fmt(l.price, 3)}</span>
                    <span className="w-14 text-right text-gray-400">{fmtBig(l.volume)}</span>
                  </div>
                ))}
              </div>
              <div className="space-y-1">
                {data.extras.depth.bid.map((l) => (
                  <div key={'b' + l.position} className="flex items-center justify-between rounded bg-green-50/50 px-1.5 py-1 text-[10px]">
                    <span className="w-7 text-gray-400">买{l.position || '--'}</span>
                    <span className="font-bold" style={{ color: green }}>{fmt(l.price, 3)}</span>
                    <span className="w-14 text-right text-gray-400">{fmtBig(l.volume)}</span>
                  </div>
                ))}
              </div>
            </div>
          </Card>
        )}

        {/* 资金流向 */}
        {data.extras?.capitalFlow && data.extras.capitalFlow.net !== null && (
          <Card title="💸 资金流向（主力）">
            <div className="flex items-baseline gap-2">
              <span className="text-[11px] text-gray-400">近 {data.extras.capitalFlow.minutes} 分钟净流入</span>
              <span className="text-base font-black" style={{ color: data.extras.capitalFlow.net >= 0 ? red : green }}>
                {data.extras.capitalFlow.net >= 0 ? '+' : ''}{fmtBig(data.extras.capitalFlow.net)}
              </span>
              <span className="text-[10px] text-gray-400">HKD</span>
            </div>
            {data.extras.capitalFlow.lines.length > 1 && (() => {
              const lines = data.extras.capitalFlow.lines;
              const maxAbs = Math.max(...lines.map((x) => Math.abs(x.inflow ?? 0)), 1);
              return (
                <div className="mt-2 flex h-10 items-end gap-0.5">
                  {lines.map((x, i) => {
                    const v = x.inflow ?? 0;
                    const h = Math.max(3, (Math.abs(v) / maxAbs) * 36);
                    return (
                      <div key={i} className="flex-1 rounded-sm" style={{ height: h + 'px', background: v >= 0 ? red : green, opacity: 0.85 }} title={x.time + ' ' + fmtBig(v)} />
                    );
                  })}
                </div>
              );
            })()}
          </Card>
        )}

        {/* 沽空数据 */}
        {data.extras?.shorts && (data.extras.shorts.positions.length > 0 || data.extras.shorts.trades.length > 0) && (
          <Card title="🕯️ 沽空数据（港交所）">
            {(() => {
              const p = data.extras.shorts.positions[0];
              const t = data.extras.shorts.trades[0];
              return (
                <div className="grid grid-cols-3 gap-1.5">
                  <KV label={'沽空余额' + (p ? '（' + p.date + '）' : '')} value={p ? fmtBig(p.balance) : '--'} />
                  <KV label="当日沽空股数" value={p ? fmtBig(p.amount) : '--'} />
                  <KV label="当日沽空金额" value={t ? fmtBig(t.amount) : '--'} />
                </div>
              );
            })()}
            {data.extras.shorts.positions.length > 1 && (
              <div className="mt-2 space-y-0.5">
                {data.extras.shorts.positions.slice(1, 5).map((r, i) => (
                  <div key={i} className="flex justify-between text-[10px] text-gray-500 border-b border-gray-50 pb-0.5">
                    <span>{r.date}</span>
                    <span>余额 {fmtBig(r.balance)} · 当日 {fmtBig(r.amount)}</span>
                    <span className="text-gray-400">{r.rate !== null ? (r.rate * 100).toFixed(2) + '%' : ''}</span>
                  </div>
                ))}
              </div>
            )}
          </Card>
        )}

        {/* 机构评级 */}
        {data.extras?.ratings && data.extras.ratings.total > 0 && (
          <Card title="🏦 机构评级">
            {(() => {
              const r = data.extras.ratings;
              const segs = [
                { n: r.buy, c: '#dc2626', label: '买入' },
                { n: r.over, c: '#f87171', label: '增持' },
                { n: r.hold, c: '#9ca3af', label: '持有' },
                { n: r.under, c: '#34d399', label: '减持' },
                { n: r.sell, c: '#059669', label: '卖出' },
              ];
              return (
                <>
                  <div className="flex h-2 overflow-hidden rounded-full bg-gray-100">
                    {segs.filter((x) => x.n > 0).map((x) => (
                      <div key={x.label} style={{ width: (x.n / r.total) * 100 + '%', background: x.c }} />
                    ))}
                  </div>
                  <p className="mt-1.5 text-[11px] text-gray-500">
                    {segs.filter((x) => x.n > 0).map((x) => x.label + ' ' + x.n).join(' · ')}
                    {r.date ? ' · ' + r.date : ''} · 共 {r.total} 家
                  </p>
                </>
              );
            })()}
          </Card>
        )}

        {/* 主要股东 */}
        {data.extras?.shareholders && data.extras.shareholders.length > 0 && (
          <Card title="👥 主要股东">
            <div className="space-y-1">
              {data.extras.shareholders.map((h, i) => (
                <div key={i} className="flex items-center justify-between text-[11px] text-gray-600 border-b border-gray-50 pb-1">
                  <span className="truncate">{h.name}{h.type ? ' · ' + h.type : ''}</span>
                  <span className="flex-shrink-0 text-gray-400">
                    {h.ratio !== null ? h.ratio.toFixed(2) + '%' : '--'}
                    {h.change !== null ? ' · 变动 ' + fmtBig(h.change) : ''}
                    {h.reportDate ? ' · ' + h.reportDate : ''}
                  </span>
                </div>
              ))}
            </div>
          </Card>
        )}

        {/* 回购 */}
        {data.extras?.buybacks && (data.extras.buybacks.netTtm !== null || data.extras.buybacks.history.length > 0) && (
          <Card title="🔄 回购">
            {data.extras.buybacks.netTtm !== null && (
              <p className="text-xs text-gray-600">
                近 12 个月净回购 <b>{fmtBig(data.extras.buybacks.netTtm)}</b> {data.extras.buybacks.currency}
                {data.extras.buybacks.yieldTtm ? ' · 回购收益率 ' + data.extras.buybacks.yieldTtm : ''}
              </p>
            )}
            {data.extras.buybacks.history.length > 0 && (
              <div className="mt-1.5 space-y-0.5">
                {data.extras.buybacks.history.map((h, i) => (
                  <div key={i} className="flex justify-between text-[10px] text-gray-500 border-b border-gray-50 pb-0.5">
                    <span>{h.year}</span>
                    <span className="text-gray-400">净回购 {h.net !== null ? fmtBig(h.net) : '--'}{h.yield_ ? ' · 收益率 ' + h.yield_ : ''}</span>
                  </div>
                ))}
              </div>
            )}
          </Card>
        )}

        {/* 公司行动 */}
        {data.extras?.companyActs && data.extras.companyActs.length > 0 && (
          <Card title="📅 公司行动">
            <div className="space-y-1">
              {data.extras.companyActs.map((a, i) => (
                <div key={i} className="flex items-center justify-between text-[11px] text-gray-600 border-b border-gray-50 pb-1">
                  <span className="truncate">{a.desc || '--'}</span>
                  <span className="flex-shrink-0 text-gray-400 ml-2">{a.date} {a.action && '· ' + a.action}</span>
                </div>
              ))}
            </div>
          </Card>
        )}

        {/* 公司信息 */}
        {data.company && (
          <Card title="🏢 公司信息">
            <div className="grid grid-cols-2 gap-1.5 text-[11px] text-gray-600">
              <p>公司全称：<span className="text-gray-500">{data.company.companyName || '--'}</span></p>
              <p>行业：<span className="text-gray-500">{data.company.category || '--'}</span></p>
              <p>主席：<span className="text-gray-500">{data.company.chairman || '--'}</span></p>
              <p>CEO / 董事总经理：<span className="text-gray-500">{data.company.manager || '--'}</span></p>
              <p>上市日期：<span className="text-gray-500">{data.company.listingDate || '--'}</span></p>
              <p>员工数：<span className="text-gray-500">{data.company.employees || '--'}</span></p>
              {data.company.website && <p className="col-span-2">官网：<span className="text-gray-500">{data.company.website}</span></p>}
            </div>
          </Card>
        )}

        <p className="text-center text-[10px] text-gray-300 mt-5">
          数据来源：长桥 OpenAPI / 东方财富 · 仅供研究参考，不构成投资建议
        </p>
      </div>
    </div>
  );
}
