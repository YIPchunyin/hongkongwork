'use client';

import { useEffect, useState } from 'react';

interface EquityChartProps {
  labels: string[];
  strategy: number[];
  benchmark: number[];
}

/** 回测资金曲线（策略 vs 买入持有），Chart.js 按需加载 */
export default function EquityChart({ labels, strategy, benchmark }: EquityChartProps) {
  const [LineComp, setLineComp] = useState<any>(null);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      const { Chart, CategoryScale, LinearScale, LineElement, PointElement, Title, Tooltip, Legend, Filler } = await import('chart.js');
      Chart.register(CategoryScale, LinearScale, LineElement, PointElement, Title, Tooltip, Legend, Filler);
      const { Line } = await import('react-chartjs-2');
      if (cancelled) return;
      setLineComp(() => Line);
      setLoaded(true);
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  if (!loaded || !LineComp || labels.length < 2) {
    return (
      <div className="flex h-56 items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-[3px] border-blue-100 border-t-blue-500" />
      </div>
    );
  }

  // 曲线太密只画一部分点
  const step = Math.max(1, Math.floor(labels.length / 300));
  const thin = (arr: number[]) => arr.filter((_, i) => i % step === 0);
  const thinLabels = labels.filter((_, i) => i % step === 0);

  return (
    <LineComp
      data={{
        labels: thinLabels,
        datasets: [
          {
            label: '策略',
            data: thin(strategy),
            borderColor: '#2563EB',
            backgroundColor: 'rgba(37,99,235,0.08)',
            borderWidth: 2,
            pointRadius: 0,
            fill: true,
            tension: 0.15,
          },
          {
            label: '買入持有',
            data: thin(benchmark),
            borderColor: '#9CA3AF',
            borderDash: [5, 4],
            borderWidth: 1.5,
            pointRadius: 0,
            fill: false,
            tension: 0.15,
          },
        ],
      }}
      options={{
        responsive: true,
        maintainAspectRatio: false,
        interaction: { mode: 'index', intersect: false },
        animation: false,
        plugins: {
          legend: {
            labels: { boxWidth: 18, boxHeight: 2, font: { size: 11 }, color: '#6B7280' },
          },
          tooltip: {
            callbacks: {
              label: (ctx: any) => `${ctx.dataset.label}: ${ctx.parsed.y.toFixed(2)}×`,
            },
          },
        },
        scales: {
          x: {
            ticks: { maxTicksLimit: 8, font: { size: 10 }, color: '#9CA3AF' },
            grid: { display: false },
          },
          y: {
            ticks: { font: { size: 10 }, color: '#9CA3AF', callback: (v: any) => Number(v).toFixed(1) + '×' },
            grid: { color: '#F3F4F6' },
          },
        },
      }}
    />
  );
}
