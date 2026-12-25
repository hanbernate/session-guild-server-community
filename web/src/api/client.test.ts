import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  CSRF_HEADER,
  DATE_PATTERN,
  adminApi,
  nodeListBom,
  workspaceDetailBom
} from './client'

const setupFetch = globalThis.fetch

afterEach(() => {
  globalThis.fetch = setupFetch
  vi.restoreAllMocks()
})

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(body === undefined ? '' : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' }
  })
}

function stubFetch(response: Response) {
  const mock = vi.fn().mockResolvedValue(response)
  globalThis.fetch = mock as unknown as typeof fetch
  return mock
}

describe('BOM composition', () => {
  it('节点列表 BOM 选择全部注册表字段与嵌套工作区', () => {
    const bom = nodeListBom() as { nodes: Record<string, unknown> }
    for (const key of ['id', 'name', 'description', 'groups', 'enabled', 'origin', 'worker',
      'available', 'reported', 'publicKeyFingerprint', 'profileUpdatedAt', 'workspaces']) {
      expect(key in bom.nodes).toBe(true)
    }
    expect(bom.nodes.profileUpdatedAt).toBe(DATE_PATTERN)
    expect((bom.nodes.workspaces as Record<string, unknown>).descriptionUpdatedAt).toBe(DATE_PATTERN)
  })

  it('工作区详情组件使用独立且较窄的 BOM', () => {
    const bom = workspaceDetailBom() as { nodes: Record<string, unknown> }
    expect(Object.keys(bom.nodes)).toEqual(['id', 'name', 'workspaces'])
  })
})

describe('adminApi', () => {
  it('所有请求带 CSRF 头与同源 cookie 凭据', async () => {
    const fetchMock = stubFetch(jsonResponse({ code: '', data: { nodes: [] } }))
    await adminApi.queryNodes(nodeListBom())

    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('/api/web/nodes/query')
    expect(init.credentials).toBe('same-origin')
    expect((init.headers as Record<string, string>)[CSRF_HEADER]).toBe('1')
    expect(init.body).toBe(JSON.stringify({ bom: nodeListBom() }))
  })

  it('登录使用 POST 且后端错误文案传入 Error', async () => {
    stubFetch(jsonResponse({ code: 'unauthorized', error: 'invalid token' }, 401))
    await expect(adminApi.login('bad')).rejects.toThrow('invalid token HTTP 401')
  })

  it('flags 更新与公钥轮换使用 PATCH/PUT 到对应路径', async () => {
    const fetchMock = stubFetch(jsonResponse({ code: '', data: { id: 'winbox' } }))
    fetchMock.mockResolvedValueOnce(jsonResponse({ code: '', data: { id: 'winbox' } }))
    await adminApi.updateNode('winbox', { enabled: false })
    await adminApi.rotatePublicKey('winbox', 'spki')

    expect(fetchMock.mock.calls.map(call => (call[1] as RequestInit).method)).toEqual(['PATCH', 'PUT'])
    expect(fetchMock.mock.calls.map(call => call[0])).toEqual([
      '/api/web/nodes/winbox',
      '/api/web/nodes/winbox/public-key'
    ])
  })
})
