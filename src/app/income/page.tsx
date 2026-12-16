'use client';

import { useState, useEffect, useCallback, useMemo, useRef } from 'react';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useAuth } from '@/components/AuthProvider';
import QuickAddCards, { buildPatterns, patternKey, type PatternItem } from '@/components/QuickAddCards';
import IncomeCharts from '@/components/IncomeCharts';
// Simple in-memory fetch cache with deduplication
const fetchCache = new Map<string, { data: any; timestamp: number }>();
const FETCH_CACHE_TTL = 15_000; // 15 seconds

async function cachedFetch(url: string): Promise<any> {
  const cached = fetchCache.get(url);
  if (cached && Date.now() - cached.timestamp < FETCH_CACHE_TTL) {
    return cached.data;
  }
  // Deduplicate in-flight requests
  const res = await fetch(url, { cache: 'no-cache' });
  const json = await res.json();
  fetchCache.set(url, { data: json, timestamp: Date.now() });
  return json;
}

// Clear all cached income API responses (force refetch after save/delete)
function clearIncomeCache() {
  for (const key of fetchCache.keys()) {
    if (key.includes('/api/income?')) fetchCache.delete(key);
  }
}

// 本地日期（不要用 toISOString，香港早上 8 点前会算成前一天）
function ymd(d: Date): string {
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
}
function todayStr(): string {
  return ymd(new Date());
}
function daysAgoStr(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() - days);
  return ymd(d);
}
function dateLabel(dateStr: string): string {
  const d = new Date(dateStr + 'T00:00:00');
  if (Number.isNaN(d.getTime())) return dateStr;
  return (d.getMonth() + 1) + '月' + d.getDate() + '日 周' + '日一二三四五六'[d.getDay()];
}




interface IncomeItem {
  _id: string;
  date: string;
  amount: number;
  note: string;
  shift: string;
  hours: number;
  industry: string;
  company: string;
}

interface Stats {
  totalIncome: number;
  totalHours: number;
  totalRecords: number;
  industries: string[];
  companies: string[];
  industryTotals: Record<string, number>;
  companyTotals: Record<string, number>;
  shiftTotals: Record<string, number>;
  categoryTotals: Record<string, number>;
  monthlyTotals: Record<string, number>;
}

  
export default function IncomePage() {
  const { user, loading } = useAuth();
  const router = useRouter();
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState<number | null>(now.getMonth() + 1);
  const [incomes, setIncomes] = useState<IncomeItem[]>([]);
  const [stats, setStats] = useState<Stats | null>(null);
  const [fetching, setFetching] = useState(true);
  const [page, setPage] = useState(1);

  // 加载进度：拉取期间平滑逼近 95%，完成后跳到 100%
  const [loader, setLoader] = useState<{ show: boolean; pct: number }>({ show: false, pct: 0 });
  const loaderShowTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const loaderTick = useRef<ReturnType<typeof setInterval> | null>(null);
  const loaderHideTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Add/Edit modal
  const [showModal, setShowModal] = useState(false);
  const [editItem, setEditItem] = useState<IncomeItem | null>(null);
  const [formDate, setFormDate] = useState('');
  const [formAmount, setFormAmount] = useState('');
  const [formNote, setFormNote] = useState('');
  const [formShift, setFormShift] = useState('早班');
  const [formHours, setFormHours] = useState('');
  const [formIndustry, setFormIndustry] = useState('地盘');
  const [formCompany, setFormCompany] = useState('国益');
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState('');
  const [selectedDay, setSelectedDay] = useState<any>(null);
  const [showAmount, setShowAmount] = useState(false);
  const [industryFilter, setIndustryFilter] = useState<string | null>(null);
  const [showFilter, setShowFilter] = useState(false);
  const [showCharts, setShowCharts] = useState(false);
  const [touchStart, setTouchStart] = useState<number | null>(null);
  const [touchEnd, setTouchEnd] = useState<number | null>(null);

  // 新增收入底部弹层：默认展示模板，点「新类型」才显示表单
  const [sheetView, setSheetView] = useState<'template' | 'form'>('template');
  const [quickDate, setQuickDate] = useState('');
  const [dayRecords, setDayRecords] = useState<IncomeItem[]>([]);
  // 模板多选（一次补记几条）
  const [selectedKeys, setSelectedKeys] = useState<Set<string>>(new Set());
  const [quickBusy, setQuickBusy] = useState(false);

  const companyColor = (com: string) => {
    const colors: Record<string, string> = {
      '国益': '#D4536A',   // 深粉红 - 纯色
      '煌府': '#3B7DD8',   // 蓝色 - 纯色
      '益哥': '#44A64D',   // 绿色 - 纯色
      '司': '#D97A2E',         // 橙色 - 纯色
    };
    return colors[com] || '#8B5CF6';  // 紫色 - 纯色
  };

  const companyGradient = (com: string) => {
    const grads: Record<string, string> = {
      '国益': 'linear-gradient(135deg, #D4536A, #E8839A)',
      '煌府': 'linear-gradient(135deg, #3B7DD8, #6BA3E8)',
      '益哥': 'linear-gradient(135deg, #44A64D, #7ACC82)',
      '司': 'linear-gradient(135deg, #D97A2E, #E8A86A)',
    };
    return grads[com] || 'linear-gradient(135deg, #8B5CF6, #B794F4)';  // 紫色 - 渐变
  };

  const buildCalendarDays = (yr: number, mo: number, items: IncomeItem[]) => {
    const daysInMonth = new Date(yr, mo, 0).getDate();
    const firstDay = new Date(yr, mo - 1, 1).getDay();
    const dayMap: Record<number, { dateNum: number; total: number; records: IncomeItem[]; companies: string[] }> = {};
    items.forEach(item => {
      if (!item.date) return;
      const d = parseInt(item.date.substring(8, 10));
      if (!dayMap[d]) dayMap[d] = { dateNum: d, total: 0, records: [], companies: [] as string[] };
      dayMap[d].total += item.amount;
      dayMap[d].records.push(item);
      if (item.company && !dayMap[d].companies.includes(item.company)) dayMap[d].companies.push(item.company);
    });
    const weeks: any[][] = [];
    let week: any[] = [];
    for (let i = 0; i < firstDay; i++) week.push(null);
    for (let d = 1; d <= daysInMonth; d++) {
      week.push(dayMap[d] || { dateNum: d, total: 0, records: [], companies: [] as string[] });
      if (week.length === 7) { weeks.push(week); week = []; }
    }
    if (week.length > 0) { while (week.length < 7) week.push(null); weeks.push(week); }
    return weeks;
  };

  const renderShiftGroup = (recs: IncomeItem[]) => {
    const groups: Record<string, number> = {};
    recs.forEach(r => {
      const key = r.company || '其他';
      groups[key] = (groups[key] || 0) + r.amount;
    });
    return Object.entries(groups).map(([com, amt]) => (
      <div key={com} className="flex items-center gap-0.5 text-[9px] sm:text-[10px] leading-tight">
        <span className="w-1.5 h-1.5 rounded-sm flex-shrink-0" style={{ backgroundColor: companyColor(com) }} />
        <span className="font-bold" style={{ color: companyColor(com) }}>+{amt.toFixed(0)}</span>
      </div>
    ));
  };
  const monthKey = month ? year + '-' + String(month).padStart(2, '0') : String(year);
  const monthLabel = month ? year + "年" + String(month).padStart(2, "0") + "月" : year + "年 (全年)";

  const startLoader = () => {
    if (loaderHideTimer.current) {
      clearTimeout(loaderHideTimer.current);
      loaderHideTimer.current = null;
    }
    // 已经有进度条在跑就不重启
    if (loaderShowTimer.current || loaderTick.current) return;

    // 请求很快的话不闪一下进度层，超过 150ms 才显示
    loaderShowTimer.current = setTimeout(() => {
      loaderShowTimer.current = null;
      setLoader({ show: true, pct: 6 });
      loaderTick.current = setInterval(() => {
        setLoader((l) => {
          if (!l.show || l.pct >= 95) return l;
          return { ...l, pct: Math.min(95, l.pct + Math.max(0.7, (95 - l.pct) * 0.07)) };
        });
      }, 90);
    }, 150);
  };

  const finishLoader = () => {
    if (loaderShowTimer.current) {
      clearTimeout(loaderShowTimer.current);
      loaderShowTimer.current = null;
      return;
    }
    if (!loaderTick.current) return;
    clearInterval(loaderTick.current);
    loaderTick.current = null;
    setLoader({ show: true, pct: 100 });
    loaderHideTimer.current = setTimeout(() => setLoader({ show: false, pct: 0 }), 450);
  };

  useEffect(() => {
    return () => {
      if (loaderShowTimer.current) clearTimeout(loaderShowTimer.current);
      if (loaderTick.current) clearInterval(loaderTick.current);
      if (loaderHideTimer.current) clearTimeout(loaderHideTimer.current);
    };
  }, []);

  const fetchIncomes = useCallback(async () => {
    setFetching(true);
    startLoader();
    try {
      const res = await cachedFetch('/api/income?year=' + (year || '') + '&month=' + (month ? String(month) : '') + '&page=' + page + '&limit=2000' + (industryFilter ? '&industry=' + encodeURIComponent(industryFilter) : ''));
      
      if (res.success) {
        setIncomes(res.data.items);
        setStats(res.data.stats);
      }
    } catch {} finally { setFetching(false); finishLoader(); }
  }, [year, month, page, industryFilter]);

  useEffect(() => { if (user) fetchIncomes(); }, [user, fetchIncomes]);

  // 弹层打开时锁住背景滚动，Esc 关闭
  useEffect(() => {
    if (!showModal) return;
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') setShowModal(false); };
    window.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = prev;
      window.removeEventListener('keydown', onKey);
    };
  }, [showModal]);

  // 选中日期当天的已有记录：标记「当天已记」+ 显示合计，补记旧日期的收入时不会重复记错
  useEffect(() => {
    if (!showModal || !quickDate) return;
    const y = Number(quickDate.slice(0, 4));
    const m = Number(quickDate.slice(5, 7));
    const filterDay = (items: IncomeItem[]) => items.filter((i) => (i.date || '').slice(0, 10) === quickDate);
    if (y === year && m === month) {
      setDayRecords(filterDay(incomes));
      return;
    }
    let cancelled = false;
    (async () => {
      try {
        const res = await cachedFetch('/api/income?year=' + y + '&month=' + m + '&page=1&limit=500');
        if (cancelled) return;
        setDayRecords(res && res.success ? filterDay(res.data.items) : []);
      } catch {
        if (!cancelled) setDayRecords([]);
      }
    })();
    return () => { cancelled = true; };
  }, [showModal, quickDate, incomes, year, month]);
  // Memoized calendar weeks
  const calendarWeeks = useMemo(() => {
    if (!month || !year || incomes.length === 0) return [];
    return buildCalendarDays(year, month, incomes);
  }, [year, month, incomes]);
  // Memoized daily totals for calendar
  const dailyTotalMap = useMemo(() => {
    const map = {} as Record<string, number>;
    incomes.forEach(i => {
      const d = i.date?.substring(0, 10);
      if (d) map[d] = (map[d] || 0) + i.amount;
    });
    return map;
  }, [incomes]);

  const maxAmountInMonth = useMemo(() => {
    const vals = Object.values(dailyTotalMap);
    return vals.length > 0 ? Math.max(...vals) : 0;
  }, [dailyTotalMap]);

  const patterns = useMemo(() => buildPatterns(incomes), [incomes]);
  const selectedPatterns = useMemo(
    () => patterns.filter((p) => selectedKeys.has(patternKey(p))),
    [patterns, selectedKeys]
  );
  const selectedTotal = selectedPatterns.reduce((sum, p) => sum + (p.amount || 0), 0);

  const toggleSelect = (key: string) => {
    setSelectedKeys((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  const closeSheet = () => {
    setShowModal(false);
    setSelectedKeys(new Set());
  };

  const openAdd = () => {
    setEditItem(null);
    setSheetView('template');
    setSelectedKeys(new Set());
    setQuickDate(todayStr());
    setFormDate(todayStr());
    setFormAmount('');
    setFormNote('');
    setFormShift('早班');
    setFormHours('');
    setFormIndustry('地盘');
    setFormCompany('国益');
    setShowModal(true);
  };

  const openEdit = (item: IncomeItem) => {
    setEditItem(item);
    setSheetView('form');
    setSelectedKeys(new Set());
    setFormDate(item.date?.substring(0, 10) || '');
    setFormAmount(String(item.amount));
    setFormNote(item.note);
    setFormShift(item.shift);
    setFormHours(String(item.hours));
    setFormIndustry(item.industry);
    setFormCompany(item.company);
    setShowModal(true);
  };

  // 从模板切到手动表单时，把选好的日期带过去
  const switchToForm = () => {
    setFormDate(quickDate || todayStr());
    setSheetView('form');
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!formDate || !formAmount) { alert('请填写日期和金额'); return; }
    setSaving(true);
    try {
      const body = {
        date: formDate, amount: parseFloat(formAmount),
        note: formNote,
        shift: formShift, hours: formHours ? parseFloat(formHours) : 0,
        industry: formIndustry, company: formCompany,
      };
      let res;
      if (editItem) {
        res = await fetch('/api/income/' + editItem._id, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      } else {
        res = await fetch('/api/income', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      }
      const json = await res.json();
      if (json.success) {
        setShowModal(false);
        clearIncomeCache();
        fetchIncomes();
      } else {
        alert(json.error || '保存失败');
      }
    } catch { alert('保存失败'); }
    finally { setSaving(false); }
  };

  const toQuickItem = (p: PatternItem) => ({
    industry: p.industry, company: p.company, shift: p.shift,
    hours: p.hours, amount: p.amount, note: '',
  });

  const handleAddOne = (p: PatternItem) => { void handleQuickAdd([toQuickItem(p)]); };

  const submitSelected = async () => {
    if (selectedPatterns.length === 0 || quickBusy) return;
    setQuickBusy(true);
    const ok = await handleQuickAdd(selectedPatterns.map(toQuickItem));
    setQuickBusy(false);
    if (ok) setSelectedKeys(new Set());
  };

  // 常用工作卡片：点一下就入账；勾选多张后一次提交（同一天打几份工 / 补记旧日期）
  const handleQuickAdd = async (items: any[]): Promise<boolean> => {
    if (items.length === 0) return false;
    const date = quickDate || todayStr();
    try {
      for (const it of items) {
        const res = await fetch('/api/income', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            date,
            amount: Number(it.amount) || 0,
            note: it.note || '',
            shift: it.shift || '',
            hours: Number(it.hours) || 0,
            industry: it.industry || '',
            company: it.company || '',
          }),
        });
        const json = await res.json();
        if (!json.success) {
          alert(json.error || '保存失败');
          return false;
        }
      }
      // 新增成功后直接关掉「新增收入」弹层
      setShowModal(false);
      setToast(`已添加 ${items.length} 条 · ${dateLabel(date)}`);
      setTimeout(() => setToast(''), 2500);
      clearIncomeCache();
      fetchIncomes();
      return true;
    } catch {
      alert('保存失败');
      return false;
    }
  };

  const deleteIncome = async (id: string) => {
    if (!confirm('\u786e\u5b9a\u5220\u9664\u8fd9\u6761\u6536\u5165\u8bb0\u5f55\uff1f')) return;
    try {
      const res = await fetch('/api/income/' + id, { method: 'DELETE' });
      const json = await res.json();
      clearIncomeCache(); if (json.success) fetchIncomes();
      else alert(json.error || '删除失败');
    } catch { alert('删除失败'); }
  };

  // Month navigation
  const prevMonth = () => { if (month === null) return; if (month === 1) { setYear(year - 1); setMonth(12); } else { setMonth(month - 1); } setPage(1); };
  const nextMonth = () => { if (month === null) return; if (month === 12) { setYear(year + 1); setMonth(1); } else { setMonth(month + 1); } setPage(1); };

  if (!loading && !user) return <div className="text-center py-20 text-gray-500">请先登录</div>;

  const statCards = stats ? [
    { label: '💰 ' + monthLabel + ' 收入', value: '$ ' + stats.totalIncome.toFixed(0), color: 'text-white' },
    { label: '⏱️ ' + monthLabel + ' 工时', value: stats.totalHours.toFixed(1) + ' h', color: 'text-blue-600' },
    { label: '📋 ' + monthLabel + ' 笔数', value: stats.totalRecords + ' 笔', color: 'text-gray-800' },

  ] : [];

  const progressPct = Math.round(loader.show ? loader.pct : loading ? 8 : 0);
  const progressVisible = loader.show || loading;

  return (
    <div className="bg-gradient-to-br from-slate-50 via-white to-emerald-50/40 pb-20">
      {progressVisible && (
        <div className="fixed inset-0 z-[100] flex flex-col items-center justify-center bg-gradient-to-br from-slate-50 via-white to-emerald-50/70">
          <div className="relative flex h-44 w-44 items-center justify-center">
            <svg viewBox="0 0 120 120" className="h-44 w-44 -rotate-90">
              <defs>
                <linearGradient id="incomeProgressGrad" x1="0" y1="0" x2="1" y2="1">
                  <stop offset="0%" stopColor="#10B981" />
                  <stop offset="100%" stopColor="#059669" />
                </linearGradient>
              </defs>
              <circle cx="60" cy="60" r="52" fill="none" stroke="#E5E7EB" strokeWidth="10" />
              <circle
                cx="60" cy="60" r="52" fill="none"
                stroke="url(#incomeProgressGrad)" strokeWidth="10" strokeLinecap="round"
                strokeDasharray={2 * Math.PI * 52}
                strokeDashoffset={2 * Math.PI * 52 * (1 - progressPct / 100)}
                style={{ transition: 'stroke-dashoffset .12s linear' }}
              />
            </svg>
            <div className="absolute inset-0 flex flex-col items-center justify-center">
              <span className="text-5xl font-black tabular-nums text-gray-900">
                {progressPct}<span className="text-2xl font-bold text-gray-400">%</span>
              </span>
              <span className="mt-0.5 text-[10px] font-medium tracking-widest text-gray-400">LOADING</span>
            </div>
          </div>
          <p className="mt-5 text-base font-bold text-gray-700">正在加载收入数据…</p>
          <p className="mt-1 text-[11px] text-gray-400">正在汇总本月账单与统计，请稍候</p>
        </div>
      )}
      {/* Wave reveal overlay */}
      <div className="fixed inset-0 z-50 bg-[#f9fafb] animate-wave-reveal pointer-events-none" />
      {/* Aurora backgrounds */}
      <div className="fixed inset-0 overflow-hidden pointer-events-none z-0">
        <div className="absolute -top-40 -left-40 w-[600px] h-[600px] rounded-full bg-gradient-to-br from-green-300/20 via-emerald-300/15 to-transparent blur-3xl animate-aurora" />
        <div className="absolute top-1/3 -right-32 w-[500px] h-[500px] rounded-full bg-gradient-to-bl from-blue-300/15 via-cyan-300/10 to-transparent blur-3xl animate-aurora-delayed" />
        <div className="absolute -bottom-40 left-1/4 w-[700px] h-[700px] rounded-full bg-gradient-to-tr from-purple-300/10 via-pink-300/10 to-transparent blur-3xl animate-aurora-slow" />
      </div>
      {/* Floating particles */}
      <div className="fixed inset-0 overflow-hidden pointer-events-none z-[1]">
        <div className="absolute top-[15%] left-[10%] w-1.5 h-1.5 bg-emerald-400/40 rounded-full animate-particle"></div>
        <div className="absolute top-[25%] right-[15%] w-2 h-2 bg-blue-400/30 rounded-full animate-particle-d1"></div>
        <div className="absolute top-[45%] left-[20%] w-1 h-1 bg-purple-400/40 rounded-full animate-particle-d2"></div>
        <div className="absolute top-[55%] right-[25%] w-1.5 h-1.5 bg-blue-400/30 rounded-full animate-particle-d1"></div>
        <div className="absolute top-[75%] left-[30%] w-2 h-2 bg-blue-400/20 rounded-full animate-particle-d2"></div>
        <div className="absolute top-[35%] left-[60%] w-1 h-1 bg-pink-400/30 rounded-full animate-particle"></div>
        <div className="absolute top-[65%] right-[10%] w-1.5 h-1.5 bg-emerald-400/25 rounded-full animate-particle-d1"></div>
        <div className="absolute top-[85%] left-[50%] w-1 h-1 bg-purple-400/20 rounded-full animate-particle-d2"></div>
      </div>
      <div className="relative z-10 animate-fade-in">
        <div className="max-w-5xl mx-auto px-3 sm:px-6 pt-4"
      onTouchStart={(e) => setTouchStart(e.touches[0].clientX)}
      onTouchMove={(e) => setTouchEnd(e.touches[0].clientX)}
      onTouchEnd={() => {
        if (touchStart === null || touchEnd === null) return;
        const diff = touchStart - touchEnd;
        if (Math.abs(diff) > 80) {
          if (diff > 0) nextMonth(); else prevMonth();
        }
        setTouchStart(null);
        setTouchEnd(null);
      }}>

      {/* Month selector */}
      <div className="rounded-xl md:rounded-2xl px-2.5 py-[18px] md:py-[24px] md:px-3 mb-1.5 md:mb-2 text-white flex-shrink-0 glass-border-gradient" style={{background: "linear-gradient(135deg, rgba(16,185,129,0.85), rgba(5,150,105,0.9))", backdropFilter: "blur(20px)"}}>
        <div className="flex items-center justify-between">
          <button onClick={prevMonth} className={'p-2 hover:bg-white/70 rounded-xl transition-all hover:shadow-sm active:scale-90' + (month === null ? ' opacity-30 pointer-events-none' : '')}>
            <svg className="w-5 h-5 sm:w-6 sm:h-6 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}><path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" /></svg>
          </button>
          <div className="flex items-center gap-2">
            <span className="text-base sm:text-xl font-bold text-white">{monthLabel}</span>
            <button onClick={() => router.push('/income/annual?year=' + year)} className={"text-xs px-2.5 py-1 rounded-full font-medium transition-all " + (month === null ? "bg-green-600 text-white shadow-sm" : "bg-white/20 text-white hover:bg-white/30")}>&#x5168;&#x5e74;</button>

          </div>
          <button onClick={nextMonth} className={'p-2 hover:bg-white/70 rounded-xl transition-all hover:shadow-sm active:scale-90' + (month === null ? ' opacity-30 pointer-events-none' : '')}>
            <svg className="w-5 h-5 sm:w-6 sm:h-6 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}><path strokeLinecap="round" strokeLinejoin="round" d="M9 5l7 7-7 7" /></svg>
          </button>
        </div>
      </div>

      {/* Stats cards */}
      {stats && (
        <div className="flex flex-col gap-2 mb-3">
          {(() => {
            const today = new Date();
            const isCurrentMonth = year === today.getFullYear() && month === today.getMonth() + 1;
            const maxDay = isCurrentMonth ? today.getDate() : new Date(year, month || 1, 0).getDate();
            const totalDays = isCurrentMonth ? today.getDate() : maxDay;
            const workDates = new Set(incomes.map((i) => i.date?.substring(0, 10)).filter(Boolean));
            const adjustedWorkDays = [...workDates].filter(d => parseInt(d.substring(8)) <= totalDays).length;
            const restDays = Math.max(0, totalDays - adjustedWorkDays);
            const workRate = totalDays > 0 ? (adjustedWorkDays / totalDays * 100).toFixed(0) : '0';
            return (
              <>
                {/* 2x2 stats grid */}
                <div className="grid grid-cols-2 gap-2">
                  <div className="rounded-xl p-3 shadow-lg flex items-center justify-center gap-4" style={{background: "linear-gradient(135deg, #059669, #10B981)"}}>
                    {showAmount ? (
                      <>
                    <div className="flex flex-col items-center shrink-0">
                      <span className="text-lg">💰</span>
                      <span className="text-[10px] text-white/70 font-medium">收入</span>
                    </div>
                    <span className="text-lg sm:text-xl font-black text-white shrink-0">{statCards[0].value}</span>
                      </>
                    ) : (
                      <>
                    <span className="text-lg shrink-0">💪</span>
                    <span className="text-base sm:text-lg font-black text-white shrink-0">做牛做马</span>
                      </>
                    )}
                  </div>
                  <div className="rounded-xl p-3 shadow-lg flex items-center justify-center gap-4" style={{background: "linear-gradient(135deg, #4F46E5, #7C3AED)"}}>
                    <div className="flex flex-col items-center shrink-0">
                      <span className="text-lg">💼</span>
                      <span className="text-[10px] text-white/70 font-medium">天数</span>
                    </div>
                    <span className="text-lg sm:text-xl font-black text-white shrink-0">{adjustedWorkDays}<span className="text-sm font-bold text-white/60"> / {totalDays} 天</span></span>
                  </div>
                  <div className="rounded-xl p-3 shadow-lg flex items-center justify-center gap-4" style={{background: "linear-gradient(135deg, #2563EB, #0891B2)"}}>
                    <div className="flex flex-col items-center shrink-0">
                      <span className="text-lg">⏱️</span>
                      <span className="text-[10px] text-white/70 font-medium">工时</span>
                    </div>
                    <span className="text-lg sm:text-xl font-black text-white shrink-0">{statCards[1].value}</span>
                  </div>
                  <div className="rounded-xl p-3 shadow-lg flex items-center justify-center gap-4" style={{background: "linear-gradient(135deg, #7C3AED, #DB2777)"}}>
                    <div className="flex flex-col items-center shrink-0">
                      <span className="text-lg">📋</span>
                      <span className="text-[10px] text-white/70 font-medium">笔数</span>
                    </div>
                    <span className="text-lg sm:text-xl font-black text-white shrink-0">{statCards[2].value}</span>
                  </div>
                </div>
              </>
            );
          })()}
        </div>
      )}

      {/* Rest days & Advanced */}

      {/* Calendar View */}
      {fetching ? (
        <div className="flex items-center justify-center min-h-[400px]"><div className="w-14 h-14 border-[5px] border-blue-200 border-t-blue-600 rounded-full animate-spin" /></div>
      ) : (
        <div className="rounded-xl md:rounded-2xl overflow-hidden p-1 sm:p-3 glass-card mb-4">
          <div className="flex items-center justify-between mb-0.5 md:mb-1 flex-shrink-0 px-0.5 gap-1">
            {/* 🏭 Industry filter dropdown */}
            <div className="relative">
              <button onClick={() => setShowFilter(!showFilter)}
                className="text-xs px-2 py-1 rounded-lg font-medium transition-all flex items-center gap-1 hover:bg-gray-100 active:scale-95"
                title={industryFilter || '筛选行业'}>
                <span className="text-base">{industryFilter === '地盘' ? '🏗️' : industryFilter === '酒楼' ? '🍽️' : industryFilter === '补贴' ? '💰' : '🏭'}</span>
                <svg className={`w-3 h-3 text-gray-400 transition-transform ${showFilter ? 'rotate-180' : ''}`} fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}><path strokeLinecap="round" strokeLinejoin="round" d="M19 9l-7 7-7-7" /></svg>
              </button>
              {showFilter && (
                <>
                  <div className="fixed inset-0 z-40" onClick={() => setShowFilter(false)} />
                  <div className="absolute top-full left-0 mt-1 z-50 bg-white rounded-xl shadow-lg border border-gray-100 py-1 min-w-[100px] overflow-hidden">
                    {[null, '地盘', '酒楼', '补贴'].map((ind) => {
                      const label = ind || '全部';
                      const emoji = ind === '地盘' ? '🏗️' : ind === '酒楼' ? '🍽️' : ind === '补贴' ? '💰' : '🏭';
                      const active = industryFilter === ind;
                      return (
                        <button key={label} onClick={() => { setIndustryFilter(ind); setShowFilter(false); }}
                          className={`w-full text-left px-3 py-2 text-sm transition-colors flex items-center gap-2 ${
                            active ? 'bg-green-50 text-green-700 font-medium' : 'text-gray-600 hover:bg-gray-50'
                          }`}>
                          <span>{emoji}</span>
                          <span>{label}</span>
                          {active && <svg className="w-3.5 h-3.5 ml-auto text-green-500" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}><path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" /></svg>}
                        </button>
                      );
                    })}
                  </div>
                </>
              )}
            </div>
            <button onClick={() => setShowAmount(!showAmount)}
              className="text-xs px-2 py-1 rounded-lg font-medium transition-all flex items-center gap-1 hover:bg-gray-100 active:scale-95"
              title={showAmount ? '隐藏金额' : '显示金额'}>
              <svg className="w-3.5 h-3.5 text-gray-500" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                {showAmount ? (
                  <path strokeLinecap="round" strokeLinejoin="round" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" />
                ) : (
                  <path strokeLinecap="round" strokeLinejoin="round" d="M7 7h.01M7 3h5c.512 0 1.024.195 1.414.586l7 7a2 2 0 010 2.828l-7 7a2 2 0 01-2.828 0l-7-7A1.994 1.994 0 013 12V7a4 4 0 014-4z" />
                )}
              </svg>
              <span className="text-gray-400">{showAmount ? '💰' : '🏷️'}</span>
            </button>
          </div>
          {/* Day headers */}
          <div className="grid grid-cols-7 gap-0.5 sm:gap-1 mb-1 flex-shrink-0">
            {['日','一','二','三','四','五','六'].map(d => (
              <div key={d} className="text-center text-[10px] sm:text-xs font-bold text-gray-400 py-1 uppercase tracking-wider">{d}</div>
            ))}</div>
          {/* Calendar grid */}
          <div className="flex-1 min-h-0 overflow-y-auto md:overflow-visible">
          {calendarWeeks.map((week, wi) => (
            <div key={wi} className="grid grid-cols-7 gap-1 mb-1">
              {week.map((day, di) => {
                if (!day) return <div key={di} className="min-h-[60px] sm:min-h-[80px]" />;
                const { dateNum, records } = day;
                const hasData = records.length > 0;
                // Group by shift, then by company
                const morningRecs = records.filter((r: any) => r.shift === '早班' || r.shift === '日班');
                const nightRecs = records.filter((r: any) => r.shift === '晚班');
                const otherRecs = records.filter((r: any) => r.shift !== '早班' && r.shift !== '日班' && r.shift !== '晚班');
                const maxAmt = maxAmountInMonth > 0 ? maxAmountInMonth : 1;
                const groupByCompany = (recs: any[]) => {
                  const g = {} as Record<string, number>;
                  recs.forEach((r: any) => { const k = r.company || '其他'; g[k] = (g[k] || 0) + r.amount; });
                  return Object.entries(g).sort((a: any, b: any) => b[1] - a[1]);
                };
                const morningComps = groupByCompany(morningRecs);
                const nightComps = groupByCompany(nightRecs);
                const otherComps = groupByCompany(otherRecs);
                // 同一家公司可能同时出现在多个班次分组（如某天煌府既有早班又有晚班），
                // 所以 key 必须带上分组前缀，否则同一格子里会出现重复 key。
                const allBars: { com: string; amt: number; grp: string }[] = [];
                morningComps.forEach(([c, a]) => allBars.push({ com: c, amt: a, grp: 'morning' }));
                nightComps.forEach(([c, a]) => allBars.push({ com: c, amt: a, grp: 'night' }));
                otherComps.forEach(([c, a]) => allBars.push({ com: c, amt: a, grp: 'other' }));
                let cumPct = 0;
                return (
                  <button key={di}
                    onClick={() => hasData && setSelectedDay(day)}
                    className={'min-h-[60px] sm:min-h-[80px] rounded-lg p-3 text-left transition-all overflow-hidden relative flex items-center justify-center ' + (hasData ? 'hover:shadow-md hover:ring-2 hover:ring-green-300 cursor-pointer bg-white' : 'bg-gradient-to-b from-gray-50 to-white')}
                  >
                    <span className={'absolute top-0.5 left-0.5 z-20 text-[13px] sm:text-[15px] font-black ' + (hasData ? 'text-gray-900' : 'text-gray-400')} style={{ textShadow: hasData ? '0 0 6px rgba(255,255,255,0.9)' : 'none' }}>{dateNum}</span>{!hasData && new Date(year, (month || 1) - 1, dateNum) < new Date(new Date().getFullYear(), new Date().getMonth(), new Date().getDate()) && <span className="absolute inset-0 flex items-center justify-center text-xl text-gray-200 pt-4">🌙</span>}
                    {hasData && (
                      <div className="absolute inset-0 overflow-hidden rounded-lg">
                        {allBars.map(({ com, amt, grp }) => {
                          const pct = Math.min((amt / maxAmt) * 100, 100);
                          if (pct <= 0) return null;
                          const top = cumPct;
                          cumPct += pct;
                          return (
                            <div key={grp + '-' + com} className="absolute left-0 right-0 transition-all duration-300" style={{ top: top + '%', height: pct + '%', background: companyGradient(com), minHeight: '4px' }}>
                              <span className="absolute inset-0 flex items-center justify-center text-[11px] sm:text-[12px] font-bold leading-tight" style={{ color: 'white', textShadow: '0 1px 3px rgba(0,0,0,0.7)'}}>{showAmount ? ('+' + amt.toFixed(0)) : com}</span>
                            </div>
                          );
                        })}
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          ))}
          </div>
        </div>
      )}

      {/* Day Detail Popup */}
      {selectedDay && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50" onClick={() => setSelectedDay(null)}>
          <div className="rounded-2xl w-full max-w-sm p-5 max-h-[70vh] overflow-y-auto bg-white shadow-2xl" onClick={e => e.stopPropagation()}>
            <div className="flex items-center justify-between mb-3">
              <div className="flex items-center gap-2">
                <div className="w-8 h-8 bg-gradient-to-br from-green-400 to-emerald-600 rounded-xl flex items-center justify-center shadow-md">
                  <svg className="w-4 h-4 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}>
                    <path strokeLinecap="round" strokeLinejoin="round" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
                  </svg>
                </div>
                <h3 className="text-lg font-bold text-gray-900">{year}年{String(month).padStart(2, '0')}月{String(selectedDay.dateNum).padStart(2, '0')}日</h3>
              </div>
              <button onClick={() => setSelectedDay(null)} className="p-1.5 hover:bg-red-50 rounded-xl transition-colors">
                <svg className="w-5 h-5 text-gray-400" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}><path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" /></svg>
              </button>
            </div>
            <div className="text-right mb-3">
              <span className="text-2xl font-bold text-white">HK$ {selectedDay.total.toFixed(2)}</span>
              <span className="text-sm text-gray-400 ml-2">{selectedDay.records.length} 笔</span>
            </div>
            <div className="space-y-2 divide-y divide-gray-100">
              {selectedDay.records.map((item: any) => (
                <div key={item._id} className="pt-2 first:pt-0">
                  <div className="flex items-center gap-2">
                    <span className="w-3 h-3 rounded-sm flex-shrink-0" style={{ backgroundColor: companyColor(item.company), boxShadow: '0 1px 3px rgba(0,0,0,0.3)' }} />
                    <span className="text-xs px-1.5 py-0.5 rounded bg-green-50 text-green-700 font-medium">{item.industry}</span>
                    {item.shift && <span className="text-xs text-white/40">{item.shift}</span>}
                    {item.company && <span className="text-xs text-gray-400">{item.company}</span>}
                  </div>
                  <div className="flex justify-between items-center mt-1">
                    <div>
                      <span className="font-bold text-gray-800">HK$ {item.amount.toFixed(2)}</span>
                      {item.hours > 0 && <span className="text-xs text-gray-400 ml-2">{item.hours}h</span>}
                    </div>
                    <div className="flex gap-2">
                      <button onClick={(e) => { e.stopPropagation(); openEdit(item); setSelectedDay(null); }} className="text-xs text-blue-400 hover:text-blue-600">编辑</button>
                      <button onClick={(e) => { e.stopPropagation(); deleteIncome(item._id); setSelectedDay(null); }} className="text-xs text-red-400 hover:text-red-600">删除</button>
                    </div>
                  </div>
                  {item.note && <p className="text-xs text-gray-400 mt-0.5">{item.note}</p>}
                </div>
              ))
          }
            </div>
          </div>
        </div>
      )}

      {stats && (showCharts ? (
        <IncomeCharts incomes={incomes} stats={stats} year={year} month={month} industryFilter={industryFilter} />
      ) : (
        <button onClick={() => setShowCharts(true)}
          className='w-full py-3 px-4 rounded-2xl border-2 border-dashed border-gray-200 text-gray-400 hover:text-gray-600 hover:border-gray-300 hover:bg-gray-50/50 transition-all text-sm font-medium flex items-center justify-center gap-2 group'>
          <svg className='w-4 h-4 transition-transform group-hover:scale-110' fill='none' viewBox='0 0 24 24' stroke='currentColor' strokeWidth={2}><path strokeLinecap='round' strokeLinejoin='round' d='M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z' /></svg>
          📊 显示数据分析图表
          <svg className='w-4 h-4 transition-transform group-hover:translate-y-0.5' fill='none' viewBox='0 0 24 24' stroke='currentColor' strokeWidth={2}><path strokeLinecap='round' strokeLinejoin='round' d='M19 9l-7 7-7-7' /></svg>
        </button>
      ))}

        </div>
      </div>
      {/* FAB（弹层打开时隐藏，免得挡住弹层右下角） */}
      {!showModal && (
        <button onClick={openAdd}
          className="fixed bottom-20 md:bottom-6 right-4 z-50 w-12 h-12 text-white rounded-full hover:scale-110 active:scale-95 transition-all duration-300 flex items-center justify-center shadow-lg shadow-emerald-500/40" style={{background: "linear-gradient(135deg, #10B981, #059669)", boxShadow: "0 8px 32px rgba(16,185,129,0.3)"}}
        >
          <svg className="w-7 h-7" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}>
            <path strokeLinecap="round" strokeLinejoin="round" d="M12 4v16m8-8H4" />
          </svg>
        </button>
      )}

      {/* 新增 / 编辑：底部弹层（手机从下方滑出，桌面居中） */}
      {showModal && (
        <div
          className="fixed inset-0 z-[70] flex items-end justify-center bg-black/40 backdrop-blur-sm animate-backdrop-in sm:items-center"
          onClick={closeSheet}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label={editItem ? '编辑收入' : '新增收入'}
            className="flex max-h-[72dvh] w-full flex-col overflow-hidden rounded-t-3xl bg-white shadow-2xl animate-sheet-up sm:max-h-[80vh] sm:max-w-md sm:rounded-3xl"
            onClick={(e) => e.stopPropagation()}
          >
            {/* 顶部：拖动条 + 标题 + 两种模式切换 */}
            <div className="flex-shrink-0 border-b border-gray-100 bg-white/95 px-4 pb-3 pt-2 backdrop-blur">
              <div className="mx-auto mb-2 h-1 w-10 rounded-full bg-gray-200 sm:hidden" />
              <div className="flex items-center justify-between">
                <h2 className="flex items-center gap-1.5 text-base font-bold text-gray-900">
                  <span className="flex h-7 w-7 items-center justify-center rounded-xl shadow-md" style={{ background: 'linear-gradient(135deg, #10B981, #059669)' }}>
                    <svg className="h-3.5 w-3.5 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={3}><path strokeLinecap="round" strokeLinejoin="round" d="M12 6v6m0 0v6m0-6h6m-6 0H6" /></svg>
                  </span>
                  {editItem ? '编辑收入' : '新增收入'}
                </h2>
                <button type="button" onClick={closeSheet} aria-label="关闭"
                  className="rounded-xl p-2 text-gray-400 transition-colors hover:bg-gray-100">
                  <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}><path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" /></svg>
                </button>
              </div>

              {!editItem && (
                <div className="mt-3 grid grid-cols-2 gap-1 rounded-xl bg-gray-100 p-1">
                  <button type="button" onClick={() => setSheetView('template')}
                    className={'rounded-lg py-2 text-sm font-medium transition-all active:scale-[0.98] ' + (sheetView === 'template' ? 'bg-white text-gray-900 shadow-sm' : 'text-gray-500')}>
                    📋 模板补记
                  </button>
                  <button type="button" onClick={switchToForm}
                    className={'rounded-lg py-2 text-sm font-medium transition-all active:scale-[0.98] ' + (sheetView === 'form' ? 'bg-white text-gray-900 shadow-sm' : 'text-gray-500')}>
                    ✏️ 新类型
                  </button>
                </div>
              )}
            </div>

            {/* 内容 */}
            <div className="min-h-0 flex-1 overflow-hidden">
              {!editItem && sheetView === 'template' ? (
                <div className="flex min-h-0 flex-col">
                  <div className="flex-shrink-0 px-4 pt-3">
                    <div className="flex items-center justify-between">
                      <label htmlFor="quick-date" className="text-xs font-semibold text-gray-600">记到哪一天</label>
                      <span className="text-[11px] text-gray-400">
                        {dayRecords.length > 0
                          ? '当天已记 ' + dayRecords.length + ' 笔 · HK$ ' + dayRecords.reduce((sum, i) => sum + i.amount, 0).toFixed(0)
                          : '当天还没记录'}
                      </span>
                    </div>

                    <div className="mt-2 flex items-center gap-2">
                      <input id="quick-date" type="date" value={quickDate} onChange={(e) => setQuickDate(e.target.value)}
                        className="min-w-0 flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:border-green-500 focus:ring-2 focus:ring-green-500" />
                      <span className="whitespace-nowrap rounded-lg bg-gray-50 px-2 py-1.5 text-[11px] font-medium text-gray-500">
                        {dateLabel(quickDate)}
                      </span>
                    </div>

                    <div className="mt-2 grid grid-cols-3 gap-1.5">
                      {[{ n: 0, label: '今天' }, { n: 1, label: '昨天' }, { n: 2, label: '前天' }].map(({ n, label }) => {
                        const d = daysAgoStr(n);
                        const active = quickDate === d;
                        return (
                          <button key={label} type="button" onClick={() => setQuickDate(d)}
                            className={'rounded-lg border py-2 text-xs font-medium transition-colors ' + (active ? 'border-green-500 bg-green-50 text-green-700' : 'border-gray-200 text-gray-600 hover:bg-gray-50')}>
                            {label}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain px-4">
                    <QuickAddCards
                      patterns={patterns}
                      dayRecords={dayRecords}
                      selected={selectedKeys}
                      onToggle={toggleSelect}
                      onAddOne={handleAddOne}
                      busy={quickBusy}
                    />
                  </div>

                  {/* 底部固定操作栏：高度不变，按钮够大 */}
                  <div className="mt-[5px] flex-shrink-0 border-t border-gray-100 bg-white/95 px-4 pb-[max(0.65rem,env(safe-area-inset-bottom))] pt-2.5 backdrop-blur">
                    <div className="flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="truncate text-[11px] text-gray-400">
                          {selectedPatterns.length > 0 ? '已选 ' + selectedPatterns.length + ' 条' : '点卡片直接入账'}
                        </p>
                        <p className="text-base font-bold text-gray-900">
                          {selectedPatterns.length > 0 ? 'HK$ ' + selectedTotal.toFixed(0) : '勾选可批量补记'}
                        </p>
                      </div>
                      <div className="flex flex-shrink-0 items-center gap-1">
                        {selectedPatterns.length > 0 && (
                          <button type="button" onClick={() => setSelectedKeys(new Set())}
                            className="rounded-xl px-3 py-3 text-xs text-gray-400 transition-colors hover:text-gray-600">
                            取消
                          </button>
                        )}
                        <button type="button" disabled={selectedPatterns.length === 0 || quickBusy}
                          onClick={() => void submitSelected()}
                          className="rounded-xl bg-gray-900 px-7 py-3.5 text-sm font-bold text-white transition-colors disabled:bg-gray-100 disabled:text-gray-400">
                          {quickBusy ? '添加中…' : selectedPatterns.length > 0 ? '提交 ' + selectedPatterns.length + ' 条' : '提交'}
                        </button>
                      </div>
                    </div>
                  </div>
                </div>
              ) : (
                <form onSubmit={handleSave} className="h-full space-y-2.5 overflow-y-auto overscroll-contain px-4 pb-5 pt-3">
                  <div className="grid grid-cols-2 gap-2">
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">班次</label>
                      <select value={formShift} onChange={e => setFormShift(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500">
                        <option>早班</option>
                        <option>晚班</option>
                        <option>半工</option>
                        <option>日班</option>
                        <option>补贴</option>
                      </select>
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">日期</label>
                      <input type="date" value={formDate} onChange={e => setFormDate(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:border-green-500 focus:ring-2 focus:ring-green-500" required />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-2">
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">金额 (HK$)</label>
                      <input type="number" step="0.01" inputMode="decimal" value={formAmount} onChange={e => setFormAmount(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500" required />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">工时 (小时)</label>
                      <input type="number" step="0.5" inputMode="decimal" value={formHours} onChange={e => setFormHours(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500" />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-2">
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">行业</label>
                      <select value={formIndustry} onChange={e => setFormIndustry(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500">
                        <option>地盘</option>
                        <option>酒楼</option>
                        <option>补贴</option>
                      </select>
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-gray-600">公司</label>
                      <select value={formCompany} onChange={e => setFormCompany(e.target.value)}
                        className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500">
                        <option>国益</option>
                        <option>煌府</option>
                        <option>益哥</option>
                      </select>
                    </div>
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-gray-600">备注</label>
                    <input type="text" value={formNote} onChange={e => setFormNote(e.target.value)} placeholder="选填"
                      className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-green-500" />
                  </div>
                  <div className="flex gap-2 pt-1">
                    <button type="submit" disabled={saving}
                      className="flex-1 rounded-xl bg-green-600 py-2.5 text-sm font-medium text-white transition-colors hover:bg-green-700 disabled:opacity-50">
                      {saving ? '保存中...' : (editItem ? '保存修改' : '添加记录')}
                    </button>
                    <button type="button" onClick={closeSheet}
                      className="rounded-xl bg-gray-100 px-5 py-2.5 text-sm font-medium text-gray-700 transition-colors hover:bg-gray-200">
                      取消
                    </button>
                  </div>
                </form>
              )}
            </div>
          </div>
        </div>
      )}

      {toast && (
        <div className="fixed left-1/2 -translate-x-1/2 bottom-24 md:bottom-10 z-[60] px-4 py-2 rounded-full bg-gray-900 text-white text-xs shadow-lg">
          ✓ {toast}
        </div>
      )}
    </div>
  );
}



















































