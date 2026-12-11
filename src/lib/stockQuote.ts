/** 港股行情：优先东方财富，失败时退回 Yahoo Finance */

export interface StockQuote {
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
  currency: string;
}

const UA = 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125 Mobile Safari/537.36';

const num = (v: unknown): number | null => {
  const n = typeof v === 'number' ? v : Number(v);
  return Number.isFinite(n) ? n : null;
};

/** 东方财富：一次拿多只，返回原始字段，价格需要按 f1 的小数位缩小 */
async function fetchEastmoney(symbols: string[]): Promise<StockQuote[]> {
  const url =
    'https://push2.eastmoney.com/api/qt/ulist.np/get?secids=' +
    symbols.join(',') +
    '&fields=f1,f2,f3,f4,f5,f6,f12,f13,f14,f15,f16,f17,f18';

  const res = await fetch(url, {
    headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
    cache: 'no-store',
    signal: AbortSignal.timeout(8000),
  });
  if (!res.ok) throw new Error('eastmoney ' + res.status);

  const json = await res.json();
  const rows: any[] = json?.data?.diff || [];
  if (rows.length === 0) throw new Error('eastmoney empty');

  return rows.map((r) => {
    const digits = Number(r.f1) || 2;
    const scale = Math.pow(10, digits);
    return {
      symbol: String(r.f13) + '.' + r.f12,
      code: String(r.f12),
      name: String(r.f14 || ''),
      price: num(r.f2) === null ? null : num(r.f2)! / scale,
      change: num(r.f4) === null ? null : num(r.f4)! / scale,
      changePct: num(r.f3) === null ? null : num(r.f3)! / 100,
      open: num(r.f17) === null ? null : num(r.f17)! / scale,
      high: num(r.f15) === null ? null : num(r.f15)! / scale,
      low: num(r.f16) === null ? null : num(r.f16)! / scale,
      prevClose: num(r.f18) === null ? null : num(r.f18)! / scale,
      volume: num(r.f5),
      amount: num(r.f6),
      currency: 'HKD',
    };
  });
}

/** Yahoo：单只查询，作为备用 */
async function fetchYahooOne(code: string): Promise<StockQuote> {
  const yahooSymbol = code.replace(/^0+/, '').padStart(4, '0') + '.HK';
  const url = `https://query1.finance.yahoo.com/v8/finance/chart/${yahooSymbol}?range=1d&interval=1d`;
  const res = await fetch(url, {
    headers: { 'User-Agent': UA },
    cache: 'no-store',
    signal: AbortSignal.timeout(8000),
  });
  if (!res.ok) throw new Error('yahoo ' + res.status);

  const json = await res.json();
  const meta = json?.chart?.result?.[0]?.meta;
  const price = num(meta?.regularMarketPrice);
  const prevClose = num(meta?.chartPreviousClose) ?? num(meta?.previousClose);
  const change = price !== null && prevClose !== null ? price - prevClose : null;
  const changePct =
    change !== null && prevClose ? (change / prevClose) * 100 : null;

  return {
    symbol: '116.' + code,
    code,
    name: '',
    price,
    change,
    changePct,
    open: num(meta?.regularMarketOpen),
    high: num(meta?.regularMarketDayHigh),
    low: num(meta?.regularMarketDayLow),
    prevClose,
    volume: num(meta?.regularMarketVolume),
    amount: null,
    currency: 'HKD',
  };
}

export async function fetchQuotes(items: { symbol: string; code: string; name: string }[]): Promise<StockQuote[]> {
  if (items.length === 0) return [];

  // 长桥优先（官方身份接口，不受反爬限流）
  const { isLongbridgeConfigured, lbFetchQuotes } = await import('./longbridge');
  if (isLongbridgeConfigured()) {
    try {
      return await lbFetchQuotes(items);
    } catch (e) {
      console.error('[stockQuote] 长桥失败，回退到其它数据源:', e instanceof Error ? e.message : e);
    }
  }

  const symbols = items.map((i) => i.symbol);

  let quotes: StockQuote[] = [];
  try {
    quotes = await fetchEastmoney(symbols);
  } catch {
    const settled = await Promise.allSettled(items.map((i) => fetchYahooOne(i.code)));
    quotes = settled
      .filter((s): s is PromiseFulfilledResult<StockQuote> => s.status === 'fulfilled')
      .map((s) => s.value);
  }

  // 名称以本地保存的为准（东方财富偶尔返回 '-'）
  const byCode = new Map(quotes.map((q) => [q.code, q]));
  return items
    .map((item) => {
      const q = byCode.get(item.code);
      if (!q) return null;
      return { ...q, name: item.name || q.name };
    })
    .filter((q): q is StockQuote => q !== null);
}

export interface StockSearchItem {
  symbol: string;
  code: string;
  name: string;
}

export async function searchStocks(keyword: string): Promise<StockSearchItem[]> {
  const q = keyword.trim();
  if (!q) return [];

  const url =
    'https://searchapi.eastmoney.com/api/suggest/get?input=' +
    encodeURIComponent(q) +
    '&type=14&count=20';

  const res = await fetch(url, {
    headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
    cache: 'no-store',
    signal: AbortSignal.timeout(8000),
  });
  if (!res.ok) return [];

  const json = await res.json();
  const rows: any[] = json?.QuotationCodeTable?.Data || [];

  return rows
    .filter(
      (r) =>
        r &&
        r.Classify === 'HK' &&
        r.QuoteID &&
        /^\d+\.\d+$/.test(r.QuoteID) &&
        // 6xxxx / 1xxxx 是窝轮、牛熊证，名称里带购/沽/牛/熊的也排除
        !/^[16]/.test(String(r.Code)) &&
        !/[购沽牛熊]/.test(String(r.Name || ''))
    )
    .slice(0, 12)
    .map((r) => ({
      symbol: r.QuoteID,
      code: String(r.Code),
      name: String(r.Name || r.Code),
    }));
}
