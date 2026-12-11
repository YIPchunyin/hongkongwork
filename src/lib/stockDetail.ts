/**
 * 股票详情聚合：行情 + 公司信息 + 估值/分红/分析师预期（长桥）+ 财务（东财兜底）+ 技术面 + 因子评分 + 规则化建议
 * 仅用于研究，不构成投资建议。
 */
import { sma, rsi } from './quant';
import type { Bar } from './quant';
import { fetchDailyBars } from './stockData';
import { fetchIndicators } from './stockScreen';
import { getScreen } from './screenCache';
import { getFundamentalContext, isLongbridgeConfigured, lbExtras, toLbSymbol } from './longbridge';
import type { LbExtras } from './longbridge';

const num = (v: unknown): number | null => {
  const n = typeof v === 'number' ? v : Number(v);
  return Number.isFinite(n) ? n : null;
};

export interface StockDetail {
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

function lastMetricPoint(points: { value?: string }[]): number | null {
  for (let i = points.length - 1; i >= 0; i--) {
    const v = num(points[i]?.value);
    if (v !== null) return v;
  }
  return null;
}

export async function buildStockDetail(code: string): Promise<StockDetail> {
  const lb = toLbSymbol(code);

  // 并行：K线（技术面）、财务（东财）
  const [bars, financials] = await Promise.all([
    fetchDailyBars(code, '1y').catch(() => null as Bar[] | null),
    fetchIndicators(code),
  ]);

  // 选股评分（共享缓存，独立等待）
  const screenData = await getScreen(100);
  const screenRow = screenData.top.find((s) => s.code === code) || null;

  // 技术面
  let tech: StockDetail['tech'] = null;
  let sparkline: StockDetail['sparkline'] = [];
  if (bars && bars.length >= 30) {
    const closes = bars.map((b) => b.adjClose);
    const n = closes.length;
    const last = closes[n - 1];
    const m5 = sma(closes, 5);
    const m20 = sma(closes, 20);
    const m60 = sma(closes, Math.min(60, n));
    const r14 = rsi(closes, 14);

    // 线性回归（最近 60 根），外推 20 天
    const k = Math.min(60, n);
    const xs: number[] = [];
    const ys: number[] = [];
    for (let i = n - k; i < n; i++) {
      xs.push(i);
      ys.push(closes[i]);
    }
    const mx = xs.reduce((a, b) => a + b, 0) / xs.length;
    const my = ys.reduce((a, b) => a + b, 0) / ys.length;
    let numr = 0;
    let deno = 0;
    for (let i = 0; i < xs.length; i++) {
      numr += (xs[i] - mx) * (ys[i] - my);
      deno += (xs[i] - mx) * (xs[i] - mx);
    }
    const slope = deno > 0 ? numr / deno : null;
    const projected20d = slope !== null ? last + slope * 20 : null;

    // 波动率与回撤
    const rets: number[] = [];
    for (let i = 1; i < n; i++) rets.push(Math.log(closes[i] / closes[i - 1]));
    const meanR = rets.reduce((a, b) => a + b, 0) / rets.length;
    const variance = rets.reduce((a, b) => a + (b - meanR) * (b - meanR), 0) / (rets.length - 1);
    const volAnnual = Math.sqrt(variance) * Math.sqrt(252);
    let peak = closes[0];
    let mdd = 0;
    for (const c of closes) {
      if (c > peak) peak = c;
      const dd = c / peak - 1;
      if (dd < mdd) mdd = dd;
    }

    tech = {
      ma5: m5[m5.length - 1] ?? null,
      ma20: m20[m20.length - 1] ?? null,
      ma60: m60[m60.length - 1] ?? null,
      rsi14: r14[r14.length - 1] ?? null,
      high52w: Math.max(...closes),
      low52w: Math.min(...closes),
      momentum3m: n >= 64 ? last / closes[n - 64] - 1 : null,
      momentum6m: n >= 127 ? last / closes[n - 127] - 1 : null,
      volAnnual,
      maxDrawdown: mdd,
      slopePerDay: slope,
      projected20d,
      projectedPct20d: projected20d !== null && last > 0 ? projected20d / last - 1 : null,
    };

    // 缩略走势（最近 120 根）
    sparkline = bars.slice(-120).map((b) => ({ date: b.date, close: b.adjClose }));
  }

  // 长桥：公司信息 / 估值 / 分红 / 分析师预期
  let company: {
    name: string;
    companyName: string;
    category: string;
    chairman: string;
    manager: string;
    listingDate: string;
    website: string;
    employees: string;
  } | null = null;
  let valuation: StockDetail['valuation'] = null;
  let dividends: StockDetail['dividends'] = [];
  let forecast: StockDetail['forecast'] = null;
  let consensus: StockDetail['consensus'] = null;

  if (isLongbridgeConfigured()) {
    const fund = getFundamentalContext();

    // 公司信息
    try {
      const c = await fund.company(lb);
      company = {
        name: c.name || '',
        companyName: c.companyName || '',
        category: c.category || '',
        chairman: c.chairman || '',
        manager: c.manager || '',
        listingDate: c.listingDate || '',
        website: c.website || '',
        employees: c.employees || '',
      };
    } catch {}

    // 估值
    try {
      const v = await fund.valuation(lb);
      const m = v.metrics;
      valuation = {
        pe: lastMetricPoint(m.pe?.list ?? []),
        pb: lastMetricPoint(m.pb?.list ?? []),
        dvdYld: lastMetricPoint(m.dvdYld?.list ?? []),
        peMedian: num(m.pe?.median) ?? null,
        peHigh: num(m.pe?.high) ?? null,
        peLow: num(m.pe?.low) ?? null,
      };
    } catch {}

    // 分红
    try {
      const d = await fund.dividend(lb);
      dividends = (d.list || []).slice(0, 5).map((x: any) => ({
        desc: x.desc || '',
        exDate: x.exDate || '',
        paymentDate: x.paymentDate || '',
      }));
    } catch {}

    // 分析师 EPS 预测
    try {
      const f = await fund.forecastEps(lb);
      const it = f.items?.[f.items.length - 1];
      if (it) {
        forecast = {
          median: num(it.forecastEpsMedian) ?? null,
          mean: num(it.forecastEpsMean) ?? null,
          low: num(it.forecastEpsLowest) ?? null,
          high: num(it.forecastEpsHighest) ?? null,
          institutions: it.institutionTotal || 0,
          up: it.institutionUp || 0,
          down: it.institutionDown || 0,
          windowEnd: it.forecastEndDate ? new Date(it.forecastEndDate).toISOString().slice(0, 10) : '',
        };
      }
    } catch {}

    // 一致预期
    try {
      const c = await fund.consensus(lb);
      const report = c.list?.[c.currentIndex] ?? c.list?.[c.list.length - 1];
      if (report) {
        consensus = {
          periodText: report.periodText || '',
          details: (report.details || []).slice(0, 10).map((x: any) => ({
            name: x.name || '',
            actual: x.actual || '',
            estimate: x.estimate || '',
            compDesc: x.compDesc || '',
          })),
        };
      }
    } catch {}
  }

  // 报价（长桥优先，兜底到行情源）
  let quote: StockDetail['quote'] = null;
  try {
    const { lbFetchQuotes } = await import('./longbridge');
    if (isLongbridgeConfigured()) {
      const qs = await lbFetchQuotes([{ symbol: '116.' + code, code, name: company?.name || '' }]);
      const q = qs[0];
      if (q) {
        quote = {
          price: q.price,
          change: q.change,
          changePct: q.changePct,
          open: q.open,
          high: q.high,
          low: q.low,
          prevClose: q.prevClose,
          volume: q.volume,
          turnover: q.amount,
        };
      }
    }
  } catch {}

  // 建议（规则生成）
  const advice = buildAdvice({
    code,
    name: company?.name || screenRow?.name || '',
    total: screenRow?.total ?? null,
    tier: screenRow?.tier ?? null,
    reasons: screenRow?.reasons ?? [],
    pe: financials?.peTtm ?? valuation?.pe ?? screenRow?.pe ?? null,
    divYield: financials?.divYield ?? valuation?.dvdYld ?? screenRow?.divYield ?? null,
    epsTtm: financials?.epsTtm ?? null,
    tech,
    forecast,
  });

  // 扩展数据：盘口 / 资金 / 沽空 / 评级 / 股东 / 回购 / 公司行动
  let extras: LbExtras | undefined;
  if (isLongbridgeConfigured()) {
    try {
      extras = await lbExtras(toLbSymbol(code));
    } catch {}
  }

  return {
    code,
    quote,
    company,
    valuation,
    dividends,
    forecast,
    consensus,
    financials: financials
      ? {
          roe: financials.roe,
          profitYoY: financials.profitYoY,
          revenueYoY: financials.revenueYoY,
          grossMargin: financials.grossMargin,
          debtRatio: financials.debtRatio,
          epsTtm: financials.epsTtm,
          peTtm: financials.peTtm,
          pbTtm: financials.pbTtm,
          divYield: financials.divYield,
          reportDate: financials.reportDate,
        }
      : null,
    tech,
    sparkline,
    scores: screenRow
      ? {
          value: screenRow.scores.value,
          quality: screenRow.scores.quality,
          momentum: screenRow.scores.momentum,
          lowVol: screenRow.scores.lowVol,
          liquidity: screenRow.scores.liquidity,
          total: screenRow.total,
          tier: screenRow.tier,
          reasons: screenRow.reasons,
        }
      : null,
    advice,
    extras,
  };
}

interface AdviceInput {
  code: string;
  name: string;
  total: number | null;
  tier: 'core' | 'watch' | 'pass' | null;
  reasons: string[];
  pe: number | null;
  divYield: number | null;
  epsTtm: number | null;
  tech: StockDetail['tech'];
  forecast: StockDetail['forecast'];
}

/** 规则化建议：只基于数据事实，不构成投资建议 */
function buildAdvice(input: AdviceInput): string[] {
  const out: string[] = [];
  const { tech, forecast, pe, divYield, epsTtm } = input;

  // 1) 综合评分
  if (input.tier === 'core') {
    out.push(`综合评分 ${input.total?.toFixed(0) ?? '--'} 处于全市场前列（核心关注档），五因子整体均衡。`);
  } else if (input.tier === 'watch') {
    out.push(`综合评分 ${input.total?.toFixed(0) ?? '--'} 处于中上档（观察档），部分因子存在短板。`);
  } else {
    out.push(`综合评分 ${input.total?.toFixed(0) ?? '--'} 偏低，模型暂不推荐重点配置。`);
  }
  if (input.reasons.length) out.push(`入选理由：${input.reasons.join('；')}。`);

  // 2) 技术面
  if (tech) {
    if (tech.ma5 !== null && tech.ma20 !== null) {
      out.push(tech.ma5 > tech.ma20 ? '短期均线多头排列（MA5 在 MA20 之上），趋势偏强。' : '短期均线空头排列（MA5 在 MA20 之下），趋势偏弱。');
    }
    if (tech.rsi14 !== null) {
      if (tech.rsi14 <= 30) out.push(`RSI ${tech.rsi14.toFixed(0)} 处于超卖区，短线或有技术性反弹，但也可能继续阴跌。`);
      else if (tech.rsi14 >= 70) out.push(`RSI ${tech.rsi14.toFixed(0)} 处于超买区，追高需警惕回调。`);
    }
    if (tech.low52w !== null && tech.high52w !== null) {
      const last = tech.ma20 ?? null;
      if (last !== null && tech.high52w > 0 && last <= tech.low52w * 1.05) out.push('股价接近 52 周低位区域。');
      if (last !== null && tech.high52w > 0 && last >= tech.high52w * 0.95) out.push('股价接近 52 周高位区域，注意追高风险。');
    }
  }

  // 3) 估值与股息
  if (pe !== null && pe > 0 && pe <= 12) out.push(`PE ${pe.toFixed(1)} 处于低估值区间，安全边际相对充足。`);
  if (divYield !== null && divYield >= 4) out.push(`股息率 ${divYield.toFixed(1)}%，适合偏收息的策略。`);

  // 4) 分析师预期
  if (forecast && forecast.median !== null && epsTtm !== null && epsTtm > 0) {
    const chg = (forecast.median / epsTtm - 1) * 100;
    const dir = chg >= 0 ? '增长' : '下降';
    const who = forecast.institutions > 0 ? `${forecast.institutions} 家机构` : '分析师';
    const adj = forecast.up > 0 || forecast.down > 0 ? `（上调 ${forecast.up} 家 / 下调 ${forecast.down} 家）` : '';
    out.push(
      `${who}对下个财年 EPS 的中位预期为 ${forecast.median.toFixed(2)}，较当前 TTM 预计${dir} ${Math.abs(chg).toFixed(0)}%${adj}。`
    );
  }

  // 5) 操作倾向（规则组合）
  const up = tech && tech.ma5 !== null && tech.ma20 !== null && tech.ma5 > tech.ma20;
  const strong = input.tier === 'core';
  const ok = input.tier === 'watch';
  if (strong && up) out.push('模型评分高且趋势向上：可作为核心关注标的，建议分批、控制单只仓位。');
  else if (strong && !up) out.push('模型评分高但短期趋势走弱：可等待企稳信号（如 MA5 上穿 MA20）再考虑介入。');
  else if (ok && up) out.push('评分中上、趋势向上：适合列入观察名单，结合回调分批关注。');
  else if (ok && !up) out.push('评分中上但趋势偏弱：建议继续观察，暂不急于介入。');
  else out.push('建议观望，等待评分或趋势改善。');

  out.push('⚠️ 以上由规则模型自动生成，仅供研究参考，不构成投资建议；股市有风险，入市需谨慎。');
  return out;
}
