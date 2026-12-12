'use client';

import { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/components/AuthProvider';

interface ScreenStock {
  code: string;
  symbol: string;
  name: string;
  price: number | null;
  pe: number | null;
  pb: number | null;
  marketCap: number | null;
  amount: number | null;
  divYield: number | null;
  roe: number | null;
  profitYoY: number | null;
  revenueYoY: number | null;
  grossMargin: number | null;
  debtRatio: number | null;
  momentum3m: number | null;
  momentum6m: number | null;
  volAnnual: number | null;
  maxDrawdown: number | null;
  scores: { value: number; quality: number; momentum: number; lowVol: number; liquidity: number };
  total: number;
  tier: 'core' | 'watch' | 'pass';
  reasons: string[];
}

interface ScreenResult {
  asOf: string;
  universeSize: number;
  screenedCount: number;
  top: ScreenStock[];
  strategy: {
    name: string;
    weights: { label: string; weight: number; items: string[] }[];
    exclusions: string[];
    tiers: { label: string; range: string }[];
  };
}

const TIER_META: Record<string, { label: string; color: string; bg: string; emoji: string }> = {
  core: { label: '核心关注', color: '#059669', bg: '#ecfdf5', emoji: '🌟' },
  watch: { label: '观察', color: '#d97706', bg: '#fffbeb', emoji: '👀' },
  pass: { label: '暂不关注', color: '#6b7280', bg: '#f9fafb', emoji: '💤' },
};

const FACTOR_META: { key: keyof ScreenStock['scores']; label: string }[] = [
  { key: 'quality', label: '质' },
  { key: 'value', label: '价' },
  { key: 'momentum', label: '动' },
  { key: 'liquidity', label: '流' },
  { key: 'lowVol', label: '稳' },
];

const num2 = (v: number | null, suffix = ''): string =>
  v === null || !Number.isFinite(v) ? '--' : v.toFixed(2) + suffix;

const signedPct = (v: number | null): string => {
  if (v === null || !Number.isFinite(v)) return '--';
  return (v > 0 ? '+' : '') + v.toFixed(1) + '%';
};

export default function ScreenPage() {
  const { user, loading: authLoading } = useAuth();
  const [data, setData] = useState<ScreenResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [fromCache, setFromCache] = useState(false);

  const fetchScreen = useCallback(async (force = false) => {
    setLoading(true);
    setError('');
    try {
      const res = await fetch('/api/stocks/screen' + (force ? '?limit=100&t=' + Date.now() : '?limit=100'));
      const json = await res.json();
      if (json.success) {
        setData(json.data);
        setFromCache(Boolean(json.cached));
      } else {
        setError(json.error || '获取失败');
      }
    } catch {
      setError('网络错误，请稍后再试');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (user) fetchScreen();
  }, [user, fetchScreen]);

  if (authLoading) {
    return <div className="flex items-center justify-center min-h-[60vh]"><div className="w-10 h-10 border-4 border-emerald-200 border-t-emerald-600 rounded-full animate-spin" /></div>;
  }
  if (!user) {
    return <div className="text-center py-24 text-gray-500">请先登录</div>;
  }

  const visible = data?.top || [];
  const shown = visible.length > 0 ? visible : [];

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-white to-emerald-50/40 pb-24 md:pb-10">
      <div className="max-w-4xl mx-auto px-3 sm:px-4 py-4 sm:py-6">
        {/* 头部 */}
        <div className="flex items-center justify-between mb-3 sm:mb-5">
          <div>
            <h1 className="text-xl sm:text-2xl font-black text-gray-800">🎯 智能选股</h1>
            <p className="text-xs text-gray-400 mt-0.5">
              {data ? `候选池 ${data.universeSize} 只 · 通过筛选 ${data.screenedCount} 只 · ${new Date(data.asOf).toLocaleString('zh-HK')}${fromCache ? '（缓存）' : ''}` : '五因子综合评分'}
            </p>
          </div>
          <button
            onClick={() => fetchScreen(true)}
            disabled={loading}
            className="px-4 py-2 text-sm font-medium text-white rounded-xl shadow-md shadow-emerald-500/25 disabled:opacity-50 transition-all"
            style={{ background: 'linear-gradient(135deg, #10B981, #059669)' }}
          >
            {loading ? '筛选中...' : '🔄 重新筛选'}
          </button>
        </div>

        {/* 策略说明 */}
        {data && (
          <div className="glass-card rounded-2xl p-3 sm:p-5 mb-4">
            <h3 className="text-sm font-bold text-gray-700 mb-2">📐 {data.strategy.name}</h3>
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
              {data.strategy.weights.map((w) => (
                <div key={w.label} className="rounded-xl border border-emerald-100 bg-emerald-50/40 p-2">
                  <p className="text-[11px] font-bold text-emerald-700">{w.label}</p>
                  <p className="text-[10px] text-gray-500 leading-tight mt-0.5">{w.items.join(' · ')}</p>
                </div>
              ))}
            </div>
            <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-[10px] text-gray-400">
              <span>排除：{data.strategy.exclusions.join('、')}</span>
            </div>
            <div className="mt-2 flex flex-wrap gap-2">
              {data.strategy.tiers.map((t) => (
                <span key={t.label} className="text-[10px] px-2 py-0.5 rounded-full bg-gray-100 text-gray-600">{t.label}（{t.range}）</span>
              ))}
            </div>
            <p className="mt-3 text-[10px] text-amber-600 bg-amber-50 rounded-lg px-2 py-1.5">
              ⚠️ 本工具基于公开数据的量化评分，仅供研究参考，不构成任何投资建议。股市有风险，入市需谨慎。
            </p>
          </div>
        )}

        {error && (
          <div className="rounded-xl bg-red-50 border border-red-200 text-red-600 text-sm p-3 mb-4">{error}</div>
        )}

        {loading && !data && (
          <div className="space-y-3">
            {[1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="rounded-2xl bg-white border border-gray-100 p-4 animate-pulse">
                <div className="h-4 bg-gray-100 rounded w-1/3 mb-3" />
                <div className="h-3 bg-gray-50 rounded w-2/3" />
              </div>
            ))}
            <p className="text-center text-xs text-gray-400">首次筛选要拉 60 只股票的 K 线和财务，约需 20~30 秒；结果会缓存 15 分钟，之后秒开</p>
          </div>
        )}

        {/* 排名列表 */}
        {shown.length > 0 && (
          <div className="space-y-3">
            {shown.map((s, i) => {
              const tier = TIER_META[s.tier] || TIER_META.pass;
              return (
                <Link
                  key={s.code}
                  href={'/stocks/' + s.code}
                  className="block rounded-2xl bg-white border border-gray-100 shadow-sm p-3 sm:p-4 hover:border-emerald-200 hover:shadow-md active:scale-[0.99] transition-all"
                >
                  <div className="flex items-center gap-2.5">
                    <span className={'w-7 h-7 rounded-lg flex items-center justify-center text-sm font-black flex-shrink-0 ' + (i < 3 ? 'bg-amber-100 text-amber-700' : 'bg-gray-100 text-gray-500')}>
                      {i + 1}
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="font-bold text-sm text-gray-800 truncate">{s.name}</p>
                      <p className="text-[10px] text-gray-400">{s.code} · HK$ {num2(s.price)}</p>
                    </div>
                    <span className="text-[10px] px-2 py-1 rounded-full font-bold flex-shrink-0" style={{ color: tier.color, backgroundColor: tier.bg }}>
                      {tier.emoji} {tier.label}
                    </span>
                    <div className="text-right flex-shrink-0">
                      <p className="text-xl font-black" style={{ color: tier.color }}>{s.total.toFixed(0)}</p>
                      <p className="text-[9px] text-gray-400 -mt-0.5">综合分</p>
                    </div>
                  </div>

                  {/* 因子条 */}
                  <div className="flex items-center gap-1.5 mt-2.5">
                    {FACTOR_META.map((f) => (
                      <div key={f.key} className="flex-1">
                        <div className="h-1.5 bg-gray-100 rounded-full overflow-hidden">
                          <div className="h-full rounded-full" style={{ width: s.scores[f.key] + '%', background: 'linear-gradient(90deg,#10B981,#059669)' }} />
                        </div>
                        <p className="text-[9px] text-gray-400 text-center mt-0.5">{f.label} {s.scores[f.key]}</p>
                      </div>
                    ))}
                  </div>

                  {/* 关键数据 */}
                  <div className="grid grid-cols-4 gap-1.5 mt-2 text-center">
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">PE</p><p className="text-xs font-bold text-gray-700">{num2(s.pe)}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">PB</p><p className="text-xs font-bold text-gray-700">{num2(s.pb)}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">股息率</p><p className="text-xs font-bold text-gray-700">{num2(s.divYield, '%')}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">ROE</p><p className="text-xs font-bold text-gray-700">{num2(s.roe, '%')}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">净利同比</p><p className="text-xs font-bold text-gray-700">{signedPct(s.profitYoY)}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">3个月</p><p className="text-xs font-bold text-gray-700">{signedPct(s.momentum3m === null ? null : s.momentum3m * 100)}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">负债率</p><p className="text-xs font-bold text-gray-700">{num2(s.debtRatio, '%')}</p></div>
                    <div className="rounded-lg bg-gray-50 py-1"><p className="text-[9px] text-gray-400">年化波动</p><p className="text-xs font-bold text-gray-700">{num2(s.volAnnual === null ? null : s.volAnnual * 100, '%')}</p></div>
                  </div>

                  <p className="text-[11px] text-gray-500 mt-2">
                    💡 {s.reasons.join(' · ')}
                  </p>
                  <p className="text-[10px] text-emerald-600 font-medium mt-1.5 text-right">
                    查看详细信息 · 购买建议 · 未来预测 →
                  </p>
                </Link>
              );
            })}
          </div>
        )}

        {!loading && !error && shown.length === 0 && (
          <div className="text-center py-20 text-gray-400">没有符合条件的股票</div>
        )}

        <p className="text-center text-[10px] text-gray-300 mt-6">
          <Link href="/stocks" className="text-gray-400 hover:text-emerald-600">← 返回自选股</Link>
        </p>
      </div>
    </div>
  );
}
