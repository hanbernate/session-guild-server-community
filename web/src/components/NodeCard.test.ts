import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import NodeCard from './NodeCard.vue'

describe('NodeCard', () => {
  it('渲染节点元数据、组、flags 与工作区按钮', () => {
    const wrapper = mount(NodeCard, {
      props: {
        node: {
          id: 'winbox',
          name: 'Render box',
          description: 'GPU node',
          groups: ['render-team'],
          enabled: true,
          origin: false,
          worker: true,
          available: true,
          reported: true,
          publicKeyFingerprint: 'fp-123',
          profileUpdatedAt: '2026-12-25T00:00:00Z',
          workspaces: [{ id: 'ws-1', title: 'Pipeline' }]
        }
      }
    })
    const text = wrapper.text()
    expect(text).toContain('Render box')
    expect(text).toContain('winbox')
    expect(text).toContain('render-team')
    expect(text).toContain('fp-123')
    expect(text).toContain('工作区 (1)')
    expect(wrapper.find('.status-pill.yes').exists()).toBe(true)
  })

  it('切换 checkbox 发出 toggle-flag 事件', async () => {
    const wrapper = mount(NodeCard, {
      props: { node: { id: 'winbox', enabled: true } }
    })
    await wrapper.find('input[aria-label="winbox enabled"]').setValue(false)
    expect(wrapper.emitted('toggle-flag')).toEqual([
      [{ nodeId: 'winbox', field: 'enabled', value: false }]
    ])
  })
})
