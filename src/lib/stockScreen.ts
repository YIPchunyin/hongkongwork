/**
 * 港股多因子选股引擎
 * 策略：「质量 + 价值 + 动量 + 低波 + 流动性」五因子复合评分
 * 数据源：东方财富（行情/估值/财务指标/历史K线）
 * 仅用于研究，不构成投资建议。
 */

const UA = 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125 Mobile Safari/537.36';

export interface ScreenFactorScores {
  value: number;    // 价值
  quality: number;  // 质量
  momentum: number; // 动量
  lowVol: number;   // 低波动
  liquidity: number;// 流动性
}

export interface ScreenStock {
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
  scores: ScreenFactorScores;
  total: number;
  tier: 'core' | 'watch' | 'pass';
  reasons: string[];
}

export interface ScreenResult {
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

const num = (v: unknown): number | null => {
  const n = typeof v === 'number' ? v : Number(v);
  return Number.isFinite(n) ? n : null;
};

// 东财列表接口不可用时的兜底池（港股大盘蓝筹，够跑一遍筛选）
const FALLBACK_UNIVERSE: { code: string; name: string }[] = [
  { code: '00700', name: '腾讯控股' }, { code: '09988', name: '阿里巴巴-W' },
  { code: '03690', name: '美团-W' }, { code: '01810', name: '小米集团-W' },
  { code: '00005', name: '汇丰控股' }, { code: '00388', name: '香港交易所' },
  { code: '00941', name: '中国移动' }, { code: '01299', name: '友邦保险' },
  { code: '02318', name: '中国平安' }, { code: '00883', name: '中国海洋石油' },
  { code: '00857', name: '中国石油股份' }, { code: '00386', name: '中国石油化工' },
  { code: '00939', name: '建设银行' }, { code: '01398', name: '工商银行' },
  { code: '03988', name: '中国银行' }, { code: '02388', name: '中银香港' },
  { code: '00688', name: '中国海外发展' }, { code: '01109', name: '华润置地' },
  { code: '00016', name: '新鸿基地产' }, { code: '00001', name: '长和' },
  { code: '00027', name: '银河娱乐' }, { code: '01928', name: '金沙中国' },
  { code: '00003', name: '香港中华煤气' }, { code: '00002', name: '中电控股' },
  { code: '00006', name: '电能实业' }, { code: '00011', name: '恒生银行' },
  { code: '02382', name: '舜宇光学科技' }, { code: '00981', name: '中芯国际' },
  { code: '01088', name: '中国神华' }, { code: '00836', name: '华润电力' },
  { code: '02020', name: '安踏体育' }, { code: '00992', name: '联想集团' },
  { code: '01044', name: '恒安国际' }, { code: '00291', name: '华润啤酒' },
  { code: '02331', name: '李宁' }, { code: '01177', name: '中国生物制药' },
  { code: '02269', name: '药明生物' }, { code: '06618', name: '京东健康' },
  { code: '09618', name: '京东集团-SW' }, { code: '09999', name: '网易-S' },
];

/** 候选池：港股主板按市值排序的前 N 只，剔除窝轮/牛熊/人民币柜台 */
async function fetchUniverse(limit: number): Promise<{ symbol: string; code: string; name: string }[]> {
  const url =
    'https://push2.eastmoney.com/api/qt/clist/get?pn=1&pz=' + Math.min(limit * 3, 400) +
    '&po=1&np=1&fltt=2&invt=2&fid=f20&fs=m:116&fields=f12,f13,f14,f20';
  let rows: any[] = [];
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const res = await fetch(url, {
        headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
        cache: 'no-store',
        signal: AbortSignal.timeout(20000),
      });
      if (!res.ok) throw new Error('universe ' + res.status);
      const json = await res.json();
      rows = json?.data?.diff || [];
      if (rows.length) break;
    } catch (e) {
      if (attempt === 1) console.error('候选池拉取失败：', e);
    }
  }

  if (rows.length === 0) {
    // 东财不可用时用兜底池，保证页面还能出结果
    return FALLBACK_UNIVERSE.slice(0, limit).map((x) => ({
      symbol: '116.' + x.code,
      code: x.code,
      name: x.name,
    }));
  }
  const out: { symbol: string; code: string; name: string }[] = [];
  for (const r of rows) {
    const code = String(r.f12 || '');
    const name = String(r.f14 || '');
    // 剔除窝轮(1xxxx)/牛熊(6xxxx)/人民币柜台(8xxxx)/名称含购沽牛熊
    if (/^[168]/.test(code)) continue;
    if (/[购沽牛熊]/.test(name)) continue;
    out.push({ symbol: String(r.f13) + '.' + code, code, name });
    if (out.length >= limit) break;
  }
  return out;
}

interface QuoteExt {
  code: string;
  price: number | null;
  pe: number | null;
  pb: number | null;
  marketCap: number | null;
  amount: number | null;
  chg60: number | null;
  chgYtd: number | null;
}

async function fetchQuoteBatch(symbols: string[]): Promise<Map<string, QuoteExt>> {
  const map = new Map<string, QuoteExt>();

  const BATCH = 60;
  for (let i = 0; i < symbols.length; i += BATCH) {
    const part = symbols.slice(i, i + BATCH);
    const url =
      'https://push2.eastmoney.com/api/qt/ulist.np/get?secids=' + part.join(',') +
      '&fields=f1,f2,f5,f6,f9,f12,f13,f14,f20,f23,f24,f25';
    try {
      const res = await fetch(url, {
        headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
        cache: 'no-store',
        signal: AbortSignal.timeout(10000),
      });
      if (!res.ok) continue;
      const json = await res.json();
      const rows: any[] = json?.data?.diff || [];
      for (const r of rows) {
        const code = String(r.f12 || '');
        const d = Number(r.f1) || 2;
        const scale = Math.pow(10, d);
        map.set(code, {
          code,
          price: num(r.f2) === null ? null : num(r.f2)! / scale,
          pe: num(r.f9) === null ? null : num(r.f9)! / 100,
          pb: num(r.f23) === null ? null : num(r.f23)! / 100,
          marketCap: num(r.f20),
          amount: num(r.f6),
          chg60: num(r.f24) === null ? null : num(r.f24)! / 100,
          chgYtd: num(r.f25) === null ? null : num(r.f25)! / 100,
        });
      }
    } catch {
      /* 单批失败跳过，后面用K线兜底 */
    }
  }

  // 东财拿不到时退回长桥（一次批量，上限 500）
  if (map.size === 0) {
    try {
      const { isLongbridgeConfigured, lbFetchQuotes } = await import('./longbridge');
      if (isLongbridgeConfigured()) {
        const items = symbols.map((sym) => ({ symbol: sym, code: sym.split('.')[1] || '', name: '' }));
        const lb = await lbFetchQuotes(items);
        for (const q of lb) {
          map.set(q.code, {
            code: q.code,
            price: q.price,
            pe: null,
            pb: null,
            marketCap: null,
            amount: q.amount,
            chg60: null,
            chgYtd: null,
          });
        }
      }
    } catch {
      /* 两个源都失败就靠 K 线 */
    }
  }

  return map;
}

interface Indicators {
  roe: number | null;
  profitYoY: number | null;
  revenueYoY: number | null;
  grossMargin: number | null;
  debtRatio: number | null;
  epsTtm: number | null;
  divYield: number | null;
  dps: number | null;
  peTtm: number | null;
  pbTtm: number | null;
  reportDate: string;
}

export async function fetchIndicators(code: string): Promise<Indicators | null> {
  const url =
    'https://datacenter-web.eastmoney.com/api/data/v1/get?reportName=RPT_HKF10_FN_MAININDICATOR' +
    '&columns=ALL&pageSize=2&filter=(SECUCODE%3D%22' + code + '.HK%22)&sortColumns=REPORT_DATE&sortTypes=-1';
  try {
    const res = await fetch(url, {
      headers: { 'User-Agent': UA, Referer: 'https://data.eastmoney.com/' },
      cache: 'no-store',
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) return null;
    const json = await res.json();
    const rows: any[] = json?.result?.data || [];
    if (!rows.length) return null;
    const r = rows[0];
    return {
      roe: num(r.ROE_YEARLY),
      profitYoY: num(r.HOLDER_PROFIT_YOY),
      revenueYoY: num(r.OPERATE_INCOME_YOY),
      grossMargin: num(r.GROSS_PROFIT_RATIO),
      debtRatio: num(r.DEBT_ASSET_RATIO),
      epsTtm: num(r.EPS_TTM),
      divYield: num(r.DIVIDEND_RATE),
      dps: num(r.DPS_HKD),
      peTtm: num(r.PE_TTM),
      pbTtm: num(r.PB_TTM),
      reportDate: String(r.REPORT_DATE || '').slice(0, 10),
    };
  } catch {
    return null;
  }
}

interface KlineStats {
  momentum3m: number | null;
  momentum6m: number | null;
  volAnnual: number | null;
  maxDrawdown: number | null;
}

async function fetchKlineStats(symbol: string): Promise<KlineStats | null> {
  const code = symbol.split('.')[1] || '';

  // 长桥优先（官方接口，限并发 5；失败回退东财）
  try {
    const { isLongbridgeConfigured, lbFetchDailyBars } = await import('./longbridge');
    if (isLongbridgeConfigured()) {
      const bars = await lbFetchDailyBars(code, '1y');
      const s = statsFromCloses(bars.map((b) => b.adjClose));
      if (s) return s;
    }
  } catch {
    /* 回退到东财 */
  }

  const url =
    'https://push2his.eastmoney.com/api/qt/stock/kline/get?secid=' + symbol +
    '&klt=101&fqt=1&lmt=250&end=20500101&fields1=f1,f2,f3,f4,f5,f6&fields2=f51,f52,f53,f54,f55,f56,f57,f58,f59,f60,f61';
  try {
    const res = await fetch(url, {
      headers: { 'User-Agent': UA, Referer: 'https://quote.eastmoney.com/' },
      cache: 'no-store',
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) return null;
    const json = await res.json();
    const lines: string[] = json?.data?.klines || [];
    if (lines.length < 30) return null;
    const closes = lines.map((l) => num(l.split(',')[2])).filter((v): v is number => v !== null);
    return statsFromCloses(closes);
  } catch {
    return null;
  }
}

/** 从收盘价序列计算动量/波动率/回撤 */
function statsFromCloses(closes: number[]): KlineStats | null {
  if (closes.length < 30) return null;

  const last = closes[closes.length - 1];
  const momentum3m = closes.length >= 64 ? last / closes[closes.length - 64] - 1 : null;
  const momentum6m = closes.length >= 127 ? last / closes[closes.length - 127] - 1 : null;

  // 年化波动率（日对数收益）
  const rets: number[] = [];
  for (let i = 1; i < closes.length; i++) rets.push(Math.log(closes[i] / closes[i - 1]));
  const mean = rets.reduce((a, b) => a + b, 0) / rets.length;
  const variance = rets.reduce((a, b) => a + (b - mean) * (b - mean), 0) / (rets.length - 1);
  const volAnnual = Math.sqrt(variance) * Math.sqrt(252);

  // 最大回撤
  let peak = closes[0];
  let mdd = 0;
  for (const c of closes) {
    if (c > peak) peak = c;
    const dd = c / peak - 1;
    if (dd < mdd) mdd = dd;
  }

  return { momentum3m, momentum6m, volAnnual, maxDrawdown: mdd };
}

/** 小并发池 */
async function pool<T, R>(items: T[], worker: (item: T) => Promise<R>, concurrency = 6): Promise<(R | null)[]> {
  const out: (R | null)[] = new Array(items.length).fill(null);
  let idx = 0;
  async function run() {
    while (idx < items.length) {
      const i = idx++;
      try {
        out[i] = await worker(items[i]);
      } catch {
        out[i] = null;
      }
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, run));
  return out;
}

/** 百分位排名（0-100），betterIsHigher=false 表示数值越小越好（自动反向） */
function pctRank(values: (number | null)[]): (number | null)[] {
  const valid = values
    .map((v, i) => ({ v: v as number, i }))
    .filter((x) => x.v !== null);
  if (valid.length === 0) return values.map(() => null);
  const sorted = [...valid].sort((a, b) => a.v - b.v);
  const out: (number | null)[] = new Array(values.length).fill(null);
  const n = sorted.length;
  sorted.forEach((item, rank) => {
    out[item.i] = (rank / (n - 1)) * 100;
  });
  return out;
}

const inv = (p: number | null) => (p === null ? null : 100 - p);

function mean(...vals: (number | null)[]): number | null {
  const ok = vals.filter((v): v is number => v !== null);
  if (ok.length === 0) return null;
  return ok.reduce((a, b) => a + b, 0) / ok.length;
}

export async function runScreen(limit = 100): Promise<ScreenResult> {
  const asOf = new Date().toISOString();
  // 每只股票要拉 K 线和财务，限 60 只以内，否则在 serverless 上容易超时
  const cap = Math.min(limit, 60);
  const universe = await fetchUniverse(cap);
  const symbols = universe.map((u) => u.symbol);

  const [quotes, indicators, klines] = await Promise.all([
    fetchQuoteBatch(symbols),
    pool(universe, (u) => fetchIndicators(u.code), 5),
    // 长桥限制并发 ≤5
    pool(universe, (u) => fetchKlineStats(u.symbol), 5),
  ]);

  // 组装原始数据
  interface Raw {
    code: string;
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
  }

  const raws: Raw[] = universe.map((u, i) => {
    const q = quotes.get(u.code);
    const ind = indicators[i];
    const k = klines[i];
    return {
      code: u.code,
      name: u.name,
      price: q?.price ?? null,
      // 估值优先用财务接口的 TTM，缺失时退回行情字段
      pe: ind?.peTtm ?? q?.pe ?? null,
      pb: ind?.pbTtm ?? q?.pb ?? null,
      marketCap: q?.marketCap ?? null,
      amount: q?.amount ?? null,
      divYield: ind?.divYield ?? null,
      roe: ind?.roe ?? null,
      profitYoY: ind?.profitYoY ?? null,
      revenueYoY: ind?.revenueYoY ?? null,
      grossMargin: ind?.grossMargin ?? null,
      debtRatio: ind?.debtRatio ?? null,
      momentum3m: k?.momentum3m ?? (typeof q?.chg60 === 'number' ? q.chg60 : null),
      momentum6m: k?.momentum6m ?? null,
      volAnnual: k?.volAnnual ?? null,
      maxDrawdown: k?.maxDrawdown ?? null,
    };
  });

  // 硬性排除：亏损（PE<=0 或缺失）、无财务数据、成交额过低
  const MIN_AMOUNT = 5e7; // 5000 万港元
  const eligible = raws.filter((r) => {
    if (r.pe === null || r.pe <= 0) return false;
    if (r.roe === null) return false;
    if (r.amount === null || r.amount < MIN_AMOUNT) return false;
    return true;
  });

  // 因子原始序列
  const peP = pctRank(eligible.map((r) => r.pe));
  const pbP = pctRank(eligible.map((r) => r.pb));
  const divP = pctRank(eligible.map((r) => r.divYield));
  const roeP = pctRank(eligible.map((r) => r.roe));
  const profitP = pctRank(eligible.map((r) => r.profitYoY));
  const grossP = pctRank(eligible.map((r) => r.grossMargin));
  const debtP = pctRank(eligible.map((r) => r.debtRatio));
  const mom3P = pctRank(eligible.map((r) => r.momentum3m));
  const mom6P = pctRank(eligible.map((r) => r.momentum6m));
  const volP = pctRank(eligible.map((r) => r.volAnnual));
  const mddP = pctRank(eligible.map((r) => r.maxDrawdown));
  const amtP = pctRank(eligible.map((r) => (r.amount === null ? null : Math.log10(r.amount))));
  const capP = pctRank(eligible.map((r) => (r.marketCap === null ? null : Math.log10(r.marketCap))));

  const screened: ScreenStock[] = eligible.map((r, i) => {
    const value = mean(inv(peP[i]), inv(pbP[i]), divP[i]);
    const quality = mean(roeP[i], profitP[i], grossP[i], inv(debtP[i]));
    const momentum = mean(mom3P[i], mom6P[i]);
    const lowVol = mean(inv(volP[i]), inv(mddP[i]));
    const liquidity = mean(amtP[i], capP[i]);

    const fv = value ?? 50;
    const fq = quality ?? 50;
    const fm = momentum ?? 50;
    const fl = lowVol ?? 50;
    const fx = liquidity ?? 50;
    const total = fv * 0.2 + fq * 0.25 + fm * 0.2 + fl * 0.15 + fx * 0.2;

    const tier: ScreenStock['tier'] = total >= 65 ? 'core' : total >= 55 ? 'watch' : 'pass';

    // 一句话理由：取最强的前三项
    const reasons: string[] = [];
    const pct = (v: number | null) => (v === null ? null : v.toFixed(1) + '%');
    const pctSigned = (v: number | null) => (v === null ? null : (v > 0 ? '+' : '') + v.toFixed(1) + '%');
    if (r.roe !== null && r.roe >= 12) reasons.push('ROE ' + r.roe.toFixed(1) + '%');
    if (r.divYield !== null && r.divYield >= 3.5) reasons.push('股息率 ' + r.divYield.toFixed(1) + '%');
    if (r.pe !== null && r.pe <= 12) reasons.push('PE ' + r.pe.toFixed(1) + ' 低估值');
    if (r.profitYoY !== null && r.profitYoY >= 15) reasons.push('净利' + pctSigned(r.profitYoY));
    if (r.momentum3m !== null && r.momentum3m >= 0.05) reasons.push('3个月' + pctSigned(r.momentum3m * 100));
    if (r.debtRatio !== null && r.debtRatio > 0 && r.debtRatio <= 30) reasons.push('负债率仅' + r.debtRatio.toFixed(0) + '%');
    if (r.maxDrawdown !== null && r.maxDrawdown >= -0.15) reasons.push('回撤仅' + pct(r.maxDrawdown * 100));
    if (reasons.length === 0) reasons.push('因子均衡，无突出短板');

    return {
      code: r.code,
      symbol: universe.find((u) => u.code === r.code)?.symbol || '116.' + r.code,
      name: r.name,
      price: r.price,
      pe: r.pe,
      pb: r.pb,
      marketCap: r.marketCap,
      amount: r.amount,
      divYield: r.divYield,
      roe: r.roe,
      profitYoY: r.profitYoY,
      revenueYoY: r.revenueYoY,
      grossMargin: r.grossMargin,
      debtRatio: r.debtRatio,
      momentum3m: r.momentum3m,
      momentum6m: r.momentum6m,
      volAnnual: r.volAnnual,
      maxDrawdown: r.maxDrawdown,
      scores: {
        value: Math.round(fv),
        quality: Math.round(fq),
        momentum: Math.round(fm),
        lowVol: Math.round(fl),
        liquidity: Math.round(fx),
      },
      total: Math.round(total * 10) / 10,
      tier,
      reasons: reasons.slice(0, 3),
    };
  }).sort((a, b) => b.total - a.total);

  return {
    asOf,
    universeSize: universe.length,
    screenedCount: screened.length,
    top: screened,
    strategy: {
      name: '五因子复合选股（质量 + 价值 + 动量 + 低波 + 流动性）',
      weights: [
        { label: '质量 25%', weight: 25, items: ['ROE', '净利增速', '毛利率', '负债率(反向)'] },
        { label: '价值 20%', weight: 20, items: ['PE(反向)', 'PB(反向)', '股息率'] },
        { label: '动量 20%', weight: 20, items: ['3个月涨幅', '6个月涨幅'] },
        { label: '流动性 20%', weight: 20, items: ['日均成交额', '总市值'] },
        { label: '低波动 15%', weight: 15, items: ['年化波动率(反向)', '最大回撤(反向)'] },
      ],
      exclusions: [
        '亏损股（PE ≤ 0）',
        '日均成交额低于 5000 万港元',
        '窝轮 / 牛熊证 / 人民币柜台',
        '缺少财务数据的股票',
      ],
      tiers: [
        { label: '🌟 核心关注（买入候选）', range: '综合分 ≥ 65' },
        { label: '👀 观察', range: '55 ~ 65' },
        { label: '暂不关注', range: '< 55' },
      ],
    },
  };
}
