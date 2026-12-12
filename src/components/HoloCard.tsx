'use client';

/**
 * 全息 3D 闪卡（HoloCard）
 * 参考 https://github.com/Pitofi/3D-card-skill 的 CSS-3D 分层方案重新实现为 React 组件：
 *  - 指针跟随倾斜（perspective + rotateX/rotateY）
 *  - 分层景深（各层 translateZ 错开，转动时层与层分离）
 *  - 全息流光（径向渐变 + 混合模式，跟着指针走）
 *  - 支持背景图片：图片铺底，卡片配色/质感可跟随图片主色（palette）
 *  - 点击翻面（带拖动阈值判断，拖拽不算点击）
 *  - 零依赖、纯 CSS 3D，不依赖 WebGL
 */

import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type ReactNode,
  type PointerEvent,
  type KeyboardEvent,
} from 'react';
import type { CardPalette, Finish } from '@/lib/colorExtract';

export type { Finish };

export interface HoloCardProps {
  title?: string;
  subtitle?: string;
  badge?: string;
  footer?: string;
  /** 正面主图标 / 内容 */
  icon?: ReactNode;
  /** 背面标题 */
  backTitle?: string;
  /** 背面文字行 */
  backLines?: string[];
  backFooter?: string;
  /** 质感；不传且给了 palette 时用 palette 推荐的质感 */
  finish?: Finish;
  className?: string;
  /** 卡片宽度（px），高度按 2:3 自动；窄屏自动收缩 */
  width?: number;
  /** 背景图片（dataURL 或 http 地址） */
  image?: string;
  /** 从图片提取的配色；给了就用它覆盖默认配色 */
  palette?: CardPalette | null;
}

const FINISH_BG: Record<Finish, string> = {
  holo: 'linear-gradient(140deg, #0f172a 0%, #1e293b 40%, #0b1220 100%)',
  gold: 'linear-gradient(140deg, #4a2f10 0%, #7a5218 45%, #2e1d08 100%)',
  silver: 'linear-gradient(140deg, #3a3f46 0%, #5b626b 45%, #23262b 100%)',
  pearl: 'linear-gradient(140deg, #3b3f52 0%, #565a70 45%, #262836 100%)',
};

const FINISH_FOIL: Record<Finish, string> = {
  holo: 'linear-gradient(115deg, rgba(255,0,150,.55), rgba(0,220,255,.42) 35%, rgba(255,220,0,.38) 60%, rgba(140,80,255,.45) 85%)',
  gold: 'linear-gradient(118deg, rgba(230,180,80,.55), rgba(201,162,74,.18) 45%, rgba(255,244,210,.22) 70%)',
  silver: 'linear-gradient(118deg, rgba(210,214,220,.5), rgba(180,186,192,.16) 45%, rgba(245,248,252,.22) 70%)',
  pearl: 'linear-gradient(118deg, rgba(255,255,255,.4), rgba(200,205,215,.12) 50%, rgba(255,255,255,.3) 75%)',
};

export default function HoloCard({
  title,
  subtitle,
  badge,
  footer,
  icon,
  backTitle,
  backLines = [],
  backFooter,
  finish,
  className = '',
  width = 300,
  image,
  palette,
}: HoloCardProps) {
  const stageRef = useRef<HTMLDivElement>(null);
  const [tilt, setTilt] = useState({ x: 0, y: 0 });
  const [mx, setMx] = useState(50);
  const [my, setMy] = useState(40);
  const [flipped, setFlipped] = useState(false);
  const [dragging, setDragging] = useState(false);
  const downRef = useRef<{ x: number; y: number } | null>(null);
  const dragRef = useRef(false);

  const onPointerMove = useCallback((e: PointerEvent<HTMLDivElement>) => {
    const el = stageRef.current;
    if (!el) return;
    const r = el.getBoundingClientRect();
    const nx = (e.clientX - r.left) / r.width - 0.5;
    const ny = (e.clientY - r.top) / r.height - 0.5;
    setTilt({ x: -ny * 18, y: nx * 22 });
    setMx(((e.clientX - r.left) / r.width) * 100);
    setMy(((e.clientY - r.top) / r.height) * 100);
    if (downRef.current) {
      const dx = e.clientX - downRef.current.x;
      const dy = e.clientY - downRef.current.y;
      if (Math.hypot(dx, dy) > 6) dragRef.current = true;
    }
  }, []);

  const reset = useCallback(() => {
    setTilt({ x: 0, y: 0 });
    setMx(50);
    setMy(40);
    setDragging(false);
    downRef.current = null;
  }, []);

  const onPointerDown = useCallback((e: PointerEvent<HTMLDivElement>) => {
    downRef.current = { x: e.clientX, y: e.clientY };
    dragRef.current = false;
    setDragging(true);
  }, []);

  const onPointerUp = useCallback(() => {
    setDragging(false);
    downRef.current = null;
    setTimeout(() => {
      dragRef.current = false;
    }, 0);
  }, []);

  const onClick = useCallback(() => {
    if (dragRef.current) return;
    setFlipped((f) => !f);
  }, []);

  const onKeyDown = useCallback((e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      setFlipped((f) => !f);
    }
  }, []);

  useEffect(() => {
    const el = stageRef.current;
    if (!el) return;
    const onLeave = () => reset();
    el.addEventListener('pointerleave', onLeave);
    return () => el.removeEventListener('pointerleave', onLeave);
  }, [reset]);

  const effFinish: Finish = finish ?? palette?.finish ?? 'holo';
  const bg = palette ? `linear-gradient(140deg, ${palette.c1} 0%, ${palette.c2} 100%)` : FINISH_BG[effFinish];
  const foil = palette ? palette.foil : FINISH_FOIL[effFinish];
  const lightText = palette ? (image ? true : palette.text === 'light') : true;
  const ink = lightText ? '#ffffff' : '#0f172a';
  const inkSoft = lightText ? 'rgba(255,255,255,.72)' : 'rgba(15,23,42,.62)';
  const inkFaint = lightText ? 'rgba(255,255,255,.6)' : 'rgba(15,23,42,.5)';
  const titleShadow = lightText ? '0 4px 22px rgba(0,0,0,.55)' : '0 2px 14px rgba(255,255,255,.55)';
  const badgeBg = lightText ? 'rgba(255,255,255,.14)' : 'rgba(15,23,42,.10)';
  const badgeBorder = lightText ? 'rgba(255,255,255,.28)' : 'rgba(15,23,42,.22)';
  // 4:5 竖卡，比 2:3 更宽更矮，图片更好看
  const height = Math.round(width * 1.25);

  return (
    <div
      ref={stageRef}
      className={'holo-stage ' + className}
      style={{ width: `min(${width}px, 100%)`, height, maxWidth: '100%' }}
      onPointerMove={onPointerMove}
      onPointerDown={onPointerDown}
      onPointerUp={onPointerUp}
      onPointerCancel={onPointerUp}
      onClick={onClick}
      onKeyDown={onKeyDown}
      role="button"
      tabIndex={0}
      aria-label={flipped ? '翻回正面' : '翻到背面'}
    >
      <div
        className="holo-flipper"
        style={{ transform: flipped ? 'rotateY(180deg)' : 'rotateY(0deg)' }}
      >
        <div
          className="holo-card"
          style={{
            transform: `rotateX(${tilt.x}deg) rotateY(${tilt.y}deg)`,
            transition: dragging ? 'transform .08s linear' : 'transform .45s cubic-bezier(.22,.8,.3,1)',
          }}
        >
          {/* 正面 */}
          <div
            className="holo-face holo-front"
            style={{
              background: bg,
              boxShadow: palette
                ? `0 30px 60px -22px ${palette.accentSoft}, 0 6px 14px rgba(15,23,42,.2)`
                : undefined,
            }}
          >
            {/* 背景图片层 */}
            {image && (
              <>
                <div className="holo-layer" style={{ transform: 'translateZ(0px)' }}>
                  <img className="holo-img" src={image} alt="" draggable={false} />
                </div>
                <div
                  className="holo-layer"
                  style={{
                    transform: 'translateZ(1px)',
                    background: `linear-gradient(180deg, rgba(0,0,0,.12) 0%, rgba(0,0,0,.34) 45%, rgba(0,0,0,.66) 100%)`,
                  }}
                />
              </>
            )}

            {icon && (
              <div className="holo-layer" style={{ transform: 'translateZ(42px)' }}>
                <div className="holo-icon" style={{ filter: `drop-shadow(0 6px 14px ${lightText ? 'rgba(0,0,0,.5)' : 'rgba(255,255,255,.4)'})` }}>
                  {icon}
                </div>
              </div>
            )}
            {(title || subtitle) && (
              <div className="holo-layer" style={{ transform: 'translateZ(26px)' }}>
                {title && (
                  <div className="holo-title" style={{ color: ink, textShadow: titleShadow }}>{title}</div>
                )}
                {subtitle && (
                  <div className="holo-subtitle" style={{ color: inkSoft }}>{subtitle}</div>
                )}
              </div>
            )}
            {badge && (
              <div className="holo-layer holo-badge-wrap" style={{ transform: 'translateZ(14px)' }}>
                <span
                  className="holo-badge"
                  style={{
                    color: ink,
                    background: badgeBg,
                    borderColor: badgeBorder,
                    boxShadow: palette ? `0 0 0 1px ${palette.accentRing}` : undefined,
                  }}
                >
                  {badge}
                </span>
              </div>
            )}
            {footer && (
              <div className="holo-layer holo-footer" style={{ transform: 'translateZ(10px)', color: inkFaint }}>
                {footer}
              </div>
            )}

            {/* 全息箔层：跟着指针走 */}
            <div
              className="holo-foil"
              style={{
                background: foil,
                WebkitMaskImage: `radial-gradient(120% 90% at ${mx}% ${my}%, #000 20%, rgba(0,0,0,.55) 55%, transparent 80%)`,
                maskImage: `radial-gradient(120% 90% at ${mx}% ${my}%, #000 20%, rgba(0,0,0,.55) 55%, transparent 80%)`,
                filter: `hue-rotate(${(mx - 50) * 1.6 + (my - 50) * 0.8}deg)`,
              }}
            />
            {/* 高光 */}
            <div
              className="holo-glare"
              style={{
                background: `radial-gradient(60% 45% at ${mx}% ${my}%, rgba(255,255,255,${lightText ? '.28' : '.38'}), transparent 70%)`,
              }}
            />
            <div className="holo-sheen" />
            {palette && (
              <div
                className="holo-accent-ring"
                style={{ boxShadow: `inset 0 0 0 1.5px ${palette.accentRing}` }}
              />
            )}
          </div>

          {/* 背面 */}
          <div
            className="holo-face holo-back"
            style={{ transform: 'rotateY(180deg)', background: bg }}
          >
            {/* 背面同样显示这张图片，正反面一致 */}
            {image && (
              <>
                <div className="holo-layer" style={{ transform: 'translateZ(0px)' }}>
                  <img className="holo-img" src={image} alt="" draggable={false} />
                </div>
                <div
                  className="holo-layer"
                  style={{
                    transform: 'translateZ(1px)',
                    background: `linear-gradient(180deg, rgba(0,0,0,.12) 0%, rgba(0,0,0,.34) 45%, rgba(0,0,0,.66) 100%)`,
                  }}
                />
              </>
            )}
            {(backTitle || title) && (
              <div className="holo-layer" style={{ transform: 'translateZ(26px)' }}>
                <div className="holo-back-title" style={{ color: ink }}>{backTitle || title}</div>
              </div>
            )}
            {backLines.length > 0 && (
              <div className="holo-layer holo-back-lines" style={{ transform: 'translateZ(16px)' }}>
                {backLines.map((line, i) => (
                  <p key={i} className="holo-back-line" style={{ color: inkSoft }}>
                    {line}
                  </p>
                ))}
              </div>
            )}
            {backFooter && (
              <div className="holo-layer holo-footer" style={{ transform: 'translateZ(10px)', color: inkFaint }}>
                {backFooter}
              </div>
            )}
            <div
              className="holo-foil"
              style={{
                background: foil,
                WebkitMaskImage: `radial-gradient(120% 90% at ${100 - mx}% ${my}%, #000 20%, rgba(0,0,0,.5) 55%, transparent 80%)`,
                maskImage: `radial-gradient(120% 90% at ${100 - mx}% ${my}%, #000 20%, rgba(0,0,0,.5) 55%, transparent 80%)`,
                filter: `hue-rotate(${(50 - mx) * 1.6}deg)`,
              }}
            />
          </div>
        </div>
      </div>

      <style>{`
        .holo-stage {
          perspective: 1200px;
          cursor: grab;
          touch-action: pan-y;
          -webkit-tap-highlight-color: transparent;
          outline: none;
          user-select: none;
        }
        .holo-stage:active { cursor: grabbing; }
        .holo-stage:focus-visible { outline: 2px solid #10b981; outline-offset: 6px; border-radius: 18px; }
        .holo-flipper {
          position: relative;
          width: 100%;
          height: 100%;
          transform-style: preserve-3d;
          transition: transform .7s cubic-bezier(.24,.86,.3,1);
          will-change: transform;
        }
        .holo-card {
          position: absolute;
          inset: 0;
          transform-style: preserve-3d;
          will-change: transform;
        }
        .holo-face {
          position: absolute;
          inset: 0;
          border-radius: 18px;
          transform-style: preserve-3d;
          backface-visibility: hidden;
          -webkit-backface-visibility: hidden;
          overflow: hidden;
          box-shadow:
            0 30px 60px -22px rgba(15, 23, 42, 0.55),
            0 6px 14px rgba(15, 23, 42, 0.2);
        }
        .holo-layer {
          position: absolute;
          inset: 0;
          transform-style: preserve-3d;
          pointer-events: none;
        }
        .holo-img {
          position: absolute;
          inset: 0;
          width: 100%;
          height: 100%;
          object-fit: cover;
          display: block;
        }
        .holo-icon {
          position: absolute;
          top: 22px;
          left: 24px;
          font-size: 30px;
          line-height: 1;
        }
        .holo-title {
          position: absolute;
          left: 24px;
          right: 24px;
          top: 50%;
          transform: translateY(-50%);
          font-size: 34px;
          font-weight: 900;
          letter-spacing: .04em;
        }
        .holo-subtitle {
          position: absolute;
          left: 24px;
          right: 24px;
          top: calc(50% + 34px);
          font-size: 12px;
          letter-spacing: .18em;
          text-transform: uppercase;
        }
        .holo-badge-wrap {
          display: flex;
          justify-content: flex-end;
          align-items: flex-start;
          padding: 24px 24px 0 0;
        }
        .holo-badge {
          font-size: 10px;
          letter-spacing: .16em;
          padding: 5px 10px;
          border-radius: 999px;
          border: 1px solid;
          backdrop-filter: blur(4px);
        }
        .holo-footer {
          position: absolute;
          left: 24px;
          right: 24px;
          bottom: 22px;
          font-size: 10px;
          letter-spacing: .12em;
          display: flex;
          justify-content: space-between;
        }
        .holo-foil {
          position: absolute;
          inset: 0;
          mix-blend-mode: screen;
          opacity: .85;
          pointer-events: none;
          transition: filter .18s ease-out;
        }
        .holo-glare {
          position: absolute;
          inset: 0;
          pointer-events: none;
          mix-blend-mode: soft-light;
        }
        .holo-sheen {
          position: absolute;
          inset: 0;
          pointer-events: none;
          background: repeating-linear-gradient(
            115deg,
            rgba(255,255,255,.05) 0 2px,
            transparent 2px 16px
          );
          mix-blend-mode: overlay;
          opacity: .7;
        }
        .holo-accent-ring {
          position: absolute;
          inset: 0;
          border-radius: 18px;
          pointer-events: none;
        }
        .holo-back-title {
          position: absolute;
          left: 24px;
          right: 24px;
          top: 26px;
          font-size: 15px;
          font-weight: 800;
          letter-spacing: .2em;
        }
        .holo-back-lines {
          padding: 66px 24px 0;
        }
        .holo-back-line {
          font-size: 11px;
          line-height: 1.9;
          margin: 0;
        }
        .holo-back-line::before {
          content: '· ';
          opacity: .5;
        }
        @media (prefers-reduced-motion: reduce) {
          .holo-flipper, .holo-foil { transition: none !important; }
        }
      `}</style>
    </div>
  );
}
