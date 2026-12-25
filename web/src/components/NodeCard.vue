<script setup lang="ts">
import type { NodeView } from '../api/client'

const props = defineProps<{ node: NodeView }>()
const emit = defineEmits<{
  (event: 'toggle-flag', payload: { nodeId: string; field: 'enabled' | 'origin' | 'worker'; value: boolean }): void
  (event: 'show-workspaces', payload: { nodeId: string; name: string }): void
}>()

function toneFor(id: string | null | undefined): string {
  let hash = 0
  for (const ch of String(id ?? '')) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0
  return 'tone-' + (hash % 4)
}

function onFlag(field: 'enabled' | 'origin' | 'worker', event: Event): void {
  const target = event.target as HTMLInputElement
  emit('toggle-flag', {
    nodeId: String(props.node.id ?? ''),
    field,
    value: target.checked
  })
}
</script>

<template>
  <article class="node-card" :class="toneFor(node.id)">
    <div class="node-card__art">
      <div class="node-card__badges">
        <span class="skew-tag" :class="node.available ? 'tag-lime' : 'tag-off'">
          {{ node.available ? 'ONLINE' : 'STANDBY' }}
        </span>
        <span v-if="node.worker" class="skew-tag tag-orange">WORKER</span>
        <span v-if="node.origin" class="skew-tag tag-blue">ORIGIN</span>
      </div>
      <div class="node-card__clock">◷ {{ node.profileUpdatedAt || 'NO REPORT' }}</div>
      <div class="node-card__monogram" aria-hidden="true">G//</div>
    </div>

    <div class="node-card__body">
      <div class="node-card__avatar" aria-hidden="true">⬡</div>
      <div class="node-card__name">{{ node.name || node.id }}</div>
      <div class="node-card__id">{{ node.id }}</div>
      <div class="node-card__desc">{{ node.description || '—' }}</div>

      <div class="group-tags">
        <span v-for="group in node.groups || []" :key="group" class="group-chip">{{ group }}</span>
      </div>

      <div class="flag-row">
        <label class="flag-chip" :class="{ on: node.enabled }">
          <input type="checkbox" :checked="Boolean(node.enabled)"
            :aria-label="(node.id || '') + ' enabled'" @change="onFlag('enabled', $event)" />
          enabled
        </label>
        <label class="flag-chip" :class="{ on: node.origin }">
          <input type="checkbox" :checked="Boolean(node.origin)"
            :aria-label="(node.id || '') + ' origin'" @change="onFlag('origin', $event)" />
          origin
        </label>
        <label class="flag-chip" :class="{ on: node.worker }">
          <input type="checkbox" :checked="Boolean(node.worker)"
            :aria-label="(node.id || '') + ' worker'" @change="onFlag('worker', $event)" />
          worker
        </label>
        <span class="status-pill" :class="node.available ? 'yes' : 'no'">
          AVAIL {{ node.available ? 'ON' : 'OFF' }}
        </span>
        <span class="status-pill" :class="node.reported ? 'yes' : 'no'">
          REPORT {{ node.reported ? 'YES' : 'NO' }}
        </span>
      </div>

      <div class="energy">
        <span :style="{ width: Math.round(([node.enabled, node.origin, node.worker].filter(Boolean).length / 3) * 100) + '%' }"></span>
      </div>

      <div class="meta-row"><span class="key">FINGERPRINT</span><code>{{ node.publicKeyFingerprint || '—' }}</code></div>
      <div class="meta-row"><span class="key">UPDATED</span><code>{{ node.profileUpdatedAt || '—' }}</code></div>

      <button type="button" class="btn btn-lime btn-mini"
        @click="emit('show-workspaces', { nodeId: String(node.id ?? ''), name: String(node.name || node.id) })">
        工作区 ({{ (node.workspaces || []).length }}) →
      </button>
    </div>
  </article>
</template>
