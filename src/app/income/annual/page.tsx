'use client';
import { Suspense } from 'react';

import { useState, useEffect, useCallback } from 'react';
import { useSearchParams, useRouter } from 'next/navigation';
import Link from 'next/link';
import { useAuth } from '@/components/AuthProvider';
import { Chart as ChartJS, CategoryScale, LinearScale, BarElement, Title, Tooltip, Legend, ArcElement, PointElement, LineElement } from 'chart.js';
import { Bar, Doughnut, Line } from 'react-chartjs-2';
ChartJS.register(CategoryScale, LinearScale, BarElement, Title, Tooltip, Legend, ArcElement, PointElement, LineElement);

const chartColors = ['#10B981', '#3B82F6', '#F59E0B', '#EF4444', '#8B5CF6', '#EC4899', '#14B8A6', '#F97316', '#6366F1', '#84CC16'];

interface IncomeItem {
  _id: string; date: string; amount: number; note: string;
  shift: string; hours: number; industry: string; company: string;
}

interface AnnualStats {
  totalIncome: number; totalHours: number; totalRecords: number;
  workDays: number; restDays: number; totalDays: number; workRate: number;
  singleDays: number; doubleDays: number;
  singleIncome: number; doubleIncome: number;
  h1Income: number; h2Income: number; h1Days: number; h2Days: number;
  weekendIncome: number; weekendDays: number; weekdayIncome: number; weekdayDays: number;
  maxWorkStreak: number; maxRestStreak: number; top20Share: number; top20Days: number;
  maxWorkStreakRange: string; maxRestStreakRange: string;
  companyRows: { name: string; income: number; hours: number; days: number; hourly: number; daily: number }[];
  shiftRows: { name: string; income: number; count: number; hours: number }[];
  monthlyIncome: Record<string, number>;
  monthlyWorkDays: Record<string, number>;
  monthlyRestDays: Record<string, number>;
  monthlySingleDays: Record<string, number>;
  monthlyDoubleDays: Record<string, number>;
  companyTotals: Record<string, number>;
  industryTotals: Record<string, number>;
  weekdayTotals: number[];
  weekdayCounts: number[];
  quarterlyIncome: [number, number, number, number];
  quarterlyWorkDays: [number, number, number, number];
  bestMonth: string; bestMonthIncome: number;
  avgMonthlyIncome: number;
  avgIncomePerWorkDay: number;
  avgHoursPerWorkDay: number;
}

function AnnualReportContent() {
  const { user, loading: authLoading } = useAuth();
  const searchParams = useSearchParams();
  const router = useRouter();
  const now = new Date();
  const [year, setYear] = useState(parseInt(searchParams.get('year') || String(now.getFullYear())));
  const [incomes, setIncomes] = useState<IncomeItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [showChart, setShowChart] = useState<'monthly' | 'weekday' | 'quarterly'>('monthly');

  useEffect(() => {
    const y = parseInt(searchParams.get('year') || String(now.getFullYear()));
    setYear(y);
  }, [searchParams]);

  const fetchData = useCallback(async (yr: number) => {
    setLoading(true);
    try {
      const res = await fetch('/api/income?year=' + yr + '&limit=2000');
      const json = await res.json();
      if (json.success) {
        setIncomes(json.data.items);
      }
    } catch (e) { console.error(e); }
    setLoading(false);
  }, []);

  useEffect(() => { if (user) fetchData(year); }, [year, user]);

  const goYear = (delta: number) => {
    const ny = year + delta;
    router.push('/income/annual?year=' + ny);
  };

  const stats = (() => {
    if (incomes.length === 0) return null as AnnualStats | null;
    const totalIncome = incomes.reduce((s, i) => s + i.amount, 0);
    const totalHours = incomes.reduce((s, i) => s + (i.hours || 0), 0);
    const totalRecords = incomes.length;
    const isLeap = year % 400 === 0 || (year % 4 === 0 && year % 100 !== 0);
    const today = new Date();
    const isCurrentYear = year === today.getFullYear();
    const fullYearDays = isLeap ? 366 : 365;
    const totalDays = isCurrentYear ? Math.floor((today.getTime() - new Date(year, 0, 0).getTime()) / 86400000) : fullYearDays;

    const dateSet = new Set<string>();
    incomes.forEach(i => { if (i.date) dateSet.add(i.date.substring(0, 10)); });
    const workDays = dateSet.size;
    const restDays = Math.max(0, totalDays - workDays);
    const workRate = totalDays > 0 ? workDays / totalDays * 100 : 0;

    // Monthly breakdown
    const monthlyIncome: Record<string, number> = {};
    const monthlyWorkDays: Record<string, number> = {};
    const monthlyRestDays: Record<string, number> = {};
    const monthDateSets: Record<string, Set<string>> = {};

    for (let m = 1; m <= 12; m++) {
      const mk = year + '-' + String(m).padStart(2, '0');
      monthlyIncome[mk] = 0;
      monthlyWorkDays[mk] = 0;
      monthDateSets[mk] = new Set();
    }

    incomes.forEach(i => {
      if (!i.date) return;
      const mk = i.date.substring(0, 7);
      if (monthlyIncome[mk] !== undefined) {
        monthlyIncome[mk] += i.amount;
        monthDateSets[mk].add(i.date.substring(0, 10));
      }
    });

    for (let m = 1; m <= 12; m++) {
      const mk = year + '-' + String(m).padStart(2, '0');
      monthlyWorkDays[mk] = monthDateSets[mk].size;
      const daysInMonth = new Date(year, m, 0).getDate();
      const actualDaysInMonth = isCurrentYear && m === today.getMonth() + 1 ? today.getDate() : daysInMonth;
      monthlyRestDays[mk] = Math.max(0, actualDaysInMonth - monthDateSets[mk].size);
    }

    // 单工 / 双工：当天只有 1 笔收入记录算单工，2 笔及以上算双工
    const monthlySingleDays: Record<string, number> = {};
    const monthlyDoubleDays: Record<string, number> = {};
    for (let m = 1; m <= 12; m++) {
      const mk = year + '-' + String(m).padStart(2, '0');
      monthlySingleDays[mk] = 0;
      monthlyDoubleDays[mk] = 0;
    }

    const dayRecordCounts: Record<string, number> = {};
    incomes.forEach(i => {
      if (!i.date) return;
      const dk = i.date.substring(0, 10);
      dayRecordCounts[dk] = (dayRecordCounts[dk] || 0) + 1;
    });

    let singleDays = 0;
    let doubleDays = 0;
    Object.entries(dayRecordCounts).forEach(([dk, cnt]) => {
      const mk = dk.substring(0, 7);
      if (monthlySingleDays[mk] === undefined) return;
      if (cnt === 1) {
        monthlySingleDays[mk] += 1;
        singleDays += 1;
      } else {
        monthlyDoubleDays[mk] += 1;
        doubleDays += 1;
      }
    });

    // Company totals
    const companyTotals: Record<string, number> = {};
    incomes.forEach(i => {
      const c = i.company || '其他';
      companyTotals[c] = (companyTotals[c] || 0) + i.amount;
    });

    // Industry totals
    const industryTotals: Record<string, number> = {};
    incomes.forEach(i => {
      const ind = i.industry || '其他';
      industryTotals[ind] = (industryTotals[ind] || 0) + i.amount;
    });

    // Weekday analysis
    const weekdayNames = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
    const weekdayTotals = [0, 0, 0, 0, 0, 0, 0];
    const weekdayCounts = [0, 0, 0, 0, 0, 0, 0];
    incomes.forEach(i => {
      if (!i.date) return;
      const d = new Date(i.date);
      const wd = d.getDay();
      weekdayTotals[wd] += i.amount;
      weekdayCounts[wd]++;
    });

    // Quarterly
    const quarterlyIncome: [number, number, number, number] = [0, 0, 0, 0];
    const quarterlyWorkDays: [number, number, number, number] = [0, 0, 0, 0];
    for (let m = 1; m <= 12; m++) {
      const q = Math.floor((m - 1) / 3);
      const mk = year + '-' + String(m).padStart(2, '0');
      quarterlyIncome[q] += monthlyIncome[mk] || 0;
      quarterlyWorkDays[q] += monthlyWorkDays[mk] || 0;
    }

    // Best month
    let bestMonth = ''; let bestMonthIncome = 0;
    for (let m = 1; m <= 12; m++) {
      const mk = year + '-' + String(m).padStart(2, '0');
      if ((monthlyIncome[mk] || 0) > bestMonthIncome) {
        bestMonthIncome = monthlyIncome[mk] || 0;
        bestMonth = String(m) + '月';
      }
    }

    // 公司维度对比（时薪 / 日均）
    const companyAgg: Record<string, { income: number; hours: number; days: Set<string> }> = {};
    incomes.forEach(i => {
      const c = i.company || '其他';
      if (!companyAgg[c]) companyAgg[c] = { income: 0, hours: 0, days: new Set() };
      companyAgg[c].income += i.amount;
      companyAgg[c].hours += i.hours || 0;
      if (i.date) companyAgg[c].days.add(i.date.substring(0, 10));
    });
    const companyRows = Object.entries(companyAgg)
      .map(([name, v]) => ({
        name,
        income: v.income,
        hours: v.hours,
        days: v.days.size,
        hourly: v.hours > 0 ? v.income / v.hours : 0,
        daily: v.days.size > 0 ? v.income / v.days.size : 0,
      }))
      .sort((a, b) => b.income - a.income);

    // 班次分布
    const shiftAgg: Record<string, { income: number; count: number; hours: number }> = {};
    incomes.forEach(i => {
      const s = i.shift || '未填';
      if (!shiftAgg[s]) shiftAgg[s] = { income: 0, count: 0, hours: 0 };
      shiftAgg[s].income += i.amount;
      shiftAgg[s].count += 1;
      shiftAgg[s].hours += i.hours || 0;
    });
    const shiftRows = Object.entries(shiftAgg)
      .map(([name, v]) => ({ name, income: v.income, count: v.count, hours: v.hours }))
      .sort((a, b) => b.income - a.income);

    // 单工 / 双工 各自的收入
    const dayIncomeMap: Record<string, number> = {};
    incomes.forEach(i => {
      if (!i.date) return;
      const dk = i.date.substring(0, 10);
      dayIncomeMap[dk] = (dayIncomeMap[dk] || 0) + i.amount;
    });
    let singleIncome = 0;
    let doubleIncome = 0;
    Object.entries(dayRecordCounts).forEach(([dk, cnt]) => {
      const inc = dayIncomeMap[dk] || 0;
      if (cnt === 1) singleIncome += inc;
      else doubleIncome += inc;
    });

    // 上下半年
    let h1Income = 0, h2Income = 0, h1Days = 0, h2Days = 0;
    for (let m = 1; m <= 12; m++) {
      const mk = year + '-' + String(m).padStart(2, '0');
      if (m <= 6) {
        h1Income += monthlyIncome[mk] || 0;
        h1Days += monthlyWorkDays[mk] || 0;
      } else {
        h2Income += monthlyIncome[mk] || 0;
        h2Days += monthlyWorkDays[mk] || 0;
      }
    }

    // 工作日 vs 周末
    let weekendIncome = 0, weekdayIncome = 0;
    const weekendDateSet = new Set<string>();
    const weekdayDateSet = new Set<string>();
    incomes.forEach(i => {
      if (!i.date) return;
      const wd = new Date(i.date).getDay();
      const dk = i.date.substring(0, 10);
      if (wd === 0 || wd === 6) {
        weekendIncome += i.amount;
        weekendDateSet.add(dk);
      } else {
        weekdayIncome += i.amount;
        weekdayDateSet.add(dk);
      }
    });

    // 最长连续开工（同时记录起止日期，方便核对是哪一段）
    const sortedDates = [...dateSet].sort();
    let maxWorkStreak = 0;
    let curWork = 0;
    let prevTime = 0;
    let runStart = '';
    let maxWorkStart = '';
    let maxWorkEnd = '';
    for (const ds of sortedDates) {
      const t = new Date(ds + 'T00:00:00').getTime();
      if (prevTime && Math.round((t - prevTime) / 86400000) === 1) {
        curWork += 1;
      } else {
        curWork = 1;
        runStart = ds;
      }
      if (curWork > maxWorkStreak) {
        maxWorkStreak = curWork;
        maxWorkStart = runStart;
        maxWorkEnd = ds;
      }
      prevTime = t;
    }

    // 最长连续休息（按自然日逐日扫描，到当年今天或年末为止）
    const lastDay = isCurrentYear
      ? new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime()
      : new Date(year, 11, 31).getTime();
    let maxRestStreak = 0;
    let runRest = 0;
    let restRunStart = '';
    let maxRestStart = '';
    let maxRestEnd = '';
    for (let d = new Date(year, 0, 1); d.getTime() <= lastDay; d = new Date(d.getFullYear(), d.getMonth(), d.getDate() + 1)) {
      const key = d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
      if (dateSet.has(key)) {
        runRest = 0;
      } else {
        if (runRest === 0) restRunStart = key;
        runRest += 1;
        if (runRest > maxRestStreak) {
          maxRestStreak = runRest;
          maxRestStart = restRunStart;
          maxRestEnd = key;
        }
      }
    }

    const md = (s: string) => (s ? parseInt(s.substring(5, 7), 10) + '/' + parseInt(s.substring(8, 10), 10) : '');
    const maxWorkStreakRange = maxWorkStreak > 0 ? md(maxWorkStart) + '–' + md(maxWorkEnd) : '';
    const maxRestStreakRange = maxRestStreak > 0 ? md(maxRestStart) + '–' + md(maxRestEnd) : '';

    // 收入集中度：收入最高的前 20% 工作日贡献了多少
    const dayIncomesSorted = Object.values(dayIncomeMap).sort((a, b) => b - a);
    const top20Days = Math.max(1, Math.ceil(dayIncomesSorted.length * 0.2));
    const top20Sum = dayIncomesSorted.slice(0, top20Days).reduce((a, b) => a + b, 0);
    const top20Share = totalIncome > 0 ? (top20Sum / totalIncome) * 100 : 0;

    return {
      totalIncome, totalHours, totalRecords,
      workDays, restDays, totalDays, workRate,
      singleDays, doubleDays,
      singleIncome, doubleIncome,
      h1Income, h2Income, h1Days, h2Days,
      weekendIncome, weekendDays: weekendDateSet.size,
      weekdayIncome, weekdayDays: weekdayDateSet.size,
      maxWorkStreak, maxRestStreak, top20Share, top20Days,
      maxWorkStreakRange, maxRestStreakRange,
      companyRows, shiftRows,
      monthlyIncome, monthlyWorkDays, monthlyRestDays,
      monthlySingleDays, monthlyDoubleDays,
      companyTotals, industryTotals,
      weekdayTotals, weekdayCounts,
      quarterlyIncome, quarterlyWorkDays,
      bestMonth, bestMonthIncome,
      avgMonthlyIncome: totalIncome / 12,
      avgIncomePerWorkDay: workDays > 0 ? totalIncome / workDays : 0,
      avgHoursPerWorkDay: workDays > 0 ? totalHours / workDays : 0,
    } as AnnualStats;
  })();

  if (authLoading) return <div className="flex items-center justify-center min-h-screen"><div className="w-10 h-10 border-4 border-blue-200 border-t-blue-600 rounded-full animate-spin" /></div>;
  if (!user) return <div className="text-center py-20 text-gray-500">请先登录</div>;

  const renderReport = () => {
    if (!stats) return (
      <div className="text-center py-20">
        <div className="text-6xl mb-4">📭</div>
        <p className="text-gray-500 text-lg">{year}年暂无收入数据</p>
        <Link href="/income" className="mt-4 inline-block px-5 py-2.5 bg-green-600 text-white rounded-xl text-sm font-bold hover:bg-green-700 transition-colors">返回收入页面</Link>
      </div>
    );

    const sortedMonths = Object.keys(stats.monthlyIncome).sort();
    const labels = sortedMonths.map(m => parseInt(m.substring(5)) + '月');
    const isCurrentYear = year === new Date().getFullYear();

    return (
      <div className="space-y-4 sm:space-y-6">
        {/* Hero Section */}
        <div className="bg-gradient-to-br from-green-600 via-emerald-600 to-teal-600 rounded-3xl p-5 sm:p-8 text-white shadow-xl relative overflow-hidden">
          <div className="absolute top-0 right-0 w-40 h-40 bg-white/5 rounded-full -translate-y-1/2 translate-x-1/2" />
          <div className="absolute bottom-0 left-0 w-32 h-32 bg-white/5 rounded-full translate-y-1/2 -translate-x-1/2" />
          <div className="relative z-10">
            <p className="text-sm sm:text-base text-green-100/80 font-medium">{year} 年度报告</p>
            <p className="text-3xl sm:text-5xl font-black mt-1">HK$ {stats.totalIncome.toLocaleString('en', { minimumFractionDigits: 2 })}</p>
            <p className="text-green-100/70 text-sm mt-1">本年总收入</p>
            <div className="grid grid-cols-3 gap-3 mt-5">
              <div className="bg-white/10 rounded-xl p-3 text-center backdrop-blur-sm">
                <p className="text-xl sm:text-2xl font-bold">{stats.workDays}</p>
                <p className="text-[10px] sm:text-xs text-green-100/70">工作天数</p>
              </div>
              <div className="bg-white/10 rounded-xl p-3 text-center backdrop-blur-sm">
                <p className="text-xl sm:text-2xl font-bold">{stats.restDays}</p>
                <p className="text-[10px] sm:text-xs text-green-100/70">休息天数</p>
              </div>
              <div className="bg-white/10 rounded-xl p-3 text-center backdrop-blur-sm">
                <p className="text-xl sm:text-2xl font-bold">{stats.workRate.toFixed(0)}%</p>
                <p className="text-[10px] sm:text-xs text-green-100/70">出勤率</p>
              </div>
            </div>
          </div>
        </div>

        {/* Key Metrics Grid */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 sm:gap-3">
          {[
            { label: '总工时', value: stats.totalHours.toFixed(1) + ' h', icon: '⏱️', color: 'from-blue-50 to-cyan-50 border-blue-100', textColor: 'text-blue-700' },
            { label: '月均收入', value: 'HK$ ' + stats.avgMonthlyIncome.toFixed(2), icon: '📊', color: 'from-purple-50 to-pink-50 border-purple-100', textColor: 'text-purple-700' },
            { label: '日均收入', value: 'HK$ ' + stats.avgIncomePerWorkDay.toFixed(2), icon: '💰', color: 'from-amber-50 to-orange-50 border-amber-100', textColor: 'text-amber-700' },
            { label: '最佳月', value: stats.bestMonth, sub: 'HK$ ' + stats.bestMonthIncome.toFixed(2), icon: '🏆', color: 'from-rose-50 to-red-50 border-rose-100', textColor: 'text-rose-700' },
          ].map((card, i) => (
            <div key={i} className={'rounded-xl p-3 sm:p-4 border shadow-sm bg-gradient-to-br ' + card.color}>
              <p className="text-[10px] sm:text-xs text-gray-500 font-medium">{card.icon} {card.label}</p>
              <p className={'text-base sm:text-xl font-extrabold mt-1 ' + card.textColor}>{card.value}</p>
              {card.sub && <p className="text-xs text-gray-400 mt-0.5">{card.sub}</p>}
            </div>
          ))}
        </div>

        {/* Monthly Income Chart */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <div className="flex items-center justify-between mb-3">
            <h3 className="text-sm font-bold text-gray-700">📈 月度收入走势</h3>
            <div className="flex gap-1">
              {(['monthly', 'weekday', 'quarterly'] as const).map(t => (
                <button key={t} onClick={() => setShowChart(t)}
                  className={'text-xs px-2.5 py-1 rounded-full font-medium transition-all ' + (showChart === t ? 'bg-green-600 text-white shadow-sm' : 'bg-gray-100 text-gray-500 hover:bg-gray-200')}>
                  {t === 'monthly' ? '月度' : t === 'weekday' ? '星期' : '季度'}
                </button>
              ))}
            </div>
          </div>
          {showChart === 'monthly' && (
            <Bar data={{
              labels,
              datasets: [{
                label: '收入 (HK$)',
                data: sortedMonths.map(m => stats.monthlyIncome[m]),
                backgroundColor: sortedMonths.map((_, i) => chartColors[i % chartColors.length] + '33'),
                borderColor: sortedMonths.map((_, i) => chartColors[i % chartColors.length]),
                borderWidth: 2, borderRadius: 6,
              }]
            }} options={{
              responsive: true,
              plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => 'HK$ ' + Number(ctx.raw).toLocaleString() } } },
              scales: { y: { beginAtZero: true, ticks: { callback: (v: any) => 'HK$' + v.toLocaleString() } } }
            }} />
          )}
          {showChart === 'weekday' && (
            <Bar data={{
              labels: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'],
              datasets: [{
                label: '收入 (HK$)',
                data: stats.weekdayTotals,
                backgroundColor: ['#EF444433','#F59E0B33','#10B98133','#3B82F633','#8B5CF633','#EC489933','#EF444433'],
                borderColor: ['#EF4444','#F59E0B','#10B981','#3B82F6','#8B5CF6','#EC4899','#EF4444'],
                borderWidth: 2, borderRadius: 6,
              }]
            }} options={{
              responsive: true,
              plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => 'HK$ ' + Number(ctx.raw).toLocaleString() + ' (' + stats.weekdayCounts[ctx.dataIndex] + '次)' } } },
              scales: { y: { beginAtZero: true, ticks: { callback: (v: any) => 'HK$' + v.toLocaleString() } } }
            }} />
          )}
          {showChart === 'quarterly' && (
            <Bar data={{
              labels: ['Q1 (1-3月)', 'Q2 (4-6月)', 'Q3 (7-9月)', 'Q4 (10-12月)'],
              datasets: [{
                label: '收入 (HK$)',
                data: stats.quarterlyIncome,
                backgroundColor: ['#10B98133','#3B82F633','#F59E0B33','#EF444433'],
                borderColor: ['#10B981','#3B82F6','#F59E0B','#EF4444'],
                borderWidth: 2, borderRadius: 6,
              }]
            }} options={{
              responsive: true,
              plugins: { legend: { display: false } },
              scales: { y: { beginAtZero: true, ticks: { callback: (v: any) => 'HK$' + v.toLocaleString() } } }
            }} />
          )}
        </div>

        {/* Work / Rest Monthly Comparison */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-3 sm:gap-4">
          <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
            <h3 className="text-sm font-bold text-gray-700 mb-3">📅 每月工作 vs 休息</h3>
            <Bar data={{
              labels,
              datasets: [
                { label: '工作天数', data: sortedMonths.map(m => stats.monthlyWorkDays[m] || 0), backgroundColor: '#3B82F633', borderColor: '#3B82F6', borderWidth: 2, borderRadius: 4 },
                { label: '休息天数', data: sortedMonths.map(m => stats.monthlyRestDays[m] || 0), backgroundColor: '#F59E0B33', borderColor: '#F59E0B', borderWidth: 2, borderRadius: 4 },
              ],
            }} options={{
              responsive: true,
              plugins: { legend: { position: 'top', labels: { boxWidth: 12, padding: 12, font: { size: 11 } } } },
              scales: { y: { beginAtZero: true, ticks: { stepSize: 5 } } }
            }} />
          </div>

          {/* Company Distribution */}
          <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
            <h3 className="text-sm font-bold text-gray-700 mb-3">🏢 公司收入分布</h3>
            {Object.keys(stats.companyTotals).length > 0 && (
              <div className="flex items-center gap-3 sm:gap-4">
                <div className="w-28 h-28 sm:w-32 sm:h-32 flex-shrink-0">
                  <Doughnut data={{
                    labels: Object.keys(stats.companyTotals),
                    datasets: [{ data: Object.values(stats.companyTotals), backgroundColor: chartColors.slice(0, Object.keys(stats.companyTotals).length), borderWidth: 0 }]
                  }} options={{ responsive: true, plugins: { legend: { display: false } } }} />
                </div>
                <div className="flex-1 space-y-1.5">
                  {Object.entries(stats.companyTotals).sort((a: any, b: any) => b[1] - a[1]).map(([com, amt], i) => {
                    const pct = stats.totalIncome > 0 ? (Number(amt) / stats.totalIncome * 100) : 0;
                    return (
                      <div key={com} className="flex items-center justify-between text-xs sm:text-sm">
                        <div className="flex items-center gap-1.5">
                          <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: chartColors[i % chartColors.length] }} />
                          <span className="text-gray-600 truncate max-w-[60px] sm:max-w-[100px]">{com}</span>
                        </div>
                        <span className="font-medium text-gray-800 text-[10px] sm:text-xs">{pct.toFixed(0)}%</span>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Additional Analysis Cards */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 sm:gap-3">
          {/* Most Worked Weekday */}
          <div className="rounded-xl p-3 sm:p-4 shadow-lg bg-gradient-to-br from-indigo-600 to-blue-700 text-white">
            <p className="text-[11px] font-bold text-white">📅 最常工作日</p>
            {(function() {
              const maxCount = Math.max(...stats.weekdayCounts);
              const idx = stats.weekdayCounts.indexOf(maxCount);
              const names = ['周日','周一','周二','周三','周四','周五','周六'];
              const totalWork = stats.weekdayCounts.reduce((a,b) => a+b, 0);
              return <>
                <p className="text-lg font-extrabold text-white mt-0.5">{names[idx]}</p>
                <p className="text-[10px] text-white/70 mt-0.5">{maxCount}次 ({totalWork > 0 ? (maxCount/totalWork*100).toFixed(0) : 0}%)</p>
              </>;
            })()}
          </div>

          {/* Best Month */}
          <div className="rounded-xl p-3 sm:p-4 shadow-lg bg-gradient-to-br from-amber-600 to-orange-700 text-white">
            <p className="text-[11px] font-bold text-white">🏆 最高收入月</p>
            <p className="text-lg font-extrabold text-white mt-0.5">{stats.bestMonth}</p>
            <p className="text-[10px] text-white/70 mt-0.5">HK$ {stats.bestMonthIncome.toLocaleString()}</p>
          </div>

          {/* Total Records */}
          <div className="rounded-xl p-3 sm:p-4 shadow-lg bg-gradient-to-br from-green-600 to-emerald-700 text-white">
            <p className="text-[11px] font-bold text-white">📋 总记录数</p>
            <p className="text-lg font-extrabold text-white mt-0.5">{stats.totalRecords}</p>
            <p className="text-[10px] text-white/70 mt-0.5">笔收入记录</p>
          </div>

          {/* Rest rate trend */}
          <div className="rounded-xl p-3 sm:p-4 shadow-lg bg-gradient-to-br from-rose-500 to-pink-600 text-white">
            <p className="text-[11px] font-bold text-white">🌙 年休息率</p>
            <p className="text-lg font-extrabold text-white mt-0.5">{stats.restDays}天</p>
            <p className="text-[10px] text-white/70 mt-0.5">休息率 {((1 - stats.workRate/100)*100).toFixed(0)}%</p>
          </div>
        </div>

        {/* Monthly Rest Days Detail */}
        <MonthlyRestCard year={year} stats={stats} months={sortedMonths} />

        {/* Work Rhythm */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <h3 className="text-sm font-bold text-gray-700 mb-3">🔥 工作节奏</h3>
          <div className="grid grid-cols-3 gap-2 sm:gap-3">
            {[
              { label: '最长连续开工', value: stats.maxWorkStreak, unit: '天', icon: '💪', tone: '#10B981', sub: stats.maxWorkStreakRange },
              { label: '最长连续休息', value: stats.maxRestStreak, unit: '天', icon: '🌴', tone: '#0EA5E9', sub: stats.maxRestStreakRange },
              { label: `前 ${stats.top20Days} 个高收入日`, value: stats.top20Share.toFixed(0), unit: '% 收入', icon: '🎯', tone: '#8B5CF6', sub: '' },
            ].map((o) => (
              <div key={o.label} className="rounded-xl p-2.5 sm:p-3 text-center border" style={{ borderColor: o.tone + '33', backgroundColor: o.tone + '0D' }}>
                <p className="text-base">{o.icon}</p>
                <p className="text-lg font-extrabold" style={{ color: o.tone }}>
                  {o.value}
                  <span className="text-[10px] font-medium text-gray-400 ml-0.5">{o.unit}</span>
                </p>
                <p className="text-[10px] text-gray-500 leading-tight mt-0.5">{o.label}</p>
                {o.sub && <p className="text-[9px] text-gray-400 leading-tight mt-0.5">{o.sub}</p>}
              </div>
            ))}
          </div>
          <p className="text-[10px] text-gray-400 mt-2">「连续」按自然日计算，当天有任意收入记录即算开工；高收入日 = 日收入最高的前 20% 出勤日，其占比越接近 20% 说明收入越平均</p>
        </div>

        {/* Weekday Analysis */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <h3 className="text-sm font-bold text-gray-700 mb-3">📅 星期工作分析</h3>
          <div className="grid grid-cols-7 gap-2">
            {['日','一','二','三','四','五','六'].map((d, i) => {
              const maxCnt = Math.max(...stats.weekdayCounts);
              const cnt = stats.weekdayCounts[i];
              const pct = maxCnt > 0 ? (cnt / maxCnt * 100) : 0;
              const inc = stats.weekdayTotals[i];
              const total = stats.weekdayTotals.reduce((a, b) => a + b, 0);
              const incPct = total > 0 ? (inc / total * 100) : 0;
              return (
                <div key={d} className="text-center p-2 sm:p-3 rounded-xl border" style={{ borderColor: cnt === maxCnt ? '#10B981' : '#f0f0f0', backgroundColor: cnt === maxCnt ? '#F0FDF4' : 'white' }}>
                  <p className="text-xs font-bold text-gray-600">周{d}</p>
                  <p className="text-lg sm:text-xl font-extrabold text-gray-800 mt-0.5">{cnt}</p>
                  <p className="text-[9px] text-gray-400">次工作</p>
                  <div className="w-full h-1.5 bg-gray-100 rounded-full mt-1 overflow-hidden">
                    <div className="h-full rounded-full" style={{ width: pct + '%', backgroundColor: chartColors[i % chartColors.length] }} />
                  </div>
                  <p className="text-[9px] mt-0.5 font-medium" style={{ color: chartColors[i % chartColors.length] }}>{incPct.toFixed(0)}%收入</p>
                </div>
              );
            })}
          </div>
        </div>

        {/* Quarterly Summary */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <h3 className="text-sm font-bold text-gray-700 mb-3">📊 季度总结</h3>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 sm:gap-3">
            {[['Q1','1-3月'],['Q2','4-6月'],['Q3','7-9月'],['Q4','10-12月']].map(([q, months], i) => {
              const qIncome = stats.quarterlyIncome[i];
              const qWork = stats.quarterlyWorkDays[i];
              const pct = stats.totalIncome > 0 ? (qIncome / stats.totalIncome * 100) : 0;
              return (
                <div key={q} className="rounded-xl p-3 border shadow-sm text-center" style={{ borderColor: chartColors[i] + '44', backgroundColor: chartColors[i] + '11' }}>
                  <p className="text-xs font-bold text-gray-600">{q}</p>
                  <p className="text-[10px] text-gray-400">{months}</p>
                  <p className="text-base sm:text-lg font-extrabold mt-1" style={{ color: chartColors[i] }}>HK$ {qIncome.toLocaleString()}</p>
                  <div className="w-full h-2 bg-gray-100 rounded-full mt-2 overflow-hidden">
                    <div className="h-full rounded-full" style={{ width: pct.toFixed(0) + '%', backgroundColor: chartColors[i] }} />
                  </div>
                  <p className="text-[9px] text-gray-400 mt-0.5">{pct.toFixed(0)}% · {qWork}工作日</p>
                </div>
              );
            })}
          </div>
        </div>

        {/* Company Comparison */}
        {stats.companyRows.length > 0 && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
            <h3 className="text-sm font-bold text-gray-700 mb-3">💼 公司对比（时薪 / 日均）</h3>
            <table className="w-full">
              <thead>
                <tr className="text-[10px] text-gray-400 tracking-wider">
                  <th className="text-left font-medium py-1.5">公司</th>
                  <th className="text-right font-medium py-1.5">工作日</th>
                  <th className="text-right font-medium py-1.5">工时</th>
                  <th className="text-right font-medium py-1.5">收入</th>
                  <th className="text-right font-medium py-1.5">时薪</th>
                  <th className="text-right font-medium py-1.5">日均</th>
                </tr>
              </thead>
              <tbody>
                {stats.companyRows.map((c, i) => (
                  <tr key={c.name} className="border-t border-gray-50">
                    <td className="py-2 pr-1">
                      <span className="flex items-center gap-1.5">
                        <span className="w-2 h-2 rounded-full flex-shrink-0" style={{ backgroundColor: chartColors[i % chartColors.length] }} />
                        <span className="text-xs text-gray-700">{c.name}</span>
                      </span>
                    </td>
                    <td className="py-2 text-right text-xs text-gray-500">{c.days} 天</td>
                    <td className="py-2 text-right text-xs text-gray-500">{c.hours.toFixed(0)}h</td>
                    <td className="py-2 text-right text-xs font-medium text-gray-700">{c.income.toFixed(0)}</td>
                    <td className="py-2 text-right text-xs font-bold text-emerald-600">{c.hourly > 0 ? 'HK$' + c.hourly.toFixed(0) : '—'}</td>
                    <td className="py-2 text-right text-xs text-gray-600">{c.daily > 0 ? 'HK$' + c.daily.toFixed(0) : '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="text-[10px] text-gray-400 mt-2">时薪 = 收入 ÷ 工时；日均 = 收入 ÷ 出勤天数</p>
          </div>
        )}

        {/* Shift Breakdown */}
        {stats.shiftRows.length > 0 && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
            <h3 className="text-sm font-bold text-gray-700 mb-3">🕐 班次分布</h3>
            <div className="space-y-2.5">
              {stats.shiftRows.map((s, i) => {
                const pct = stats.totalIncome > 0 ? (s.income / stats.totalIncome) * 100 : 0;
                return (
                  <div key={s.name}>
                    <div className="flex justify-between items-baseline text-sm mb-1">
                      <span className="text-gray-600 flex items-center gap-1.5">
                        <span className="w-2 h-2 rounded-full" style={{ backgroundColor: chartColors[i % chartColors.length] }} />
                        {s.name}
                        <span className="text-[10px] text-gray-400">{s.count} 次 · {s.hours.toFixed(0)}h</span>
                      </span>
                      <span className="font-medium text-gray-800 text-xs">
                        HK$ {s.income.toFixed(0)}
                        <span className="text-[10px] text-gray-400 ml-1">({pct.toFixed(1)}%)</span>
                      </span>
                    </div>
                    <div className="w-full h-2 bg-gray-100 rounded-full overflow-hidden">
                      <div className="h-full rounded-full" style={{ width: pct.toFixed(1) + '%', backgroundColor: chartColors[i % chartColors.length] }} />
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* Single vs Double Shift */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <h3 className="text-sm font-bold text-gray-700 mb-3">⚖️ 单工 vs 双工</h3>
          <div className="grid grid-cols-2 gap-2 sm:gap-3">
            {[
              { label: '单工', tone: '#10B981', days: stats.singleDays, income: stats.singleIncome },
              { label: '双工', tone: '#8B5CF6', days: stats.doubleDays, income: stats.doubleIncome },
            ].map((o) => {
              const avg = o.days > 0 ? o.income / o.days : 0;
              const pct = stats.totalIncome > 0 ? (o.income / stats.totalIncome) * 100 : 0;
              return (
                <div key={o.label} className="rounded-xl p-3 border text-center" style={{ borderColor: o.tone + '44', backgroundColor: o.tone + '0F' }}>
                  <p className="text-xs font-bold" style={{ color: o.tone }}>{o.label}</p>
                  <p className="text-lg font-extrabold text-gray-800 mt-0.5">
                    {o.days} <span className="text-xs font-medium text-gray-400">天</span>
                  </p>
                  <p className="text-xs text-gray-500 mt-0.5">HK$ {o.income.toFixed(0)}</p>
                  <p className="text-[10px] text-gray-400 mt-0.5">日均 HK$ {avg.toFixed(0)} · 占 {pct.toFixed(1)}%</p>
                </div>
              );
            })}
          </div>
          <p className="text-[10px] text-gray-400 mt-2">
            {stats.doubleDays > 0 && stats.singleDays > 0
              ? `双工日日均比单工高 HK$ ${((stats.doubleIncome / stats.doubleDays) - (stats.singleIncome / stats.singleDays)).toFixed(0)}`
              : '暂无对比数据'}
          </p>
        </div>

        {/* Period Comparison */}
        <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
          <h3 className="text-sm font-bold text-gray-700 mb-3">🗓️ 时段对比</h3>
          <div className="grid grid-cols-2 gap-3 sm:gap-5">
            <div>
              <p className="text-[10px] text-gray-400 font-medium mb-1.5">上下半年</p>
              <div className="space-y-1.5">
                {[
                  { label: '上半年', income: stats.h1Income, days: stats.h1Days, tone: '#3B82F6' },
                  { label: isCurrentYear ? '下半年（至今）' : '下半年', income: stats.h2Income, days: stats.h2Days, tone: '#F59E0B' },
                ].map((o) => {
                  const pct = stats.totalIncome > 0 ? (o.income / stats.totalIncome) * 100 : 0;
                  return (
                    <div key={o.label}>
                      <div className="flex justify-between text-[11px] text-gray-600">
                        <span>{o.label} · {o.days}天</span>
                        <span className="font-medium">{o.income.toFixed(0)}</span>
                      </div>
                      <div className="w-full h-1.5 bg-gray-100 rounded-full overflow-hidden mt-0.5">
                        <div className="h-full rounded-full" style={{ width: pct.toFixed(1) + '%', backgroundColor: o.tone }} />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
            <div>
              <p className="text-[10px] text-gray-400 font-medium mb-1.5">工作日 vs 周末</p>
              <div className="space-y-1.5">
                {[
                  { label: '平日', income: stats.weekdayIncome, days: stats.weekdayDays, tone: '#10B981' },
                  { label: '周末', income: stats.weekendIncome, days: stats.weekendDays, tone: '#EC4899' },
                ].map((o) => {
                  const pct = stats.totalIncome > 0 ? (o.income / stats.totalIncome) * 100 : 0;
                  return (
                    <div key={o.label}>
                      <div className="flex justify-between text-[11px] text-gray-600">
                        <span>{o.label} · {o.days}天</span>
                        <span className="font-medium">{o.income.toFixed(0)}</span>
                      </div>
                      <div className="w-full h-1.5 bg-gray-100 rounded-full overflow-hidden mt-0.5">
                        <div className="h-full rounded-full" style={{ width: pct.toFixed(1) + '%', backgroundColor: o.tone }} />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </div>
      </div>
    );
  };

  return (
    <div className="max-w-5xl mx-auto px-4 py-6 sm:py-8">
      {/* Header */}
      <div className="flex items-center justify-between mb-4 sm:mb-6">
        <div className="flex items-center gap-3">
          <Link href="/income" className="p-2 hover:bg-gray-100 rounded-xl transition-colors">
            <svg className="w-5 h-5 text-gray-500" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}><path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" /></svg>
          </Link>
          <div>
            <h1 className="text-lg sm:text-2xl font-bold text-gray-900">年度报告</h1>
            <p className="text-xs sm:text-sm text-gray-400">📊 全年收入数据深度分析</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <button onClick={() => goYear(-1)} className="p-2 hover:bg-gray-100 rounded-xl transition-all hover:shadow-sm active:scale-90">
            <svg className="w-5 h-5 text-green-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.5}><path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" /></svg>
          </button>
          <span className="text-base sm:text-xl font-bold text-green-800 min-w-[80px] text-center">{year}年</span>
          <button onClick={() => goYear(1)} className="p-2 hover:bg-gray-100 rounded-xl transition-all hover:shadow-sm active:scale-90">
            <svg className="w-5 h-5 text-green-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.5}><path strokeLinecap="round" strokeLinejoin="round" d="M9 5l7 7-7 7" /></svg>
          </button>
        </div>
      </div>

      {loading ? (
        <div className="text-center py-20">
          <div className="w-10 h-10 border-4 border-green-200 border-t-green-600 rounded-full animate-spin mx-auto" />
          <p className="text-gray-400 mt-3">加载年度数据...</p>
        </div>
      ) : renderReport()}
    </div>
  );
}


function MonthlyRestCard({
  year,
  stats,
  months,
}: {
  year: number;
  stats: AnnualStats;
  months: string[];
}) {
  const [style, setStyle] = useState<'new' | 'old'>('new');
  const currentMonth = new Date().getFullYear() === year ? new Date().getMonth() + 1 : 1;
  const [selectedMonth, setSelectedMonth] = useState(currentMonth);

  const restValues = months.map((m) => stats.monthlyRestDays[m] || 0);
  const maxRest = Math.max(...restValues, 1);
  const avgRest = stats.restDays / 12;
  const restRate = stats.totalDays > 0
    ? stats.restDays / stats.totalDays * 100
    : (1 - stats.workRate / 100) * 100;

  const selectedKey = months.find((m) => parseInt(m.substring(5)) === selectedMonth) || months[0];
  const selectedMonthNumber = selectedKey ? parseInt(selectedKey.substring(5)) : selectedMonth;
  const selectedRest = selectedKey ? (stats.monthlyRestDays[selectedKey] || 0) : 0;
  const selectedTotal = selectedKey
    ? new Date(year, parseInt(selectedKey.substring(5)), 0).getDate()
    : 30;
  const selectedSingle = selectedKey ? (stats.monthlySingleDays[selectedKey] || 0) : 0;
  const selectedDouble = selectedKey ? (stats.monthlyDoubleDays[selectedKey] || 0) : 0;
  const selectedPct = selectedTotal > 0 ? selectedRest / selectedTotal * 100 : 0;

  return (
    <div className="bg-white rounded-2xl shadow-sm border border-gray-100 p-3 sm:p-5">
      <div className="flex items-center justify-between gap-2 mb-3">
        <h3 className="text-sm font-bold text-gray-700">🌙 每月休息天数</h3>
        <div className="flex items-center rounded-full bg-slate-100 p-0.5" role="group" aria-label="休息天数样式">
          {([['new', '新版'], ['old', '旧版']] as const).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setStyle(key)}
              aria-pressed={style === key}
              className={
                'rounded-full px-3 py-1 text-[10px] font-bold transition-all ' +
                (style === key ? 'bg-slate-900 text-white shadow-sm' : 'text-slate-400 hover:text-slate-600')
              }
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {style === 'old' ? (
        <>
          <div className="flex justify-end mb-2">
            <span className="text-[10px] text-gray-400">
              全年 单工 <b className="text-emerald-600">{stats.singleDays}</b> 天 · 双工 <b className="text-violet-600">{stats.doubleDays}</b> 天
            </span>
          </div>
          <div className="grid grid-cols-4 sm:grid-cols-6 gap-2">
            {months.map((m) => {
              const rest = stats.monthlyRestDays[m] || 0;
              const total = new Date(year, parseInt(m.substring(5)), 0).getDate();
              const pct = total > 0 ? (rest / total * 100) : 0;
              const single = stats.monthlySingleDays[m] || 0;
              const double = stats.monthlyDoubleDays[m] || 0;
              return (
                <div key={m} className="text-center p-2 sm:p-3 rounded-xl bg-gradient-to-b from-gray-50 to-white border border-gray-100">
                  <p className="text-xs font-bold text-gray-700">{parseInt(m.substring(5))}月</p>
                  <p className="text-lg font-extrabold text-amber-600 mt-0.5">{rest}</p>
                  <p className="text-[10px] text-gray-400">/{total}天</p>
                  <div className="w-full h-1.5 bg-gray-100 rounded-full mt-1 overflow-hidden">
                    <div className="h-full rounded-full bg-amber-400" style={{ width: pct.toFixed(0) + '%' }} />
                  </div>
                  <p className="text-[9px] text-amber-500 mt-0.5">{pct.toFixed(0)}%</p>
                  <div className="flex items-center justify-center gap-1 mt-1.5 pt-1.5 border-t border-gray-100">
                    <span className="text-[9px] font-medium px-1 py-0.5 rounded bg-emerald-50 text-emerald-600">单{single}</span>
                    <span className="text-[9px] font-medium px-1 py-0.5 rounded bg-violet-50 text-violet-600">双{double}</span>
                  </div>
                </div>
              );
            })}
          </div>
          <p className="text-[10px] text-gray-400 mt-2">单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次</p>
        </>
      ) : (
        <>
          <div className="grid grid-cols-3 gap-2">
            <div className="rounded-2xl bg-amber-50 px-3 py-2">
              <p className="text-[9px] text-amber-600/80">全年休息</p>
              <p className="mt-0.5 text-xl font-extrabold text-amber-600">{stats.restDays}<span className="ml-0.5 text-[9px] font-medium">天</span></p>
            </div>
            <div className="rounded-2xl bg-rose-50 px-3 py-2">
              <p className="text-[9px] text-rose-500/80">休息率</p>
              <p className="mt-0.5 text-xl font-extrabold text-rose-600">{restRate.toFixed(0)}<span className="ml-0.5 text-[9px] font-medium">%</span></p>
            </div>
            <div className="rounded-2xl bg-indigo-50 px-3 py-2">
              <p className="text-[9px] text-indigo-500/80">月均</p>
              <p className="mt-0.5 text-xl font-extrabold text-indigo-600">{avgRest.toFixed(1)}<span className="ml-0.5 text-[9px] font-medium">天</span></p>
            </div>
          </div>

          <div className="mt-4">
            <div className="relative h-40 flex items-end gap-1 px-1">
              {months.map((m) => {
                const month = parseInt(m.substring(5));
                const rest = stats.monthlyRestDays[m] || 0;
                const selected = month === selectedMonthNumber;
                const barHeight = rest > 0 ? Math.max(3, (rest / maxRest) * 112) : 3;
                return (
                  <button
                    key={m}
                    type="button"
                    onClick={() => setSelectedMonth(month)}
                    title={`${month}月：休息 ${rest} 天`}
                    aria-label={`${month}月，休息 ${rest} 天`}
                    className={
                      'relative flex h-full flex-1 flex-col items-center justify-end rounded-lg pb-0 transition-colors ' +
                      (selected ? 'bg-amber-50' : 'hover:bg-amber-50/50')
                    }
                  >
                    <span className={'mb-1 text-[9px] leading-none ' + (selected ? 'font-bold text-amber-600' : 'text-slate-400')}>
                      {rest}
                    </span>
                    <div
                      className={'w-2.5 sm:w-3 rounded-t-md transition-colors ' + (rest <= 0 ? 'bg-slate-200' : selected ? 'bg-amber-500' : 'bg-amber-300/80')}
                      style={{ height: `${barHeight}px` }}
                    />
                  </button>
                );
              })}
              <div
                className="pointer-events-none absolute left-0 right-0 border-t border-dashed border-indigo-400/60"
                style={{ bottom: `${Math.min(112, (avgRest / maxRest) * 112)}px` }}
              />
            </div>
            <div className="flex gap-1 px-1 mt-1">
              {months.map((m) => {
                const month = parseInt(m.substring(5));
                const selected = month === selectedMonthNumber;
                return (
                  <button
                    key={m}
                    type="button"
                    onClick={() => setSelectedMonth(month)}
                    className={'flex-1 text-center text-[9px] ' + (selected ? 'font-bold text-amber-600' : 'text-slate-400')}
                  >
                    {month}月
                  </button>
                );
              })}
            </div>
          </div>

          <div className="mt-3 flex items-center gap-3 rounded-2xl border border-amber-200 bg-amber-50/70 p-3">
            <div className="min-w-0 flex-1">
              <div className="flex items-baseline gap-1.5">
                <span className="text-sm font-bold text-slate-700">{selectedMonthNumber}月</span>
                <span className="text-xl font-extrabold text-amber-600">{selectedRest}</span>
                <span className="text-[10px] text-slate-400">天 / {selectedTotal} 天</span>
              </div>
              <div className="mt-1 flex flex-wrap items-center gap-1.5">
                <span className="text-[10px] text-slate-500">休息率 {selectedPct.toFixed(0)}%</span>
                <span className="rounded-md bg-emerald-50 px-1.5 py-0.5 text-[9px] font-semibold text-emerald-600">单{selectedSingle}</span>
                <span className="rounded-md bg-violet-50 px-1.5 py-0.5 text-[9px] font-semibold text-violet-600">双{selectedDouble}</span>
              </div>
            </div>
            <div
              className="relative h-12 w-12 shrink-0 rounded-full"
              style={{ background: `conic-gradient(#f59e0b ${selectedPct * 3.6}deg, #fde68a 0deg)` }}
            >
              <div className="absolute inset-1 flex items-center justify-center rounded-full bg-amber-50 text-[10px] font-bold text-amber-600">
                {selectedPct.toFixed(0)}%
              </div>
            </div>
          </div>

          <div className="mt-3 flex items-center justify-between gap-2">
            <p className="text-[10px] text-slate-400">
              全年 单工 <b className="text-emerald-600">{stats.singleDays}</b> 天 · 双工 <b className="text-violet-600">{stats.doubleDays}</b> 天
            </p>
            <p className="text-[9px] text-slate-400">虚线：月均 {avgRest.toFixed(1)} 天</p>
          </div>
          <p className="text-[10px] text-gray-400 mt-1">单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次</p>
        </>
      )}
    </div>
  );
}

export default function AnnualReportPage() {
  return <Suspense fallback={<div className='flex items-center justify-center min-h-screen'><div className='w-10 h-10 border-4 border-blue-200 border-t-blue-600 rounded-full animate-spin' /></div>}><AnnualReportContent /></Suspense>;
}
