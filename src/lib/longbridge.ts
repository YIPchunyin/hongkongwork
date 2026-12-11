/**
 * 长桥 OpenAPI 数据层（HTTP 客户端实现）。
 * 凭据走环境变量：LONGBRIDGE_APP_KEY / LONGBRIDGE_APP_SECRET / LONGBRIDGE_ACCESS_TOKEN
 * 未配置时 isLongbridgeConfigured() 返回 false，调用方回退到其它数据源。
 */
import type { StockQuote } from './stockQuote';
import type { Bar } from './quant';
import {
  isLongbridgeConfigured,
  lbQuotes,
  lbDailyBars,
  lbDailyBarsByDate,
  lbCompany,
  lbValuation,
  lbDividends,
  lbForecastEps,
  lbConsensus,
  lbDepth,
  lbCapitalFlow,
  lbShortPositions,
  lbShortTrades,
  lbInstitutionalRatings,
  lbShareholders,
  lbBuybacks,
  lbCompanyActs,
} from './longbridgeHttp';

export { isLongbridgeConfigured };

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

const fmtDate = (d: Date): string =>
  d.getFullYear() + String(d.getMonth() + 1).padStart(2, '0') + String(d.getDate()).padStart(2, '0');

const num = (v: unknown): number | null => {
  const n = typeof v === 'number' ? v : Number(v);
  return Number.isFinite(n) ? n : null;
};

/** 批量实时报价 */
export async function lbFetchQuotes(
  items: { symbol: string; code: string; name: string }[]
): Promise<StockQuote[]> {
  if (items.length === 0) return [];
  const quotes = await lbQuotes(items.map((i) => toLbSymbol(i.code)));

  const bySymbol = new Map(quotes.map((q) => [q.symbol, q]));
  return items
    .map((item) => {
      const q = bySymbol.get(toLbSymbol(item.code));
      if (!q) return null;
      const price = num(q.last_done);
      const prevClose = num(q.prev_close);
      const change = price !== null && prevClose !== null ? price - prevClose : null;
      const changePct =
        change !== null && prevClose ? (change / prevClose) * 100 : null;
      return {
        symbol: item.symbol,
        code: item.code,
        name: item.name,
        price,
        change,
        changePct,
        open: num(q.open),
        high: num(q.high),
        low: num(q.low),
        prevClose,
        volume: num(q.volume),
        amount: num(q.turnover),
        currency: 'HKD',
      } as StockQuote;
    })
    .filter((q): q is StockQuote => q !== null);
}

/** 历史日K（前复权） */
export async function lbFetchDailyBars(code: string, range: string): Promise<Bar[]> {
  const symbol = toLbSymbol(code);
  const count = RANGE_COUNT[range] ?? RANGE_COUNT['2y'];

  if (count <= 1000) {
    return (await lbDailyBars(symbol, count)) as Bar[];
  }

  const start = new Date();
  if (range === '5y') start.setFullYear(start.getFullYear() - 5);
  else if (range === '10y') start.setFullYear(start.getFullYear() - 10);
  else start.setTime(new Date('1990-01-01T00:00:00Z').getTime());

  const bars = await lbDailyBarsByDate(symbol, fmtDate(start), fmtDate(new Date()));
  return (bars as Bar[]).slice(-count);
}

interface ValuationMetric {
  current: string | null;
  high: string | null;
  low: string | null;
  median: string | null;
  list: { value: string }[];
}

/** 兼容旧 SDK 的 FundamentalContext 形状 */
export function getFundamentalContext() {
  const metric = (raw: any): ValuationMetric => ({
    current: raw?.current ?? null,
    high: raw?.high ?? null,
    low: raw?.low ?? null,
    median: raw?.median ?? null,
    list: (raw?.list || []).map((p: any) => ({ value: String(p?.value ?? p?.close ?? '') })),
  });

  return {
    /** 公司信息 */
    async company(symbol: string) {
      const c = await lbCompany(symbol);
      return {
        name: c.name || '',
        companyName: c.company_name || '',
        category: c.market || '',
        chairman: c.chairman || '',
        manager: c.manager || '',
        listingDate: c.listing_date || '',
        website: c.website || '',
        employees: c.employees || '',
      };
    },

    /** 估值指标（pe / pb / dvd_yld 三次查询合并） */
    async valuation(symbol: string) {
      const [pe, pb, dvd] = await Promise.all([
        lbValuation(symbol, 'pe').catch(() => ({})),
        lbValuation(symbol, 'pb').catch(() => ({})),
        lbValuation(symbol, 'dvd_yld').catch(() => ({})),
      ]);
      return {
        metrics: {
          pe: metric(pe?.metrics?.pe),
          pb: metric(pb?.metrics?.pb),
          dvdYld: metric(dvd?.metrics?.dvd_yld),
        },
      };
    },

    /** 分红历史 */
    async dividend(symbol: string) {
      const d = await lbDividends(symbol);
      return {
        list: (d.list || []).map((x: any) => ({
          desc: x.desc || '',
          exDate: x.ex_date || '',
          paymentDate: x.payment_date || '',
        })),
      };
    },

    /** 分析师 EPS 预测 */
    async forecastEps(symbol: string) {
      const f = await lbForecastEps(symbol);
      return {
        items: (f.items || []).map((x: any) => {
          // forecast_end_date 是 Unix 秒，0 表示没有
          const endTs = Number(x.forecast_end_date);
          return {
            forecastEpsMedian: x.forecast_eps_median ?? null,
            forecastEpsMean: x.forecast_eps_mean ?? null,
            forecastEpsLowest: x.forecast_eps_lowest ?? null,
            forecastEpsHighest: x.forecast_eps_highest ?? null,
            institutionTotal: x.institution_total ?? 0,
            institutionUp: x.institution_up ?? 0,
            institutionDown: x.institution_down ?? 0,
            forecastEndDate:
              endTs > 0 ? new Date(endTs * 1000).toISOString().slice(0, 10) : '',
          };
        }),
      };
    },

    /** 机构一致预期 */
    async consensus(symbol: string) {
      const c = await lbConsensus(symbol);
      return {
        currentIndex: 0,
        list: (c.list || []).map((x: any) => ({
          periodText: x.period_text || '',
          details: (x.details || []).map((dd: any) => ({
            name: dd.name || '',
            actual: dd.actual || '',
            estimate: dd.estimate || '',
            compDesc: dd.comp_desc || dd.compDesc || '',
          })),
        })),
      };
    },
  };
}

// ===== 详情页扩展数据（盘口 / 资金 / 沽空 / 评级 / 股东 / 回购 / 公司行动）=====

export interface LbExtras {
  depth: {
    ask: { position: number; price: number | null; volume: number | null }[];
    bid: { position: number; price: number | null; volume: number | null }[];
  } | null;
  capitalFlow: {
    net: number | null; // 最近 20 分钟主力净流入合计
    minutes: number;
    lines: { inflow: number | null; time: string }[];
  } | null;
  shorts: {
    positions: { date: string; amount: number | null; balance: number | null; rate: number | null }[];
    trades: { date: string; amount: number | null; balance: number | null; rate: number | null }[];
  } | null;
  ratings: {
    buy: number; over: number; hold: number; under: number; sell: number;
    total: number; date: string;
  } | null;
  shareholders: {
    name: string; ratio: number | null; change: number | null; reportDate: string; type: string;
  }[];
  buybacks: {
    netTtm: number | null;
    yieldTtm: string;
    currency: string;
    history: { year: string; net: number | null; yield_: string }[];
  } | null;
  companyActs: { desc: string; action: string; date: string }[];
}

const fmtSecDate = (ts: number): string => {
  if (!ts || !Number.isFinite(ts)) return '';
  try {
    return new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Hong_Kong',
      year: 'numeric', month: '2-digit', day: '2-digit',
    }).format(new Date(ts * 1000));
  } catch { return ''; }
};

/** 详情页扩展数据，全部接口并行拉取，单个失败不影响其它 */
export async function lbExtras(symbol: string): Promise<LbExtras> {
  const empty: LbExtras = {
    depth: null, capitalFlow: null, shorts: null, ratings: null,
    shareholders: [], buybacks: null, companyActs: [],
  };
  if (!isLongbridgeConfigured()) return empty;

  const [depth, flow, pos, trades, ratings, holders, buybacks, acts] = await Promise.allSettled([
    lbDepth(symbol), lbCapitalFlow(symbol),
    lbShortPositions(symbol, 20), lbShortTrades(symbol, 20),
    lbInstitutionalRatings(symbol), lbShareholders(symbol),
    lbBuybacks(symbol), lbCompanyActs(symbol),
  ]);

  if (depth.status === 'fulfilled') {
    const d = depth.value;
    const mapSide = (side: any[]) =>
      (side || []).slice(0, 5).map((x) => ({
        position: Number(x.position) || 0,
        price: num(x.price),
        volume: num(x.volume),
      }));
    if (d.ask?.length || d.bid?.length) {
      empty.depth = { ask: mapSide(d.ask), bid: mapSide(d.bid) };
    }
  }

  if (flow.status === 'fulfilled') {
    const lines = (flow.value?.capital_flow_lines || []) as any[];
    if (lines.length) {
      const last = lines.slice(-20);
      empty.capitalFlow = {
        minutes: last.length,
        net: last.reduce((s, x) => s + (num(x.inflow) ?? 0), 0),
        lines: last.slice(-8).map((x) => ({ inflow: num(x.inflow), time: fmtSecDate(Number(x.timestamp)) })),
      };
    }
  }

  if (pos.status === 'fulfilled' || trades.status === 'fulfilled') {
    empty.shorts = {
      positions:
        pos.status === 'fulfilled'
          ? (pos.value?.data || []).slice(-6).map((x: any) => ({
              date: fmtSecDate(Number(x.timestamp)),
              amount: num(x.amount), balance: num(x.balance), rate: num(x.rate),
            }))
          : [],
      trades:
        trades.status === 'fulfilled'
          ? (trades.value?.data || []).slice(-6).map((x: any) => ({
              date: fmtSecDate(Number(x.timestamp)),
              amount: num(x.amount), balance: num(x.balance), rate: num(x.rate),
            }))
          : [],
    };
  }

  if (ratings.status === 'fulfilled') {
    const list = (ratings.value?.elist || []) as any[];
    // elist 部分标的按时间升序返回，取最后一条（最新）
    const latest = list[list.length - 1] || list[0];
    if (latest) {
      empty.ratings = {
        buy: Number(latest.buy) || 0, over: Number(latest.over) || 0,
        hold: Number(latest.hold) || 0, under: Number(latest.under) || 0,
        sell: Number(latest.sell) || 0, total: Number(latest.total) || 0,
        date: fmtSecDate(Number(latest.date)),
      };
    }
  }

  if (holders.status === 'fulfilled') {
    empty.shareholders = (holders.value?.shareholder_list || [])
      .slice(0, 5)
      .map((x: any) => ({
        name: x.shareholder_name || '',
        ratio: num(x.percent_of_shares),
        change: num(x.shares_changed),
        reportDate: x.report_date || '',
        type: x.institution_type || '',
      }));
  }

  if (buybacks.status === 'fulfilled') {
    const b = buybacks.value;
    const rb = b?.recent_buybacks;
    empty.buybacks = {
      netTtm: num(rb?.net_buyback_ttm),
      yieldTtm: rb?.net_buyback_yield_ttm || '',
      currency: rb?.currency || 'HKD',
      history: (b?.buyback_history || []).slice(0, 5).map((x: any) => ({
        year: x.fiscal_year || '',
        net: num(x.net_buyback),
        yield_: x.net_buyback_yield || '',
      })),
    };
  }

  if (acts.status === 'fulfilled') {
    empty.companyActs = (acts.value?.items || []).slice(0, 6).map((x: any) => ({
      desc: x.act_desc || '',
      action: x.action || x.act_type || '',
      date: x.date_str || '',
    }));
  }

  return empty;
}
