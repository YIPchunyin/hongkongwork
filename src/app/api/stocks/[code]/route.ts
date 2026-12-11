import { NextRequest, NextResponse } from 'next/server';
import { requireAuth } from '@/lib/apiAuth';
import { buildStockDetail } from '@/lib/stockDetail';

export const dynamic = 'force-dynamic';

/** 股票详情：行情 + 公司信息 + 估值 + 分析师预期 + 技术面 + 因子评分 + 建议 */
export async function GET(
  request: NextRequest,
  { params }: { params: Promise<{ code: string }> }
) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  try {
    const { code } = await params;
    if (!/^\d{4,5}$/.test(code)) {
      return NextResponse.json({ success: false, error: '股票代码不正确' }, { status: 400 });
    }

    const detail = await buildStockDetail(code);
    return NextResponse.json({ success: true, data: detail });
  } catch (error) {
    console.error('获取股票详情失败:', error);
    return NextResponse.json(
      { success: false, error: '获取股票详情失败：' + (error instanceof Error ? error.message : '未知错误') },
      { status: 502 }
    );
  }
}
