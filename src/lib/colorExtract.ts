/**
 * 从图片提取卡片配色：主色 / 次色 / 强调色 / 全息箔渐变 / 文字色 / 推荐质感
 * 纯前端 canvas 取色，不上传服务器。
 */

export type Finish = 'holo' | 'gold' | 'silver' | 'pearl';

export interface CardPalette {
  /** 背景渐变起点（压暗的主色） */
  c1: string;
  /** 背景渐变终点（压暗的次色） */
  c2: string;
  /** 强调色（用于徽章/描边） */
  accent: string;
  /** 强调色（半透明，用于外发光） */
  accentSoft: string;
  /** 强调色（描边用，低透明度） */
  accentRing: string;
  /** 全息箔渐变 */
  foil: string;
  /** 文字颜色 */
  text: 'light' | 'dark';
  /** 根据图片自动推荐的质感 */
  finish: Finish;
  /** 主色原始 RGB（调试/其他用途） */
  raw: [number, number, number];
}

const clamp255 = (n: number) => Math.max(0, Math.min(255, Math.round(n)));
const rgb = (r: number, g: number, b: number, a = 1) =>
  a >= 1 ? `rgb(${clamp255(r)}, ${clamp255(g)}, ${clamp255(b)})` : `rgba(${clamp255(r)}, ${clamp255(g)}, ${clamp255(b)}, ${a})`;

/** 压暗/提亮：factor < 1 压暗，> 1 提亮 */
function shade(c: [number, number, number], factor: number): [number, number, number] {
  if (factor <= 1) {
    return [c[0] * factor, c[1] * factor, c[2] * factor];
  }
  return [c[0] + (255 - c[0]) * (factor - 1), c[1] + (255 - c[1]) * (factor - 1), c[2] + (255 - c[2]) * (factor - 1)];
}

function luminance(r: number, g: number, b: number): number {
  return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255;
}

function hsl(r: number, g: number, b: number): { h: number; s: number; l: number } {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;
  const d = max - min;
  let h = 0;
  let s = 0;
  if (d !== 0) {
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) * 60;
    else if (max === gn) h = ((bn - rn) / d + 2) * 60;
    else h = ((rn - gn) / d + 4) * 60;
  }
  return { h, s, l };
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('图片加载失败'));
    img.src = src;
  });
}

/** 从图片中提取配色 */
export async function extractPalette(src: string): Promise<CardPalette | null> {
  try {
    const img = await loadImage(src);
    const size = 56;
    const canvas = document.createElement('canvas');
    canvas.width = size;
    canvas.height = size;
    const ctx = canvas.getContext('2d', { willReadFrequently: true });
    if (!ctx) return null;
    ctx.drawImage(img, 0, 0, size, size);
    const data = ctx.getImageData(0, 0, size, size).data;

    // 按 32 量化分桶，按"饱和度² × 亮度"加权，偏好有色彩的中间调
    const buckets = new Map<string, { r: number; g: number; b: number; w: number }>();
    let totalPx = 0;
    for (let i = 0; i < data.length; i += 4) {
      const a = data[i + 3];
      if (a < 128) continue;
      const r = data[i];
      const g = data[i + 1];
      const b = data[i + 2];
      const { s, l } = hsl(r, g, b);
      totalPx++;
      // 太黑或太白不参与主色（会得到无趣的灰）
      if (l < 0.06 || l > 0.96) continue;
      const key = `${r >> 5}-${g >> 5}-${b >> 5}`;
      const w = (0.25 + s) * (0.4 + Math.min(l, 0.8));
      const cur = buckets.get(key);
      if (cur) {
        cur.r += r * w;
        cur.g += g * w;
        cur.b += b * w;
        cur.w += w;
      } else {
        buckets.set(key, { r: r * w, g: g * w, b: b * w, w });
      }
    }
    if (buckets.size === 0 || totalPx === 0) return null;

    const ranked = [...buckets.values()]
      .map((b) => ({ r: b.r / b.w, g: b.g / b.w, b: b.b / b.w, w: b.w }))
      .sort((x, y) => y.w - x.w);

    const main = ranked[0];
    const second = ranked[1] ?? ranked[0];

    const mainRgb: [number, number, number] = [main.r, main.g, main.b];
    const secondRgb: [number, number, number] = [second.r, second.g, second.b];
    const mainHsl = hsl(...mainRgb);
    const mainLum = luminance(...mainRgb);

    // 背景：压暗主/次色，保证白字可读
    const c1 = shade(mainRgb, mainLum > 0.5 ? 0.32 : 0.55);
    const c2 = shade(secondRgb, mainLum > 0.5 ? 0.22 : 0.4);

    // 强调色：提亮主色
    const accent = shade(mainRgb, 1.55);

    // 文字色：按"实际渲染的背景"亮度决定（背景已被压暗，通常都是浅色文字）
    const text: 'light' | 'dark' = luminance(...c1) > 0.55 ? 'dark' : 'light';

    // 全息箔：主色 + 次色 + 一个互补色，做成三色渐变
    const foil = `linear-gradient(115deg,
      ${rgb(main.r, main.g, main.b, 0.62)} 0%,
      ${rgb(second.r, second.g, second.b, 0.42)} 38%,
      ${rgb(255 - main.r * 0.6, 255 - main.g * 0.6, 255 - main.b * 0.6, 0.38)} 66%,
      ${rgb(main.r, main.g, main.b, 0.55)} 100%)`;

    // 自动推荐质感
    let finish: Finish = 'holo';
    if (mainHsl.s < 0.14) {
      finish = mainHsl.l > 0.55 ? 'silver' : 'pearl';
    } else if (mainHsl.h >= 20 && mainHsl.h <= 55 && mainHsl.s >= 0.25) {
      finish = 'gold';
    }

    return {
      c1: rgb(...c1),
      c2: rgb(...c2),
      accent: rgb(...accent),
      accentSoft: rgb(accent[0], accent[1], accent[2], 0.6),
      accentRing: rgb(accent[0], accent[1], accent[2], 0.35),
      foil,
      text,
      finish,
      raw: [main.r, main.g, main.b],
    };
  } catch {
    return null;
  }
}

/** 把上传的图片压缩成适合存 localStorage 的 dataURL（最长边 1000px，JPEG 0.85） */
export function compressImage(file: File, maxSide = 1000): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('读取文件失败'));
    reader.onload = () => {
      const src = String(reader.result || '');
      const img = new Image();
      img.onerror = () => reject(new Error('图片解析失败'));
      img.onload = () => {
        const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          reject(new Error('canvas 不可用'));
          return;
        }
        // 透明 PNG 转 JPEG 会变黑：先铺一层深色底，保证观感一致
        ctx.fillStyle = '#0b1220';
        ctx.fillRect(0, 0, w, h);
        ctx.drawImage(img, 0, 0, w, h);
        try {
          resolve(canvas.toDataURL('image/jpeg', 0.85));
        } catch {
          // 透明 PNG 转 JPEG 会变黑，退一步保留 PNG
          resolve(canvas.toDataURL('image/png'));
        }
      };
      img.src = src;
    };
    reader.readAsDataURL(file);
  });
}
