import Link from 'next/link';
import HoloCardHome from '@/components/HoloCardHome';

export const metadata = {
  title: '3D 全息闪卡 - 随手HK',
  description: '拖动倾斜、点一下翻面、上传图片自动配色的 3D 全息闪卡',
};

export default function HoloPage() {
  return (
    <div className="min-h-[calc(100vh-8rem)] bg-gradient-to-br from-slate-50 via-white to-indigo-50/50 pb-24">
      <div className="mx-auto max-w-md px-4 pt-5">
        <Link href="/" className="inline-flex items-center gap-1 text-xs text-gray-400 transition-colors hover:text-emerald-600">
          <svg className="h-3.5 w-3.5" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
            <path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" />
          </svg>
          返回首页
        </Link>
        <div className="mt-3">
          <h1 className="flex items-center gap-2 text-xl font-black text-gray-900">
            ✨ 3D 全息闪卡
          </h1>
          <p className="mt-1 text-[11px] leading-relaxed text-gray-400">
            按住拖动会倾斜、点一下翻面；下方可上传图片，卡片配色和质感会跟着图片自动变
          </p>
        </div>
        <div className="mt-5 flex justify-center">
          <HoloCardHome />
        </div>
      </div>
    </div>
  );
}
