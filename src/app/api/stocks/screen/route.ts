import { NextRequest, NextResponse } from 'next/server';
import { requireAuth } from '@/lib/apiAuth';
import { getScreen, invalidateScreenCache } from '@/lib/screenCache';

export const dynamic = 'force-dynamic';
// 首次计算要拉候选池 + 60 只股票的 K 线和财务
export const maxDuration = 60;

export async function GET(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  const limit = Math.min(200, Math.max(20, parseInt(request.nextUrl.searchParams.get('limit') || '100') || 100));
  const force = request.nextUrl.searchParams.get('refresh') === '1';

  try {
    if (force) invalidateScreenCache();
    const data = await getScreen(limit);
    return NextResponse.json({ success: true, data });
  } catch (error) {
    console.error('选股失败:', error);
    return NextResponse.json(
      { success: false, error: '选股数据获取失败：' + (error instanceof Error ? error.message : '未知错误') },
      { status: 502 }
    );
  }
}
