export type HomeCardId = 'weather' | 'mtr' | 'bus' | 'exchange' | 'holo' | 'wuyue';

export interface HomeCardDef {
  id: HomeCardId;
  label: string;
  icon: string;
  href: string;
}

/** 首页卡片（顺序可在悬浮球里编辑） */
export const HOME_CARDS: HomeCardDef[] = [
  { id: 'weather', label: '天气', icon: '🌤️', href: '/weather' },
  { id: 'mtr', label: '地铁', icon: '🚇', href: '/mtr' },
  { id: 'bus', label: '巴士', icon: '🚌', href: '/bus' },
  { id: 'exchange', label: '汇率', icon: '💱', href: '/exchange-rate' },
  { id: 'holo', label: '3D 闪卡', icon: '✨', href: '/holo' },
  { id: 'wuyue', label: '五岳登山', icon: '⛰️', href: '/wuyue.html' },
];

const STORAGE_KEY = 'hk-home-cards-order-v1';
export const HOME_CARDS_EVENT = 'hk-home-cards-change';

export function defaultHomeCardOrder(): HomeCardId[] {
  return HOME_CARDS.map((c) => c.id);
}

export function loadHomeCardOrder(): HomeCardId[] {
  if (typeof window === 'undefined') return defaultHomeCardOrder();
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return defaultHomeCardOrder();
    const saved = JSON.parse(raw);
    if (!Array.isArray(saved)) return defaultHomeCardOrder();
    const valid = new Set<string>(HOME_CARDS.map((c) => c.id));
    const order = saved.filter((id): id is HomeCardId => typeof id === 'string' && valid.has(id));
    // 以后新增的卡片自动补到末尾
    HOME_CARDS.forEach((c) => {
      if (!order.includes(c.id)) order.push(c.id);
    });
    return order;
  } catch {
    return defaultHomeCardOrder();
  }
}

export function saveHomeCardOrder(order: HomeCardId[]) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(order));
  } catch {
    /* 忽略 */
  }
  try {
    window.dispatchEvent(new Event(HOME_CARDS_EVENT));
  } catch {
    /* 忽略 */
  }
}
