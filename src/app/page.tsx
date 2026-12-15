import dynamic from 'next/dynamic';
import Link from 'next/link';
import HoloCardHome from '@/components/HoloCardHome';

const WeatherWidget = dynamic(() => import('@/components/WeatherWidget'), { 
  loading: () => <SkeletonCard icon="🌤️" label="天气" />});
const ExchangeRateWidget = dynamic(() => import('@/components/ExchangeRateWidget'), { 
  loading: () => <SkeletonCard icon="💱" label="汇率" />});
const BusWidget = dynamic(() => import('@/components/BusWidget'), { loading: () => <SkeletonCard icon='🚌' label='🚌' />});
const MtrWidget = dynamic(() => import('@/components/MtrWidget'), { 
  loading: () => <SkeletonCard icon="🚇" label="地铁" />});

function SkeletonCard({ icon, label }: { icon: string; label: string }) {
  return (
    <div className="bg-white rounded-2xl p-5 sm:p-6 shadow-sm border border-gray-100 animate-pulse">
      <div className="w-12 h-12 bg-gray-200 rounded-xl mb-3 flex items-center justify-center text-2xl">{icon}</div>
      <div className="h-4 bg-gray-200 rounded w-16 mb-2" />
      <div className="h-3 bg-gray-100 rounded w-24 mb-3" />
      <div className="h-8 bg-gray-100 rounded w-32" />
    </div>
  );
}

const QUICK_LINKS = [
  { href: '/notes', label: '记事本', icon: '📝' },
  { href: '/expenses', label: '杂费', icon: '💸' },
  { href: '/income', label: '收入', icon: '💰' },
  { href: '/stocks', label: '股票', icon: '📈' },
  { href: '/screen', label: '选股', icon: '🎯' },
  { href: '/quant', label: '量化', icon: '🧮' },
  { href: '/wuyue.html', label: '五岳登山', icon: '⛰️' },
];

export default function HomePage() {
  return (
    <div className="min-h-[calc(100vh-8rem)]">
      <section className="px-4 pt-6 pb-8">
        <div className="max-w-6xl mx-auto">
          <div className="mb-5 grid grid-cols-1 lg:grid-cols-[1fr_auto] gap-6 items-center animate-fade-in-up">
            <div>
              <div className="flex items-center gap-2 mb-1">
                <span className="inline-block w-2 h-2 rounded-full bg-blue-500 animate-sparkle" />
                <span className="inline-block w-2 h-2 rounded-full bg-purple-500 animate-sparkle-d1" />
                <span className="inline-block w-2 h-2 rounded-full bg-emerald-500 animate-sparkle-d2" />
                <h1 className="text-2xl sm:text-3xl font-bold text-gray-900 ml-2 bg-gradient-to-r from-blue-600 via-purple-600 to-emerald-600 bg-clip-text text-transparent">
                  随手HK
                </h1>
              </div>
              <p className="text-sm text-gray-500 mt-0.5">天气 · 交通 · 汇率</p>

              <div className="mt-5 flex flex-wrap gap-2">
                {QUICK_LINKS.map((q) => {
                  const cls =
                    'inline-flex items-center gap-1.5 rounded-full border border-gray-200 bg-white px-3 py-1.5 text-xs font-medium text-gray-600 shadow-sm transition-all hover:border-emerald-300 hover:text-emerald-700 hover:shadow';
                  return q.href.endsWith('.html') ? (
                    <a key={q.href} href={q.href} className={cls}>
                      <span>{q.icon}</span>
                      {q.label}
                    </a>
                  ) : (
                    <Link key={q.href} href={q.href} className={cls}>
                      <span>{q.icon}</span>
                      {q.label}
                    </Link>
                  );
                })}
              </div>

              <p className="mt-5 text-[11px] text-gray-400">
                👆 拖动右侧全息卡看看效果，点一下翻面；下方可上传图片，卡片配色会跟着图片变
              </p>
            </div>

            <div className="flex justify-center lg:justify-end">
              <HoloCardHome />
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="animate-fade-in-up-d1 card-hover"><WeatherWidget /></div>
            <div className="animate-fade-in-up-d2 card-hover"><MtrWidget /></div>
            <div className="animate-fade-in-up-d3 card-hover"><BusWidget /></div>
            <div className="animate-fade-in-up-d3 card-hover"><ExchangeRateWidget /></div>
          </div>

          {/* 五岳登山图鉴入口 */}
          <a
            href="/wuyue.html"
            className="mt-4 block overflow-hidden rounded-2xl border border-slate-800 bg-gradient-to-br from-slate-900 via-slate-800 to-emerald-950 p-4 shadow-sm transition-all hover:shadow-lg active:scale-[0.99]"
          >
            <div className="flex items-center justify-between gap-3">
              <div className="min-w-0">
                <p className="text-[10px] font-medium uppercase tracking-[0.2em] text-emerald-300/80">Hiking Guide</p>
                <p className="mt-1 text-lg font-black text-white">五岳登山图鉴</p>
                <p className="mt-0.5 text-[11px] text-white/65">泰山 · 华山 · 衡山 · 恒山 · 嵩山 · 15 张实拍图 · 五种主题</p>
              </div>
              <span className="flex-shrink-0 text-4xl">⛰️</span>
            </div>
          </a>
        </div>
      </section>
    </div>
  );
}
