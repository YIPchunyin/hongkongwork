'use client';

/**
 * 首页全息卡的客户端包装：支持更换背景图片，并按图片主色自动改变卡片风格。
 * 图片压缩后存 localStorage（不上传服务器），刷新后保留。
 */

import { useCallback, useEffect, useRef, useState } from 'react';
import HoloCard from './HoloCard';
import { compressImage, extractPalette, type CardPalette, type Finish } from '@/lib/colorExtract';

const STORAGE_KEY = 'hk-holo-card-image';
const FINISH_KEY = 'hk-holo-card-finish';

const FINISH_OPTIONS: { key: 'auto' | Finish; label: string }[] = [
  { key: 'auto', label: '自动' },
  { key: 'holo', label: '全息' },
  { key: 'gold', label: '烫金' },
  { key: 'silver', label: '银箔' },
  { key: 'pearl', label: '珠光' },
];

export default function HoloCardHome() {
  const [image, setImage] = useState<string | null>(null);
  const [palette, setPalette] = useState<CardPalette | null>(null);
  const [finish, setFinish] = useState<'auto' | Finish>('auto');
  const [busy, setBusy] = useState(false);
  // 手机占屏宽 90%，桌面固定 320
  const [cardWidth, setCardWidth] = useState(320);

  const [error, setError] = useState('');
  const reqRef = useRef(0);
  const fileRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const calc = () => {
      const vw = window.innerWidth;
      const target = vw < 640 ? Math.round(vw * 0.96) : 340;
      setCardWidth(Math.max(240, Math.min(target, 480)));
    };
    calc();
    window.addEventListener('resize', calc);
    return () => window.removeEventListener('resize', calc);
  }, []);

  // 挂载后读取本地保存的图片与质感（避免 SSR 水合不一致）
  useEffect(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      const savedFinish = localStorage.getItem(FINISH_KEY);
      if (savedFinish === 'holo' || savedFinish === 'gold' || savedFinish === 'silver' || savedFinish === 'pearl') {
        setFinish(savedFinish);
      }
      if (saved) {
        setImage(saved);
        extractPalette(saved).then((p) => {
          if (p) setPalette(p);
        });
      }
    } catch {
      /* localStorage 不可用时静默降级 */
    }
  }, []);

  const applyImage = useCallback(async (dataUrl: string | null) => {
    setImage(dataUrl);
    setPalette(null);
    try {
      if (dataUrl) localStorage.setItem(STORAGE_KEY, dataUrl);
      else localStorage.removeItem(STORAGE_KEY);
    } catch {
      setError('图片较大，本地存储空间不足（本次仍可预览）');
    }
    if (dataUrl) {
      const req = ++reqRef.current;
      const p = await extractPalette(dataUrl);
      // 只接受最后一次上传的取色结果
      if (req === reqRef.current) setPalette(p);
    }
  }, []);

  const onPick = useCallback(async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setError('请选择图片文件');
      return;
    }
    setBusy(true);
    setError('');
    try {
      const dataUrl = await compressImage(file);
      await applyImage(dataUrl);
    } catch (err) {
      setError(err instanceof Error ? err.message : '图片处理失败');
    } finally {
      setBusy(false);
    }
  }, [applyImage]);

  const onClear = useCallback(() => {
    void applyImage(null);
    setError('');
  }, [applyImage]);

  const onFinish = useCallback((key: 'auto' | Finish) => {
    setFinish(key);
    try {
      if (key === 'auto') localStorage.removeItem(FINISH_KEY);
      else localStorage.setItem(FINISH_KEY, key);
    } catch {
      /* 忽略 */
    }
  }, []);

  return (
    <div className="flex w-full flex-col items-center gap-3">
      <HoloCard
        width={cardWidth}
        image={image ?? undefined}
        palette={palette}
        finish={finish === 'auto' ? undefined : finish}
      />

      {/* 换图工具栏 */}
      <div className="w-full" style={{ maxWidth: cardWidth }}>
        <div className="flex items-center justify-center gap-2">
          <input
            ref={fileRef}
            type="file"
            accept="image/*"
            className="hidden"
            onChange={onPick}
          />
          <button
            type="button"
            onClick={() => fileRef.current?.click()}
            disabled={busy}
            className="rounded-full border border-gray-200 bg-white px-3 py-1.5 text-[11px] font-medium text-gray-600 shadow-sm transition-all hover:border-emerald-300 hover:text-emerald-700 disabled:opacity-50"
          >
            {busy ? '处理中…' : image ? '🖼️ 换图片' : '🖼️ 上传图片'}
          </button>
          {image && (
            <button
              type="button"
              onClick={onClear}
              className="rounded-full border border-gray-200 bg-white px-3 py-1.5 text-[11px] font-medium text-gray-500 shadow-sm transition-all hover:border-red-300 hover:text-red-600"
            >
              🗑️ 清空
            </button>
          )}
        </div>

        <div className="mt-2 flex items-center justify-center gap-1">
          <span className="mr-1 text-[10px] text-gray-400">质感</span>
          {FINISH_OPTIONS.map((o) => (
            <button
              key={o.key}
              type="button"
              onClick={() => onFinish(o.key)}
              className={
                'rounded-full px-2 py-0.5 text-[10px] font-medium transition-colors ' +
                (finish === o.key
                  ? 'bg-gray-900 text-white'
                  : 'bg-gray-100 text-gray-500 hover:bg-gray-200')
              }
            >
              {o.label}
            </button>
          ))}
        </div>

        {palette && (
          <div className="mt-2 flex items-center justify-center gap-1.5 text-[10px] text-gray-400">
            <span>自动配色</span>
            <span
              className="inline-block h-2.5 w-2.5 rounded-full ring-1 ring-black/10"
              style={{ background: palette.c1 }}
              title="主色"
            />
            <span
              className="inline-block h-2.5 w-2.5 rounded-full ring-1 ring-black/10"
              style={{ background: palette.c2 }}
              title="次色"
            />
            <span
              className="inline-block h-2.5 w-2.5 rounded-full ring-1 ring-black/10"
              style={{ background: palette.accent }}
              title="强调色"
            />
            <span className="ml-1">
              {palette.finish === 'gold' ? '暖色→烫金' : palette.finish === 'silver' ? '素色→银箔' : palette.finish === 'pearl' ? '浅素→珠光' : '多彩→全息'}
            </span>
          </div>
        )}

        {error && <p className="mt-2 text-center text-[10px] text-red-500">{error}</p>}
      </div>
    </div>
  );
}
