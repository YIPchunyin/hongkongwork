import { NextRequest, NextResponse } from 'next/server';
import { requireAuth } from '@/lib/apiAuth';
import { searchStocks } from '@/lib/stockQuote';

export const dynamic = 'force-dynamic';

/** 搜索港股（代码或名称） */
export async function GET(request: NextRequest) {
  const auth = requireAuth(request);
  if (!auth.ok) return auth.response;

  const q = (new URL(request.url).searchParams.get('q') || '').trim();
  if (!q) return NextResponse.json({ success: true, data: { items: [] } });

  try {
    const items = await searchStocks(q);
    return NextResponse.json({ success: true, data: { items } });
  } catch (error) {
    console.error('搜索股票失败:', error);
    return NextResponse.json({ success: false, error: '搜索失败' }, { status: 502 });
  }
}
