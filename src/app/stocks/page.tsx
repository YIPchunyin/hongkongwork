'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/components/AuthProvider';

interface Quote {
  symbol: string;
  code: string;
  name: string;
  price: number | null;
  change: number | null;
  changePct: number | null;
  open: number | null;
  high: number | null;
  low: number | null;
  prevClose: number | null;
  volume: number | null;
  amount: number | null;
}

interface SearchItem {
  symbol: string;
  code: string;
  name: string;
}

const HOT_STOCKS: SearchItem[] = [
  { symbol: '116.00700', code: '00700', name: '腾讯控股' },
  { symbol: '116.09988', code: '09988', name: '阿里巴巴-W' },
  { symbol: '116.03690', code: '03690', name: '美团-W' },
  { symbol: '116.01810', code: '01810', name: '小米集团-W' },
  { symbol: '116.00005', code: '00005', name: '汇丰控股' },
  { symbol: '116.00388', code: '00388', name: '香港交易所' },
];

const REFRESH_MS = 20_000;

function fmtPrice(v: number | null): string {
  if (v === null || !Number.isFinite(v)) return '--';
  return v.toFixed(3);
}

function fmtSigned(v: number | null, digits = 3): string {
  if (v === null || !Number.isFinite(v)) return '--';
  const s = v.toFixed(digits);
  return v > 0 ? '+' + s : s;
}

function fmtVolume(v: number | null): string {
  if (v === null || !Number.isFinite(v)) return '--';
  if (v >= 1e8) return (v / 1e8).toFixed(2) + '億股';
  if (v >= 1e4) return (v / 1e4).toFixed(1) + '萬股';
  return Math.round(v) + '股';
}

function fmtAmount(v: number | null): string {
  if (v === null || !Number.isFinite(v)) return '--';
  if (v >= 1e8) return (v / 1e8).toFixed(2) + '億';
  if (v >= 1e4) return (v / 1e4).toFixed(1) + '萬';
  return Math.round(v).toString();
}

function toneOf(v: number | null): { color: string; bg: string } {
  if (v === null || !Number.isFinite(v) || v === 0) return { color: '#6b7280', bg: '#f3f4f6' };
  return v > 0 ? { color: '#dc2626', bg: '#fef2f2' } : { color: '#16a34a', bg: '#f0fdf4' };
}

export default function StocksPage() {
  const { user, loading } = useAuth();
  const [quotes, setQuotes] = useState<Quote[]>([]);
  const [fetching, setFetching] = useState(true);
  const [updatedAt, setUpdatedAt] = useState('');
  const [error, setError] = useState('');

  const [query, setQuery] = useState('');
  const [results, setResults] = useState<SearchItem[]>([]);
  const [searching, setSearching] = useState(false);
  const [adding, setAdding] = useState('');

  const searchTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const loadQuotes = useCallback(async (silent = false) => {
    if (!silent) setFetching(true);
    try {
      const res = await fetch('/api/stocks', { cache: 'no-store' });
      const json = await res.json();
      if (json.success) {
        setQuotes(json.data.items);
        setUpdatedAt(json.data.updatedAt);
        setError('');
      } else {
        setError(json.error || '行情获取失败');
      }
    } catch {
      setError('网络不太稳，稍后再试');
    } finally {
      setFetching(false);
    }
  }, []);

  useEffect(() => {
    if (!user) return;
    loadQuotes();
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') loadQuotes(true);
    }, REFRESH_MS);
    return () => clearInterval(timer);
  }, [user, loadQuotes]);

  // 搜索防抖
  useEffect(() => {
    if (searchTimer.current) clearTimeout(searchTimer.current);
    const q = query.trim();
    if (!q) {
      setResults([]);
      setSearching(false);
      return;
    }
    setSearching(true);
    searchTimer.current = setTimeout(async () => {
      try {
        const res = await fetch('/api/stocks/search?q=' + encodeURIComponent(q));
        const json = await res.json();
        setResults(json.success ? json.data.items : []);
      } catch {
        setResults([]);
      } finally {
        setSearching(false);
      }
    }, 320);
    return () => {
      if (searchTimer.current) clearTimeout(searchTimer.current);
    };
  }, [query]);

  const addStock = async (item: SearchItem) => {
    if (adding) return;
    setAdding(item.symbol);
    try {
      const res = await fetch('/api/stocks', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(item),
      });
      const json = await res.json();
      if (!json.success) {
        setError(json.error || '加不进去');
      } else {
        setQuery('');
        setResults([]);
        await loadQuotes();
      }
    } catch {
      setError('网络不太稳，稍后再试');
    } finally {
      setAdding('');
    }
  };

  const removeStock = async (q: Quote) => {
    if (!confirm(`把「${q.name || q.code}」移出自选？`)) return;
    setQuotes((prev) => prev.filter((x) => x.symbol !== q.symbol));
    try {
      await fetch('/api/stocks?symbol=' + encodeURIComponent(q.symbol), { method: 'DELETE' });
    } catch {
      loadQuotes();
    }
  };

  const showHot = quotes.length === 0;

  if (!loading && !user) {
    return <div className="text-center py-20 text-gray-500">请先登录</div>;
  }

  return (
    <div className="min-h-[calc(100vh-8rem)] bg-gradient-to-br from-slate-50 via-white to-blue-50/40 pb-24">
      <div className="mx-auto max-w-2xl px-4 pt-5">
        <div className="flex items-end justify-between">
          <div>
            <h1 className="flex items-center gap-2 text-xl font-bold text-gray-900">
              📈 港股行情
              <Link href="/screen" className="rounded-full bg-amber-50 px-2 py-0.5 text-[10px] font-medium text-amber-600">
                🎯 选股
              </Link>
              <Link href="/quant" className="rounded-full bg-indigo-50 px-2 py-0.5 text-[10px] font-medium text-indigo-600">
                🧮 量化
              </Link>
              <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-[10px] font-medium text-emerald-700">自選股</span>
            </h1>
            <p className="mt-1 text-[11px] text-gray-400">
              {updatedAt ? '更新於 ' + new Date(updatedAt).toLocaleTimeString('zh-HK', { hour: '2-digit', minute: '2-digit', second: '2-digit' }) : '正在載入…'}
              {' · 每 20 秒自動刷新'}
            </p>
          </div>
          <button
            type="button"
            onClick={() => loadQuotes()}
            disabled={fetching}
            aria-label="刷新行情"
            className="flex h-9 w-9 items-center justify-center rounded-full border border-gray-200 bg-white text-gray-500 shadow-sm transition active:scale-95 disabled:opacity-50"
          >
            <svg className={'h-4 w-4 ' + (fetching ? 'animate-spin' : '')} fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
              <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v6h6M20 20v-6h-6M20 8a8 8 0 00-14.9-3M4 16a8 8 0 0014.9 3" />
            </svg>
          </button>
        </div>

        {/* 搜索 */}
        <div className="relative mt-4">
          <div className="flex items-center gap-2 rounded-2xl border border-gray-200 bg-white px-3 py-2.5 shadow-sm focus-within:border-emerald-400 focus-within:ring-2 focus-within:ring-emerald-100">
            <svg className="h-4 w-4 flex-shrink-0 text-gray-400" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
              <path strokeLinecap="round" strokeLinejoin="round" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
            </svg>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="輸入股票代號或名稱，例如 00700 / 騰訊"
              className="min-w-0 flex-1 bg-transparent text-sm outline-none placeholder:text-gray-400"
              inputMode="search"
            />
            {query && (
              <button type="button" onClick={() => { setQuery(''); setResults([]); }} aria-label="清除" className="text-gray-300">
                <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            )}
          </div>

          {(searching || results.length > 0 || (query && !searching)) && (
            <div className="absolute left-0 right-0 z-30 mt-1.5 overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-xl">
              {searching && <p className="px-4 py-3 text-xs text-gray-400">搜尋中…</p>}
              {!searching && results.length === 0 && query && (
                <p className="px-4 py-3 text-xs text-gray-400">找不到港股「{query}」，試試 5 位代號</p>
              )}
              {results.map((item) => (
                <button
                  key={item.symbol}
                  type="button"
                  onClick={() => addStock(item)}
                  disabled={!!adding}
                  className="flex w-full items-center justify-between px-4 py-2.5 text-left transition-colors hover:bg-gray-50 active:bg-gray-100 disabled:opacity-60"
                >
                  <span className="min-w-0">
                    <span className="block truncate text-sm font-medium text-gray-800">{item.name}</span>
                    <span className="block text-[11px] text-gray-400">{item.code}.HK</span>
                  </span>
                  <span className="flex-shrink-0 rounded-full bg-emerald-50 px-2 py-1 text-[11px] font-medium text-emerald-700">
                    {adding === item.symbol ? '加入中…' : '+ 自選'}
                  </span>
                </button>
              ))}
            </div>
          )}
        </div>

        {error && (
          <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-700">{error}</div>
        )}

        {/* 列表 */}
        {showHot ? (
          <div className="mt-8 text-center">
            <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-2xl bg-white text-2xl shadow-sm ring-1 ring-gray-100">📊</div>
            <p className="text-sm font-medium text-gray-700">還沒有自選股</p>
            <p className="mt-1 text-[11px] text-gray-400">先加幾隻熱門港股，行情會自動更新</p>
            <div className="mt-4 flex flex-wrap justify-center gap-2">
              {HOT_STOCKS.map((s) => (
                <button
                  key={s.symbol}
                  type="button"
                  onClick={() => addStock(s)}
                  disabled={!!adding}
                  className="rounded-full border border-gray-200 bg-white px-3 py-1.5 text-xs font-medium text-gray-700 shadow-sm transition active:scale-95 disabled:opacity-60"
                >
                  + {s.name}
                </button>
              ))}
            </div>
          </div>
        ) : (
          <div className="mt-3 space-y-2.5">
            {quotes.map((q) => {
              const tone = toneOf(q.change);
              return (
                <div key={q.symbol} className="group relative overflow-hidden rounded-2xl border border-gray-100 bg-white p-3.5 shadow-sm">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span className="truncate text-sm font-bold text-gray-900">{q.name || q.code}</span>
                        <span className="flex-shrink-0 text-[10px] text-gray-400">{q.code}.HK</span>
                      </div>
                      <p className="mt-1 text-[10px] text-gray-400">
                        開 {fmtPrice(q.open)} · 昨收 {fmtPrice(q.prevClose)}
                      </p>
                    </div>
                    <div className="flex-shrink-0 text-right">
                      <p className="text-xl font-black leading-none" style={{ color: tone.color }}>{fmtPrice(q.price)}</p>
                      <p className="mt-1 inline-block rounded-md px-1.5 py-0.5 text-[11px] font-semibold" style={{ color: tone.color, background: tone.bg }}>
                        {fmtSigned(q.change)} ({fmtSigned(q.changePct, 2)}%)
                      </p>
                    </div>
                  </div>

                  <div className="mt-2.5 flex flex-wrap gap-x-3 gap-y-1 border-t border-gray-50 pt-2 text-[10px] text-gray-400">
                    <span>高 <b className="font-medium text-gray-500">{fmtPrice(q.high)}</b></span>
                    <span>低 <b className="font-medium text-gray-500">{fmtPrice(q.low)}</b></span>
                    <span>成交 <b className="font-medium text-gray-500">{fmtVolume(q.volume)}</b></span>
                    <span>金額 <b className="font-medium text-gray-500">{fmtAmount(q.amount)}</b></span>
                  </div>

                  <button
                    type="button"
                    onClick={() => removeStock(q)}
                    aria-label={`移出 ${q.name || q.code}`}
                    className="absolute right-2 top-2 rounded-full p-1.5 text-gray-300 transition-colors hover:bg-red-50 hover:text-red-500"
                  >
                    <svg className="h-3.5 w-3.5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.2}>
                      <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
                    </svg>
                  </button>
                </div>
              );
            })}
          </div>
        )}

        <p className="mt-5 text-center text-[10px] leading-relaxed text-gray-300">
          行情來自公開接口，可能有延遲，僅供參考，不構成投資建議
        </p>
      </div>
    </div>
  );
}
