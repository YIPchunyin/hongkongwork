/**
 * 长桥 OpenAPI 轻量 HTTP 客户端（Node fetch + HMAC 签名）。
 * 不经过官方 SDK 的 wasm 网络层，在 proot 等受限环境也能用。
 * 签名规范见 https://open.longbridge.com/docs/api-reference/how-to-access-api
 */
import crypto from 'crypto';

const APP_KEY = process.env.LONGBRIDGE_APP_KEY || '';
const APP_SECRET = process.env.LONGBRIDGE_APP_SECRET || '';
const ACCESS_TOKEN = process.env.LONGBRIDGE_ACCESS_TOKEN || '';

const BASE = 'https://openapi.longbridge.com';

export function isLongbridgeConfigured(): boolean {
  return Boolean(APP_KEY && APP_SECRET && ACCESS_TOKEN);
}

const sha1hex = (s: string) => crypto.createHash('sha1').update(s, 'utf8').digest('hex');

function sign(method: string, uri: string, params: string, body: string, ts: string): string {
  let canonical =
    method.toUpperCase() +
    '|' + uri +
    '|' + params +
    '|authorization:' + ACCESS_TOKEN +
    '\nx-api-key:' + APP_KEY +
    '\nx-timestamp:' + ts +
    '\n|authorization;x-api-key;x-timestamp|';
  if (body) canonical += sha1hex(body);

  const signStr = 'HMAC-SHA256|' + sha1hex(canonical);
  const signature = crypto.createHmac('sha256', APP_SECRET).update(signStr, 'utf8').digest('hex');
  return 'HMAC-SHA256 SignedHeaders=authorization;x-api-key;x-timestamp, Signature=' + signature;
}

interface LbRequestOptions {
  method?: 'GET' | 'POST';
  query?: Record<string, string | string[]>;
  body?: unknown;
}

export async function lbRequest(path: string, opts: LbRequestOptions = {}): Promise<any> {
  const method = opts.method || 'GET';
  const url = new URL(BASE + path);
  for (const [k, v] of Object.entries(opts.query || {})) {
    if (Array.isArray(v)) v.forEach((x) => url.searchParams.append(k, x));
    else url.searchParams.append(k, v);
  }
  const bodyStr = opts.body !== undefined ? JSON.stringify(opts.body) : '';

  const ts = String(Date.now() / 1000);
  const headers: Record<string, string> = {
    'X-Api-Key': APP_KEY,
    Authorization: ACCESS_TOKEN,
    'X-Timestamp': ts,
    'Content-Type': 'application/json; charset=utf-8',
    'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125 Mobile Safari/537.36',
  };
  headers['X-Api-Signature'] = sign(method, path, url.searchParams.toString(), bodyStr, ts);

  const res = await fetch(url, {
    method,
    headers,
    body: bodyStr || undefined,
    cache: 'no-store',
    signal: AbortSignal.timeout(20000),
  });
  if (!res.ok) throw new Error('长桥 HTTP ' + res.status);

  const json = await res.json();
  if (json.code !== 0) {
    throw new Error('长桥 ' + (json.message || json.code));
  }
  return json.data ?? {};
}

// ===== 行情 =====

export interface LbQuoteRaw {
  symbol: string;
  last_done: string;
  prev_close: string;
  open: string;
  high: string;
  low: string;
  volume: string;
  turnover: string;
  timestamp: string;
}

export async function lbQuotes(symbols: string[]): Promise<LbQuoteRaw[]> {
  if (symbols.length === 0) return [];
  const data = await lbRequest('/v1/quote/quotes', {
    method: 'POST',
    body: { symbol: symbols },
  });
  return (data.secu_quote || []) as LbQuoteRaw[];
}

const num = (v: unknown): number | null => {
  const n = typeof v === 'number' ? v : Number(v);
  return Number.isFinite(n) ? n : null;
};

const fmtHkDate = (tsSec: number): string => {
  try {
    return new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Hong_Kong',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).format(new Date(tsSec * 1000));
  } catch {
    return '';
  }
};

export interface LbCandleRaw {
  close: string;
  open: string;
  low: string;
  high: string;
  volume: string;
  turnover: string;
  timestamp: string;
}

const toBars = (list: LbCandleRaw[]) =>
  list
    .map((c) => {
      const close = num(c.close);
      if (close === null || close <= 0) return null;
      return {
        date: fmtHkDate(Number(c.timestamp)),
        open: num(c.open) ?? close,
        high: num(c.high) ?? close,
        low: num(c.low) ?? close,
        close,
        adjClose: close,
        volume: num(c.volume) ?? 0,
      };
    })
    .filter((b): b is NonNullable<typeof b> => b !== null);

/** 最近 count 根日 K（前复权） */
export async function lbDailyBars(symbol: string, count: number): Promise<ReturnType<typeof toBars>> {
  const data = await lbRequest('/v1/quote/candlesticks', {
    method: 'POST',
    body: { symbol, period: 1000, count: Math.min(count, 1000), adjust_type: 1, trade_session: 0 },
  });
  return toBars((data.candlesticks || []) as LbCandleRaw[]);
}

/** 按日期区间拉历史日 K（前复权，YYYYMMDD） */
export async function lbDailyBarsByDate(
  symbol: string,
  startDate: string,
  endDate: string
): Promise<ReturnType<typeof toBars>> {
  const data = await lbRequest('/v1/quote/history-candlesticks', {
    method: 'POST',
    body: {
      symbol,
      period: 1000,
      adjust_type: 1,
      query_type: 2,
      date_request: { start_date: startDate, end_date: endDate },
    },
  });
  return toBars((data.candlesticks || []) as LbCandleRaw[]);
}

// ===== 基本面 =====

export async function lbCompany(symbol: string): Promise<Record<string, string>> {
  return lbRequest('/v1/quote/comp-overview', { query: { symbol } });
}

/** GET 接口 30 分钟内存缓存，减轻长桥压力 */
const getCache = new Map<string, { at: number; data: any }>();

async function lbCachedGet(path: string, query: Record<string, string>, ttlMs = 30 * 60 * 1000): Promise<any> {
  const key = path + '?' + JSON.stringify(query);
  const hit = getCache.get(key);
  if (hit && Date.now() - hit.at < ttlMs) return hit.data;
  const data = await lbRequest(path, { query });
  getCache.set(key, { at: Date.now(), data });
  return data;
}

export async function lbValuation(symbol: string, indicator: string): Promise<any> {
  return lbCachedGet('/v1/quote/valuation', { symbol, indicator });
}

export async function lbDividends(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/dividends', { symbol });
}

export async function lbForecastEps(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/forecast-eps', { symbol });
}

export async function lbConsensus(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/financial-consensus-detail', { symbol });
}

// ===== 盘口 / 资金 =====

export async function lbDepth(symbol: string): Promise<any> {
  return lbRequest('/v1/quote/depth', { method: 'POST', body: { symbol } });
}

export async function lbCapitalFlow(symbol: string): Promise<any> {
  return lbRequest('/v1/quote/capital-flow', { method: 'POST', body: { symbol } });
}

// ===== 沽空 / 评级 / 股东 / 回购 / 公司行动 =====

export async function lbShortPositions(symbol: string, count = 20): Promise<any> {
  return lbCachedGet('/v1/quote/short-positions/hk', { symbol, count: String(count) });
}

export async function lbShortTrades(symbol: string, count = 20): Promise<any> {
  return lbCachedGet('/v1/quote/short-trades/hk', { symbol, count: String(count) });
}

export async function lbInstitutionalRatings(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/ratings/institutional', { symbol });
}

export async function lbShareholders(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/shareholders', { symbol });
}

export async function lbBuybacks(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/buy-backs', { symbol });
}

export async function lbCompanyActs(symbol: string): Promise<any> {
  return lbCachedGet('/v1/quote/company-act', { symbol });
}
