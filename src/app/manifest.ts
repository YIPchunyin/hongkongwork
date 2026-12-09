import type { MetadataRoute } from 'next';

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: '随手HK - 香港生活助手',
    short_name: '随手HK',
    description: '香港天气、港铁到站、实时汇率、上班记工、杂费AI识别、相册管理 — 一站式香港生活工具',
    start_url: '/',
    scope: '/',
    display: 'standalone',
    orientation: 'portrait',
    background_color: '#f9fafb',
    theme_color: '#ffffff',
    lang: 'zh-HK',
    categories: ['productivity', 'utilities', 'lifestyle'],
    icons: [
      { src: '/icons/icon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any' },
      { src: '/icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any' },
      { src: '/icons/maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
    ],
    shortcuts: [
      { name: '收入', short_name: '收入', url: '/income' },
      { name: '记事', short_name: '记事', url: '/notes' },
      { name: '天气', short_name: '天气', url: '/weather' },
    ],
  };
}
