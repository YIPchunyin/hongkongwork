'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import {
  HOME_CARDS,
  HOME_CARDS_EVENT,
  loadHomeCardOrder,
  saveHomeCardOrder,
  type HomeCardId,
} from '@/lib/homeCards';

/** 首页悬浮球：列出首页卡片，点开竖向展开，可编辑首页卡片顺序 */
export default function HomeCardsBall() {
  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState(false);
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

  const move = (idx: number, dir: -1 | 1) => {
    const target = idx + dir;
    if (target < 0 || target >= order.length) return;
    const next = [...order];
    [next[idx], next[target]] = [next[target], next[idx]];
    setOrder(next);
    saveHomeCardOrder(next);
  };

  const close = () => {
    setOpen(false);
    setEditing(false);
  };

  const defOf = (id: HomeCardId) => HOME_CARDS.find((c) => c.id === id)!;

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
              <span className="text-[11px] font-bold text-gray-500">首页卡片</span>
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
              {order.map((id, idx) => {
                const q = defOf(id);
                const inner = (
                  <>
                    <span className="text-base leading-none">{q.icon}</span>
                    <span className="truncate text-xs font-medium text-gray-700">{q.label}</span>
                  </>
                );
                return editing ? (
                  <div key={id} className="flex items-center gap-2 rounded-xl bg-gray-50 px-2.5 py-2">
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
                        disabled={idx === order.length - 1}
                        onClick={() => move(idx, 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-gray-200 bg-white text-gray-500 disabled:opacity-30"
                      >
                        ↓
                      </button>
                    </div>
                  </div>
                ) : q.href.endsWith('.html') ? (
                  <a
                    key={id}
                    href={q.href}
                    onClick={close}
                    className="flex items-center gap-2.5 rounded-xl px-2.5 py-2 transition-colors hover:bg-emerald-50 active:bg-emerald-100"
                  >
                    {inner}
                  </a>
                ) : (
                  <Link
                    key={id}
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
