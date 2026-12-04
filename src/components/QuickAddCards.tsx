'use client';

export interface PatternItem {
  industry: string;
  company: string;
  shift: string;
  hours: number;
  amount: number;
  count: number;
  latestDate: string;
}

interface QuickAddCardsProps {
  /** 根据最近收入算出来的常用工作模板 */
  patterns: PatternItem[];
  /** 该日期已有的收入记录，用于标记「已记」 */
  dayRecords?: any[];
  /** 已勾选的模板 key */
  selected: Set<string>;
  onToggle: (key: string) => void;
  /** 单击一张卡片：没勾选时直接入账 */
  onAddOne: (p: PatternItem) => void;
  busy?: boolean;
}

export const patternKey = (p: PatternItem) =>
  [p.industry, p.company, p.shift, p.hours].join('::');

export const recordKey = (r: any) =>
  [r.industry || '', r.company || '', r.shift || '', r.hours || 0].join('::');

/** 最近两个月出现过的工作，按出现次数排序，最多 6 个 */
export function buildPatterns(incomes: any[]): PatternItem[] {
  const twoMonthsAgo = new Date();
  twoMonthsAgo.setMonth(twoMonthsAgo.getMonth() - 2);

  const patternMap = new Map<string, PatternItem>();
  incomes.forEach((i: any) => {
    if (!i.date) return;
    if (new Date(i.date) < twoMonthsAgo) return;
    if (!i.industry && !i.company) return;
    const key = recordKey(i);
    if (!patternMap.has(key)) {
      patternMap.set(key, {
        industry: i.industry || '',
        company: i.company || '',
        shift: i.shift || '',
        hours: i.hours || 0,
        amount: i.amount || 0,
        count: 0,
        latestDate: i.date || '',
      });
    }
    const p = patternMap.get(key)!;
    p.count++;
    if (i.date > p.latestDate) {
      p.latestDate = i.date;
      p.amount = i.amount || 0;
    }
  });

  return Array.from(patternMap.values()).sort((a, b) => b.count - a.count).slice(0, 6);
}

const companyColor = (com: string) => {
  const colors: Record<string, string> = {
    '国益': '#DC2626',
    '煌府': '#2563EB',
    '益哥': '#16A34A',
  };
  return colors[com] || '#9333EA';
};

export default function QuickAddCards({
  patterns,
  dayRecords = [],
  selected,
  onToggle,
  onAddOne,
  busy = false,
}: QuickAddCardsProps) {
  // 选中日期里已经记过的模板（同公司/班次/工时）
  const recordedMap = new Map<string, number>();
  dayRecords.forEach((r: any) => {
    const k = recordKey(r);
    recordedMap.set(k, (recordedMap.get(k) || 0) + 1);
  });

  if (patterns.length === 0) {
    return (
      <div className="mt-3 rounded-xl border border-dashed border-gray-200 bg-gray-50/60 px-4 py-6 text-center">
        <p className="text-sm text-gray-500">还没有可用的工作模板</p>
        <p className="mt-1 text-[11px] leading-relaxed text-gray-400">
          先到「新类型」手动记一笔，之后同样的工作会出现在这里，点一下就入账
        </p>
      </div>
    );
  }

  const selectMode = selected.size > 0;

  return (
    <div>
      <div className="mb-1.5 mt-3 flex items-center gap-1.5">
        <div className="flex h-5 w-5 items-center justify-center rounded-md bg-gradient-to-br from-blue-500 to-purple-500">
          <svg className="h-3 w-3 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.5}>
            <path strokeLinecap="round" strokeLinejoin="round" d="M4 6h16M4 12h16M4 18h7" />
          </svg>
        </div>
        <h3 className="text-xs font-bold text-gray-800">常用工作</h3>
        <span className="truncate text-[10px] text-gray-400">
          {selectMode ? '点卡片继续勾选' : '点一下直接入账'}
        </span>
      </div>

      <div className="flex flex-wrap gap-1.5">
        {patterns.map((p) => {
          const key = patternKey(p);
          const color = companyColor(p.company);
          const isSelected = selected.has(key);
          const recorded = recordedMap.get(key) || 0;
          return (
            <div
              key={key}
              role="button"
              tabIndex={0}
              aria-pressed={isSelected}
              onClick={() => (selectMode ? onToggle(key) : onAddOne(p))}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.preventDefault();
                  if (selectMode) onToggle(key);
                  else onAddOne(p);
                }
              }}
              className={`group relative min-h-[48px] w-[calc(33.333%-4px)] cursor-pointer select-none rounded-lg border py-1.5 pl-1.5 pr-7 text-left transition-all active:scale-[0.97] ${
                busy ? 'pointer-events-none opacity-60' : ''
              }`}
              style={{
                backgroundColor: isSelected ? color + '1f' : color + '0d',
                borderColor: isSelected ? color : color + '30',
                boxShadow: isSelected ? `0 0 0 1px ${color}55` : undefined,
              }}
            >
              <button
                type="button"
                aria-label={isSelected ? `取消选择 ${p.company}` : `选择 ${p.company} 批量添加`}
                onClick={(e) => {
                  e.stopPropagation();
                  onToggle(key);
                }}
                className="absolute right-0 top-0 z-10 flex h-9 w-9 items-start justify-end p-1.5"
              >
                <span
                  className="flex h-[22px] w-[22px] items-center justify-center rounded-md border-2 transition-colors"
                  style={{
                    borderColor: isSelected ? color : color + '66',
                    backgroundColor: isSelected ? color : '#ffffff',
                  }}
                >
                  {isSelected && (
                    <svg className="h-4 w-4 text-white" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={4}>
                      <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                    </svg>
                  )}
                </span>
              </button>

              <div className="flex items-center gap-1">
                <span className="h-1.5 w-1.5 flex-shrink-0 rounded-sm" style={{ backgroundColor: color }} />
                <span className="truncate text-[11px] font-bold text-gray-800">{p.company}</span>
              </div>
              <p className="mt-0.5 truncate text-[9px] text-gray-400">
                {p.shift} · ${p.amount.toFixed(0)}
                {recorded > 0 && <span className="ml-1 text-amber-600">· 已记</span>}
              </p>
            </div>
          );
        })}
      </div>
    </div>
  );
}
