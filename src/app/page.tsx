import dynamic from 'next/dynamic';
import HomeCards from '@/components/HomeCards';
import HomeCardsBall from '@/components/HomeCardsBall';

export default function HomePage() {
  return (
    <div className="min-h-[calc(100vh-8rem)]">
      <section className="px-4 pt-6 pb-8">
        <div className="max-w-6xl mx-auto">
          <div className="mb-5 animate-fade-in-up">
            <div className="flex items-center gap-2 mb-1">
              <span className="inline-block w-2 h-2 rounded-full bg-blue-500 animate-sparkle" />
              <span className="inline-block w-2 h-2 rounded-full bg-purple-500 animate-sparkle-d1" />
              <span className="inline-block w-2 h-2 rounded-full bg-emerald-500 animate-sparkle-d2" />
              <h1 className="text-2xl sm:text-3xl font-bold text-gray-900 ml-2 bg-gradient-to-r from-blue-600 via-purple-600 to-emerald-600 bg-clip-text text-transparent">
                随手HK
              </h1>
            </div>
            <p className="text-sm text-gray-500 mt-0.5">天气 · 交通 · 汇率</p>
            <p className="mt-4 text-[11px] text-gray-400">
              👆 点下方卡片进入各功能；左下角 🧭 可展开快捷入口、调整卡片顺序
            </p>
          </div>

          <HomeCards />
        </div>
      </section>

      <HomeCardsBall />
    </div>
  );
}
