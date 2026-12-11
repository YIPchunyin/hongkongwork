/**
 * 长桥 OpenAPI 数据层（优先源）
 * SDK: longbridge（纯 JS，无原生依赖）
 * 凭据走环境变量：
 *   LONGBRIDGE_APP_KEY / LONGBRIDGE_APP_SECRET / LONGBRIDGE_ACCESS_TOKEN
 * 未配置时 isLongbridgeConfigured() 返回 false，调用方应回退到其它数据源。
 */
import { Config, QuoteContext, FundamentalContext, Period, AdjustType, TradeSessions } from 'longbridge';
import type { StockQuote } from './stockQuote';
import type { Bar } from './quant';

const APP_KEY = process.env.LONGBRIDGE_APP_KEY || '';
const APP_SECRET = process.env.LONGBRIDGE_APP_SECRET || '';
const ACCESS_TOKEN = process.env.LONGBRIDGE_ACCESS_TOKEN || '';

export function isLongbridgeConfigured(): boolean {
  return Boolean(APP_KEY && APP_SECRET && ACCESS_TOKEN);
}

let ctx: QuoteContext | null = null;
let fctx: FundamentalContext | null = null;

function getContext(): QuoteContext {
  if (!ctx) {
    ctx = QuoteContext.new(Config.fromApikey(APP_KEY, APP_SECRET, ACCESS_TOKEN));
  }
  return ctx;
}

/** 基本面上下文（公司信息/估值/分红/分析师预期） */
export function getFundamentalContext(): FundamentalContext {
  if (!fctx) {
    fctx = FundamentalContext.new(Config.fromApikey(APP_KEY, APP_SECRET, ACCESS_TOKEN));
  }
  return fctx;
}

/** 港股代码 '00700' -> 长桥代码 '700.HK' */
export function toLbSymbol(code: string): string {
  return String(parseInt(code, 10)) + '.HK';
}

const RANGE_COUNT: Record<string, number> = {
  '1y': 260,
  '2y': 520,
  '5y': 1300,
  '10y': 2600,
  max: 4000,
};

const fmtDate = (d: Date): string => {
  try {
    // 港股日K的时间戳是 UTC，直接 toISOString 会少一天；按香港时区格式化
    return new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Hong_Kong',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).format(d);
  } catch {
    return '';
  }
};

/**
 * 批量实时报价。
 * 失败时抛出异常，由调用方决定回退到其它数据源。
 */
export async function lbFetchQuotes(
  items: { symbol: string; code: string; name: string }[]
): Promise<StockQuote[]> {
  if (items.length === 0) return [];
  const symbols = items.map((i) => toLbSymbol(i.code));
  const quotes = await getContext().quote(symbols);

  const bySymbol = new Map(quotes.map((q) => [q.symbol, q]));
  return items.map((item) => {
    const q = bySymbol.get(toLbSymbol(item.code));
    if (!q) return null;
    const price = q.lastDone.toNumber();
    const prevClose = q.prevClose.toNumber();
    const change = price - prevClose;
    const changePct = prevClose > 0 ? (change / prevClose) * 100 : 0;
    return {
      symbol: item.symbol,
      code: item.code,
      name: item.name,
      price,
      change,
      changePct,
      open: q.open.toNumber(),
      high: q.high.toNumber(),
      low: q.low.toNumber(),
      prevClose,
      volume: q.volume,
      amount: q.turnover.toNumber(),
      currency: 'HKD',
    } as StockQuote;
  }).filter((q): q is StockQuote => q !== null);
}

/**
 * 历史日K（前复权，取最近 N 根）。
 * 失败时抛出异常，由调用方回退。
 */
export async function lbFetchDailyBars(code: string, range: string): Promise<Bar[]> {
  const count = RANGE_COUNT[range] ?? RANGE_COUNT['2y'];
  // 枚举数值来自 SDK：Period.Day=14，AdjustType.ForwardAdjust=1，TradeSessions.All=1
  // （const enum 与 isolatedModules 冲突，直接用数值）
  const candles = await getContext().candlesticks(
    toLbSymbol(code),
    14 as Period,
    count,
    1 as AdjustType,
    1 as TradeSessions
  );

  return candles
    .map((c) => {
      const close = c.close.toNumber();
      if (!Number.isFinite(close) || close <= 0) return null;
      const bar: Bar = {
        date: fmtDate(c.timestamp),
        open: c.open.toNumber() || close,
        close,
        high: c.high.toNumber() || close,
        low: c.low.toNumber() || close,
        volume: c.volume,
        adjClose: close, // ForwardAdjust 下 close 即前复权价
      };
      return bar;
    })
    .filter((b): b is Bar => b !== null);
}
