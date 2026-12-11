import { NextRequest, NextResponse } from 'next/server';
import { requireAuth } from '@/lib/apiAuth';
import { runScreen, type ScreenResult } from '@/lib/stockScreen';

export const dynamic = 'force-dynamic';

// 内存缓存：选股要拉上百只股票的行情/财务/K线，首次约 10-20 秒
let cache: { t: number; data: ScreenResult } | null = null;
const TTL_MS = 15 * 60 * 1000;

export async function GET(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  const limit = Math.min(200, Math.max(20, parseInt(request.nextUrl.searchParams.get('limit') || '100') || 100));

  try {
    if (cache && Date.now() - cache.t < TTL_MS) {
      return NextResponse.json({
        success: true,
        cached: true,
        data: cache.data,
      });
    }

    const data = await runScreen(limit);
    cache = { t: Date.now(), data };

    return NextResponse.json({ success: true, cached: false, data });
  } catch (error) {
    console.error('选股失败:', error);
    // 有旧缓存就先用旧的
    if (cache) {
      return NextResponse.json({
        success: true,
        cached: true,
        stale: true,
        data: cache.data,
      });
    }
    return NextResponse.json(
      { success: false, error: '选股数据获取失败：' + (error instanceof Error ? error.message : '未知错误') },
      { status: 502 }
    );
  }
}
