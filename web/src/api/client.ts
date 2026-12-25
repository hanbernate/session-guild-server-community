export const CSRF_HEADER = 'X-Guild-Web-Request'
export const CSRF_VALUE = '1'
export const DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"

export type Bom = Record<string, unknown>

export interface WorkspaceView {
  id?: string | null
  title?: string | null
  description?: string | null
  descriptionUpdatedAt?: string | null
}

export interface NodeView {
  id?: string | null
  name?: string | null
  description?: string | null
  groups?: string[] | null
  workspaces?: WorkspaceView[] | null
  enabled?: boolean | null
  origin?: boolean | null
  worker?: boolean | null
  available?: boolean | null
  reported?: boolean | null
  publicKeyFingerprint?: string | null
  profileUpdatedAt?: string | null
}

export interface NodeFlags {
  enabled?: boolean
  origin?: boolean
  worker?: boolean
}

interface Envelope<T> {
  code?: string
  error?: string | null
  data?: T
}

/** 页面依赖的接口集合；组件测试可注入 fake 实现。 */
export interface AdminApi {
  login(password: string): Promise<void>
  logout(): Promise<void>
  queryNodes(bom: Bom): Promise<NodeView[]>
  registerNode(nodeId: string, publicKey: string): Promise<NodeView>
  rotatePublicKey(nodeId: string, publicKey: string): Promise<NodeView>
  updateNode(nodeId: string, patch: NodeFlags): Promise<NodeView>
}

export const adminApi: AdminApi = {
  login,
  logout,
  queryNodes,
  registerNode,
  rotatePublicKey,
  updateNode
}

/** 节点列表组件的 BOM：注册表元数据 + 嵌套工作区。服务端没有默认 BOM。 */
export function nodeListBom(): Bom {
  return {
    nodes: {
      id: '',
      name: '',
      description: '',
      groups: '',
      enabled: '',
      origin: '',
      worker: '',
      available: '',
      reported: '',
      publicKeyFingerprint: '',
      profileUpdatedAt: DATE_PATTERN,
      workspaces: {
        id: '',
        title: '',
        description: '',
        descriptionUpdatedAt: DATE_PATTERN
      }
    }
  }
}

/** 工作区详情组件自行组装的较窄 BOM。 */
export function workspaceDetailBom(): Bom {
  return {
    nodes: {
      id: '',
      name: '',
      workspaces: {
        id: '',
        title: '',
        description: '',
        descriptionUpdatedAt: DATE_PATTERN
      }
    }
  }
}

export function login(password: string): Promise<void> {
  return post<void>('/api/web/login', { password })
}

export function logout(): Promise<void> {
  return post<void>('/api/web/logout')
}

export async function queryNodes(bom: Bom): Promise<NodeView[]> {
  const payload = await post<Envelope<{ nodes: NodeView[] }>>('/api/web/nodes/query', { bom })
  return payload?.data?.nodes ?? []
}

export async function registerNode(nodeId: string, publicKey: string): Promise<NodeView> {
  const payload = await post<Envelope<NodeView>>('/api/web/nodes', { nodeId, publicKey })
  return requireData(payload)
}

export async function rotatePublicKey(nodeId: string, publicKey: string): Promise<NodeView> {
  const payload = await request<Envelope<NodeView>>(
    `/api/web/nodes/${encodeURIComponent(nodeId)}/public-key`,
    { method: 'PUT', body: JSON.stringify({ publicKey }) }
  )
  return requireData(payload)
}

export async function updateNode(nodeId: string, patch: NodeFlags): Promise<NodeView> {
  const payload = await request<Envelope<NodeView>>(
    `/api/web/nodes/${encodeURIComponent(nodeId)}`,
    { method: 'PATCH', body: JSON.stringify(patch) }
  )
  return requireData(payload)
}

function post<T>(path: string, body?: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  })
}

async function request<T>(path: string, init: RequestInit): Promise<T> {
  const headers: Record<string, string> = {
    [CSRF_HEADER]: CSRF_VALUE,
    ...(init.headers as Record<string, string> | undefined)
  }
  if (init.body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  let response: Response
  try {
    response = await fetch(path, {
      ...init,
      headers,
      credentials: 'same-origin'
    })
  } catch (failure) {
    throw new Error('网络请求失败: ' + (failure instanceof Error ? failure.message : String(failure)))
  }
  const text = await response.text()
  let payload: unknown = null
  if (text) {
    try {
      payload = JSON.parse(text)
    } catch {
      payload = null
    }
  }
  if (!response.ok) {
    const detail = payload && typeof payload === 'object' && 'error' in payload
      ? String((payload as { error: unknown }).error)
      : payload && typeof payload === 'object' && 'code' in payload
        ? String((payload as { code: unknown }).code)
        : ''
    throw new Error((detail ? detail + ' ' : '') + `HTTP ${response.status}`)
  }
  return payload as T
}

function requireData<T>(payload: Envelope<T> | null): T {
  if (!payload || payload.data === undefined) {
    throw new Error('响应缺少 data')
  }
  return payload.data
}
