import type { Bom } from '../api/client'

const DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"

/** 每个组件声明自己需要的字段；由页面合并成单次 BOM 查询。 */
const nodeIdentityFields: Record<string, unknown> = { id: '', name: '' }
const nodeDescriptionFields: Record<string, unknown> = { description: '', groups: '' }
const nodeFlagFields: Record<string, unknown> = {
  enabled: '',
  origin: '',
  worker: '',
  available: '',
  reported: ''
}
const nodeRegistryFields: Record<string, unknown> = {
  publicKeyFingerprint: '',
  profileUpdatedAt: DATE_PATTERN
}
const workspacePanelFields: Record<string, unknown> = {
  workspaces: {
    id: '',
    title: '',
    description: '',
    descriptionUpdatedAt: DATE_PATTERN
  }
}

function mergeInto(target: Record<string, unknown>, source: Record<string, unknown>): void {
  for (const [key, value] of Object.entries(source)) {
    const existing = target[key]
    if (existing && value && typeof existing === 'object' && typeof value === 'object'
      && !Array.isArray(existing) && !Array.isArray(value)) {
      mergeInto(existing as Record<string, unknown>, value as Record<string, unknown>)
    } else {
      target[key] = value
    }
  }
}

/** 合并各组件声明的字段，形成一次 /api/web/nodes/query 请求使用的 BOM。 */
export function mergedNodeBom(): Bom {
  const nodes: Record<string, unknown> = {}
  for (const fields of [
    nodeIdentityFields,
    nodeDescriptionFields,
    nodeFlagFields,
    nodeRegistryFields,
    workspacePanelFields
  ]) {
    mergeInto(nodes, fields)
  }
  return { nodes }
}
