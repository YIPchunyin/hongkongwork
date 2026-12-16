'use client';

import { useEffect, useMemo, useState } from 'react';
import Link from 'next/link';

export interface QuickLink {
  href: string;
  label: string;
  icon: string;
}

export const DEFAULT_QUICK_LINKS: QuickLink[] = [
  { href: '/notes', label: '记事本', icon: '📝' },
  { href: '/expenses', label: '杂费', icon: '💸' },
  { href: '/income', label: '收入', icon: '💰' },
  { href: '/stocks', label: '股票', icon: '📈' },
  { href: '/screen', label: '选股', icon: '🎯' },
  { href: '/quant', label: '量化', icon: '🧮' },
  { href: '/wuyue.html', label: '五岳登山', icon: '⛰️' },
  { href: '/holo', label: '3D 闪卡', icon: '✨' },
];

const STORAGE_KEY = 'hk-quick-links-order-v1';

/** 首页快捷入口：收进左下角悬浮球，点开竖向列表，可编辑顺序 */
export default function QuickLinksBall() {
  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [items, setItems] = useState<QuickLink[]>(DEFAULT_QUICK_LINKS);

  // 读取本地保存的顺序，兼容以后新增的入口
  useEffect(() => {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return;
      const saved: { href?: string }[] = JSON.parse(raw);
      if (!Array.isArray(saved)) return;
      const byHref = new Map(DEFAULT_QUICK_LINKS.map((l) => [l.href, l]));
      const ordered: QuickLink[] = [];
      saved.forEach((s) => {
        const hit = s && typeof s.href === 'string' ? byHref.get(s.href) : undefined;
        if (hit && !ordered.includes(hit)) ordered.push(hit);
      });
      DEFAULT_QUICK_LINKS.forEach((l) => {
        if (!ordered.includes(l)) ordered.push(l);
      });
      setItems(ordered);
    } catch {
      /* localStorage 不可用时用默认顺序 */
    }
  }, []);

  const save = (next: QuickLink[]) => {
    setItems(next);
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(next.map((l) => ({ href: l.href }))));
    } catch {
      /* 忽略 */
    }
  };

  const move = (idx: number, dir: -1 | 1) => {
    const target = idx + dir;
    if (target < 0 || target >= items.length) return;
    const next = [...items];
    [next[idx], next[target]] = [next[target], next[idx]];
    save(next);
  };

  const close = () => {
    setOpen(false);
    setEditing(false);
  };

  const orderedKeys = useMemo(() => items.map((i) => i.href).join(','), [items]);

  return (
    <>
      {open && <div className="fixed inset-0 z-[55] bg-black/10" onClick={close} />}

      <div
        className="fixed left-3 z-[60] flex flex-col items-start"
        style={{ bottom: 'calc(0.75rem + env(safe-area-inset-bottom, 0px))' }}
      >
        {open && (
          <div className="mb-2 w-60 overflow-hidden rounded-2xl border border-gray-100 bg-white/95 p-2 shadow-2xl backdrop-blur-xl">
            <div className="flex items-center justify-between px-1.5 pb-1.5 pt-0.5">
              <span className="text-[11px] font-bold text-gray-500">快捷入口</span>
              <button
                type="button"
                onClick={() => setEditing((v) => !v)}
                className={
                  'rounded-full px-2 py-0.5 text-[10px] font-medium transition-colors ' +
                  (editing ? 'bg-gray-900 text-white' : 'bg-gray-100 text-gray-500 hover:bg-gray-200')
                }
              >
                {editing ? '完成' : '✏️ 编辑顺序'}
              </button>
            </div>

            <div className="space-y-0.5">
              {items.map((q, idx) => {
                const inner = (
                  <>
                    <span className="text-base leading-none">{q.icon}</span>
                    <span className="truncate text-xs font-medium text-gray-700">{q.label}</span>
                  </>
                );
                return editing ? (
                  <div
                    key={q.href}
                    className="flex items-center gap-2 rounded-xl bg-gray-50 px-2.5 py-2"
                  >
                    {inner}
                    <div className="ml-auto flex items-center gap-1">
                      <button
                        type="button"
                        aria-label={`上移 ${q.label}`}
                        disabled={idx === 0}
                        onClick={() => move(idx, -1)}
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-gray-200 bg-white text-gray-500 disabled:opacity-30"
                      >
                        ↑
                      </button>
                      <button
                        type="button"
                        aria-label={`下移 ${q.label}`}
                        disabled={idx === items.length - 1}
                        onClick={() => move(idx, 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-gray-200 bg-white text-gray-500 disabled:opacity-30"
                      >
                        ↓
                      </button>
                    </div>
                  </div>
                ) : q.href.endsWith('.html') ? (
                  <a
                    key={q.href}
                    href={q.href}
                    onClick={close}
                    className="flex items-center gap-2.5 rounded-xl px-2.5 py-2 transition-colors hover:bg-emerald-50 active:bg-emerald-100"
                  >
                    {inner}
                  </a>
                ) : (
                  <Link
                    key={q.href}
                    href={q.href}
                    onClick={close}
                    className="flex items-center gap-2.5 rounded-xl px-2.5 py-2 transition-colors hover:bg-emerald-50 active:bg-emerald-100"
                  >
                    {inner}
                  </Link>
                );
              })}
            </div>
          </div>
        )}

        <button
          type="button"
          aria-label={open ? '收起快捷入口' : '展开快捷入口'}
          aria-expanded={open}
          onClick={() => (open ? close() : setOpen(true))}
          className="flex h-12 w-12 items-center justify-center rounded-full bg-white/95 text-xl shadow-[0_10px_30px_-8px_rgba(15,23,42,0.35)] ring-1 ring-slate-900/[0.06] backdrop-blur-xl transition-transform active:scale-95"
        >
          {open ? (
            <svg className="h-5 w-5 text-gray-500" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.2}>
              <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          ) : (
            <span aria-hidden>🧭</span>
          )}
        </button>
      </div>
    </>
  );
}
