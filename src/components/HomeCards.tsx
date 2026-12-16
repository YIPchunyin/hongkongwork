'use client';

import { useEffect, useState } from 'react';
import dynamic from 'next/dynamic';
import Link from 'next/link';
import {
  HOME_CARDS,
  HOME_CARDS_EVENT,
  loadHomeCardOrder,
  type HomeCardId,
} from '@/lib/homeCards';

function SkeletonCard({ icon }: { icon: string }) {
  return (
    <div className="bg-white rounded-2xl p-5 sm:p-6 shadow-sm border border-gray-100 animate-pulse">
      <div className="w-12 h-12 bg-gray-200 rounded-xl mb-3 flex items-center justify-center text-2xl">{icon}</div>
      <div className="h-4 bg-gray-200 rounded w-16 mb-2" />
      <div className="h-3 bg-gray-100 rounded w-24 mb-3" />
      <div className="h-8 bg-gray-100 rounded w-32" />
    </div>
  );
}

const WeatherWidget = dynamic(() => import('@/components/WeatherWidget'), {
  loading: () => <SkeletonCard icon="🌤️" />,
});
const MtrWidget = dynamic(() => import('@/components/MtrWidget'), {
  loading: () => <SkeletonCard icon="🚇" />,
});
const BusWidget = dynamic(() => import('@/components/BusWidget'), {
  loading: () => <SkeletonCard icon="🚌" />,
});
const ExchangeRateWidget = dynamic(() => import('@/components/ExchangeRateWidget'), {
  loading: () => <SkeletonCard icon="💱" />,
});

/** 3D 闪卡入口（不再显示多余的那行说明文字） */
function HoloEntry() {
  return (
    <Link
      href="/holo"
      className="group relative flex h-full min-h-[168px] items-center gap-3.5 overflow-hidden rounded-2xl bg-gradient-to-br from-indigo-500 via-purple-500 to-fuchsia-500 p-4 text-white shadow-lg transition-all hover:shadow-xl active:scale-[0.99]"
    >
      <div className="pointer-events-none absolute -right-6 -top-10 h-28 w-28 rounded-full bg-white/15 blur-2xl" />
      <div className="pointer-events-none absolute -bottom-10 -left-4 h-24 w-24 rounded-full bg-cyan-300/20 blur-2xl" />
      <div className="relative h-16 w-12 flex-shrink-0 overflow-hidden rounded-lg border border-white/30 bg-white/10 shadow-md">
        <div className="absolute inset-0 bg-gradient-to-br from-white/45 via-transparent to-white/10" />
        <div className="absolute inset-x-1 bottom-1.5 h-1.5 rounded-full bg-white/50" />
        <div className="absolute inset-x-1 top-1.5 h-1 rounded-full bg-white/30" />
      </div>
      <div className="relative min-w-0">
        <p className="text-[10px] font-semibold uppercase tracking-widest text-white/70">Holo Card</p>
        <p className="mt-0.5 text-lg font-black leading-tight">3D 全息闪卡</p>
      </div>
      <svg
        className="relative ml-auto h-5 w-5 flex-shrink-0 text-white/80 transition-transform group-hover:translate-x-1"
        fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.2}
      >
        <path strokeLinecap="round" strokeLinejoin="round" d="M9 5l7 7-7 7" />
      </svg>
    </Link>
  );
}

/** 五岳登山入口 */
function WuyueEntry() {
  return (
    <a
      href="/wuyue.html"
      className="group flex h-full min-h-[168px] flex-col justify-between overflow-hidden rounded-2xl border border-slate-800 bg-gradient-to-br from-slate-900 via-slate-800 to-emerald-950 p-4 text-white shadow-sm transition-all hover:shadow-lg active:scale-[0.99]"
    >
      <div>
        <p className="text-[10px] font-medium uppercase tracking-[0.2em] text-emerald-300/80">Hiking Guide</p>
        <p className="mt-1 text-lg font-black">五岳登山图鉴</p>
        <p className="mt-0.5 text-[11px] text-white/65">泰山 · 华山 · 衡山 · 恒山 · 嵩山 · 15 张实拍图</p>
      </div>
      <span className="self-end text-4xl">⛰️</span>
    </a>
  );
}

function renderCard(id: HomeCardId) {
  switch (id) {
    case 'weather':
      return <WeatherWidget />;
    case 'mtr':
      return <MtrWidget />;
    case 'bus':
      return <BusWidget />;
    case 'exchange':
      return <ExchangeRateWidget />;
    case 'holo':
      return <HoloEntry />;
    case 'wuyue':
      return <WuyueEntry />;
    default:
      return null;
  }
}

/** 首页卡片网格：顺序和悬浮球共用 localStorage */
export default function HomeCards() {
  const [order, setOrder] = useState<HomeCardId[]>(() => HOME_CARDS.map((c) => c.id));

  useEffect(() => {
    const sync = () => setOrder(loadHomeCardOrder());
    sync();
    window.addEventListener(HOME_CARDS_EVENT, sync);
    window.addEventListener('storage', sync);
    return () => {
      window.removeEventListener(HOME_CARDS_EVENT, sync);
      window.removeEventListener('storage', sync);
    };
  }, []);

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
      {order.map((id, i) => (
        <div key={id} className={'animate-fade-in-up-d' + Math.min(6, i + 1) + ' card-hover'}>
          {renderCard(id)}
        </div>
      ))}
    </div>
  );
}
