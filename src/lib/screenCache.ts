import { runScreen, type ScreenResult } from './stockScreen';

// 选股结果共享缓存：/screen 页面与股票详情页共用，避免重复跑 100 只股票的数据拉取
let cache: { t: number; data: ScreenResult } | null = null;
const TTL_MS = 15 * 60 * 1000;

export async function getScreen(limit = 100): Promise<ScreenResult> {
  if (cache && Date.now() - cache.t < TTL_MS) {
    return cache.data;
  }
  try {
    const data = await runScreen(limit);
    cache = { t: Date.now(), data };
    return data;
  } catch (error) {
    // 刷新失败时，宁可给上次的结果，也不要整页报错
    if (cache) {
      console.error('选股刷新失败，返回上次结果：', error);
      return cache.data;
    }
    throw error;
  }
}

export function invalidateScreenCache(): void {
  cache = null;
}
