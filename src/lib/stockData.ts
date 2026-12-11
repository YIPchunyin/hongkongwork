import type { Bar } from './quant';

/** 港股日线：优先东方财富（前复权），失败回退 Yahoo Finance。内存缓存 30 分钟。 */
const cache = new Map<string, { at: number; bars: Bar[] }>();
const TTL = 30 * 60 * 1000;
const UA = 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125 Mobile Safari/537.36';

const fmtDate = (d: Date) =>
  d.getFullYear() + String(d.getMonth() + 1).padStart(2, '0') + String(d.getDate()).padStart(2, '0');

function begForRange(range: string): string {
  const now = new Date();
  const d = new Date(now);
  switch (range) {
    case '1y':
      d.setFullYear(d.getFullYear() - 1);
      return fmtDate(d);
    case '2y':
      d.setFullYear(d.getFullYear() - 2);
      return fmtDate(d);
    case '5y':
      d.setFullYear(d.getFullYear() - 5);
      return fmtDate(d);
    case '10y':
      d.setFullYear(d.getFullYear() - 10);
      return fmtDate(d);
    default:
      return '19900101';
  }
}

async function fetchEastmoneyKline(code: string, range: string): Promise<Bar[]> {
  const beg = begForRange(range);
  const url =
    'https://push2his.eastmoney.com/api/qt/stock/kline/get?secid=116.' + code +
    '&klt=101&fqt=1&beg=' + beg + '&end=20500101' +
    '&fields1=f1,f2,f3,f4,f5,f6&fields2=f51,f52,f53,f54,f55,f56,f57';

  const res = await fetch(url, {
    headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
    cache: 'no-store',
    signal: AbortSignal.timeout(15000),
  });
  if (!res.ok) throw new Error('eastmoney ' + res.status);

  const json = await res.json();
  const lines: string[] = json?.data?.klines || [];
  if (lines.length === 0) throw new Error('eastmoney empty');

  const bars: Bar[] = [];
  for (const line of lines) {
    const parts = String(line).split(',');
    const close = Number(parts[2]);
    if (!Number.isFinite(close)) continue;
    bars.push({
      date: parts[0],
      open: Number(parts[1]) || close,
      close,
      high: Number(parts[3]) || close,
      low: Number(parts[4]) || close,
      volume: Number(parts[5]) || 0,
      adjClose: close, // fqt=1 已是前复权
    });
  }
  if (bars.length < 30) throw new Error('eastmoney too few');
  return bars;
}

async function fetchYahoo(code: string, range: string): Promise<Bar[]> {
  const yahoo = String(parseInt(code, 10)).padStart(4, '0') + '.HK';
  const url =
    'https://query2.finance.yahoo.com/v8/finance/chart/' + yahoo +
    '?range=' + encodeURIComponent(range) + '&interval=1d';

  const res = await fetch(url, {
    headers: { 'User-Agent': UA },
    cache: 'no-store',
    signal: AbortSignal.timeout(15000),
  });
  if (!res.ok) throw new Error('yahoo ' + res.status);

  const json = await res.json();
  const result = json?.chart?.result?.[0];
  if (!result) throw new Error('yahoo no data');

  const timestamps: number[] = result.timestamp || [];
  const quote = result.indicators?.quote?.[0] || {};
  const adj = result.indicators?.adjclose?.[0]?.adjclose || quote.close;

  const bars: Bar[] = [];
  for (let i = 0; i < timestamps.length; i++) {
    const close = quote.close?.[i];
    if (close === null || close === undefined || !Number.isFinite(close)) continue;
    const adjClose = adj?.[i];
    if (adjClose === null || adjClose === undefined || !Number.isFinite(adjClose)) continue;
    const d = new Date(timestamps[i] * 1000);
    bars.push({
      date: d.toISOString().slice(0, 10),
      open: quote.open?.[i] ?? close,
      high: quote.high?.[i] ?? close,
      low: quote.low?.[i] ?? close,
      close,
      adjClose,
      volume: quote.volume?.[i] ?? 0,
    });
  }
  if (bars.length < 30) throw new Error('yahoo too few');
  return bars;
}

export async function fetchDailyBars(code: string, range: string): Promise<Bar[]> {
  const key = code + ':' + range;
  const hit = cache.get(key);
  if (hit && Date.now() - hit.at < TTL) return hit.bars;

  let bars: Bar[] | null = null;

  // 长桥优先（官方身份接口，不受反爬限流）
  const { isLongbridgeConfigured, lbFetchDailyBars } = await import('./longbridge');
  if (isLongbridgeConfigured()) {
    try {
      bars = await lbFetchDailyBars(code, range);
    } catch (e) {
      console.error('[stockData] 长桥失败，回退到其它数据源:', e instanceof Error ? e.message : e);
    }
  }

  if (!bars || bars.length < 30) {
    try {
      bars = await fetchEastmoneyKline(code, range);
    } catch {
      bars = await fetchYahoo(code, range);
    }
  }

  cache.set(key, { at: Date.now(), bars });
  return bars;
}

export function invalidateBars(code?: string) {
  if (!code) return cache.clear();
  for (const key of cache.keys()) if (key.startsWith(code + ':')) cache.delete(key);
}
