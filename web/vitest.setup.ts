import { vi } from 'vitest'

// 兜底：任何没有显式打桩的 fetch 都视为越界，直接让测试失败。
vi.stubGlobal(
  'fetch',
  vi.fn(() => {
    throw new Error('测试中禁止真实 HTTP 请求：请注入 fake api，或在 client 测试里局部 stub fetch')
  })
)
