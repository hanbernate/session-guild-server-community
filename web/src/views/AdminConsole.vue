<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import {
  adminApi,
  type AdminApi,
  type NodeFlags,
  type NodeView
} from '../api/client'
import { mergedNodeBom } from '../domain/bom'
import NodeCard from '../components/NodeCard.vue'

const props = defineProps<{ api?: AdminApi }>()
const api = props.api ?? adminApi

type Tab = 'nodes' | 'register' | 'rotate'

const loggedIn = ref(false)
const password = ref('')
const activeTab = ref<Tab>('nodes')
const nodes = ref<NodeView[]>([])
const banner = ref({ text: '', ok: false })
const workspaceVisible = ref(false)
const workspaceTitle = ref('')
const workspaceNode = ref<NodeView | null>(null)
const registerForm = reactive({ nodeId: '', publicKey: '' })
const rotateForm = reactive({ nodeId: '', publicKey: '' })

onMounted(async () => {
  try {
    // 各组件声明的字段在 domain/bom.ts 合并为一次查询。
    nodes.value = await api.queryNodes(mergedNodeBom())
    loggedIn.value = true
  } catch {
    enterLoginView()
  }
})

function showMessage(text: string, ok = false): void {
  banner.value = { text, ok }
}

function clearMessage(): void {
  banner.value = { text: '', ok: false }
}

function enterLoginView(): void {
  loggedIn.value = false
  password.value = ''
  workspaceVisible.value = false
}

function handleFailure(prefix: string, failure: unknown): void {
  const message = failure instanceof Error ? failure.message : String(failure)
  showMessage(prefix + ': ' + message)
  if (message.includes('HTTP 401')) {
    enterLoginView()
  }
}

async function refreshNodes(): Promise<void> {
  try {
    nodes.value = await api.queryNodes(mergedNodeBom())
    clearMessage()
  } catch (failure) {
    handleFailure('加载节点失败', failure)
  }
}

function selectTab(tab: Tab): void {
  activeTab.value = tab
  if (tab === 'nodes') {
    void refreshNodes()
  }
}

async function loginSubmit(): Promise<void> {
  try {
    await api.login(password.value)
    loggedIn.value = true
    password.value = ''
    clearMessage()
    await refreshNodes()
  } catch (failure) {
    handleFailure('登录失败', failure)
    enterLoginView()
  }
}

async function logoutClick(): Promise<void> {
  try {
    await api.logout()
    showMessage('已登出', true)
  } catch (failure) {
    handleFailure('登出失败', failure)
  }
  enterLoginView()
}

async function toggleFlag(payload: { nodeId: string; field: keyof NodeFlags; value: boolean }): Promise<void> {
  try {
    await api.updateNode(payload.nodeId, { [payload.field]: payload.value })
    showMessage('已更新 ' + payload.nodeId + ' 的 ' + payload.field, true)
    await refreshNodes()
  } catch (failure) {
    handleFailure('更新失败', failure)
    await refreshNodes()
  }
}

function showWorkspaces(payload: { nodeId: string; name: string }): void {
  // 工作区字段已包含在合并后的单次查询中，这里只从当前结果中展示。
  workspaceNode.value = nodes.value.find(node => node.id === payload.nodeId)
    ?? { id: payload.nodeId, workspaces: [] }
  workspaceTitle.value = payload.name
  workspaceVisible.value = true
}

async function registerSubmit(): Promise<void> {
  try {
    await api.registerNode(registerForm.nodeId.trim(), registerForm.publicKey.trim())
    registerForm.nodeId = ''
    registerForm.publicKey = ''
    showMessage('节点已注册', true)
    await refreshNodes()
  } catch (failure) {
    handleFailure('注册失败', failure)
  }
}

async function rotateSubmit(): Promise<void> {
  const nodeId = rotateForm.nodeId.trim()
  try {
    await api.rotatePublicKey(nodeId, rotateForm.publicKey.trim())
    rotateForm.nodeId = ''
    rotateForm.publicKey = ''
    showMessage('公钥已轮换', true)
    await refreshNodes()
  } catch (failure) {
    handleFailure('轮换失败', failure)
  }
}
</script>

<template>
  <div class="bg" aria-hidden="true">
    <div class="bg-stripes"></div>
    <div class="bg-dots"></div>
    <div class="bg-ring ring-lime"></div>
    <div class="bg-ring ring-orange"></div>
    <div class="bg-shard shard-a"></div>
    <div class="bg-shard shard-b"></div>
  </div>

  <div v-if="banner.text" id="banner" class="banner" :class="{ ok: banner.ok }" role="status" aria-live="polite">
    {{ banner.text }}
  </div>

  <section v-if="!loggedIn" id="login-view" class="login-shell">
    <form id="login-form" class="card login-card" @submit.prevent="loginSubmit">
      <div class="tag-row">
        <span class="skew-tag tag-lime">ACCESS // 01</span>
        <span class="skew-tag tag-blue">GUILD HUB</span>
      </div>
      <div class="mark-row">
        <span class="login-mark" aria-hidden="true">
          <svg class="link-glyph" viewBox="0 0 48 48">
            <g transform="rotate(-45 24 24)">
              <rect x="5" y="16" width="23" height="16" rx="8" fill="none" stroke="#090a0c" stroke-width="8" />
              <rect x="5" y="16" width="23" height="16" rx="8" fill="none" stroke="#ff5a2b" stroke-width="4" />
              <rect x="20" y="16" width="23" height="16" rx="8" fill="none" stroke="#090a0c" stroke-width="8" />
              <rect x="20" y="16" width="23" height="16" rx="8" fill="none" stroke="#c8f000" stroke-width="4" />
            </g>
          </svg>
        </span>
        <span class="brand-word">GUILD</span>
      </div>
      <h1>Guild · 节点终端</h1>
      <p class="muted">输入 admin-token，接入 Guild 节点目录。</p>
      <label for="password">ADMIN TOKEN</label>
      <input id="password" v-model="password" type="password" autocomplete="current-password" required />
      <button type="submit" class="btn btn-lime btn-block">接入 Guild <span aria-hidden="true">→</span></button>
    </form>
  </section>

  <main v-else id="admin-view" class="shell">
    <header class="topbar">
      <div class="brand">
        <span class="brand-mark" aria-hidden="true">
          <svg class="link-glyph" viewBox="0 0 48 48">
            <g transform="rotate(-45 24 24)">
              <rect x="5" y="16" width="23" height="16" rx="8" fill="none" stroke="#090a0c" stroke-width="8" />
              <rect x="5" y="16" width="23" height="16" rx="8" fill="none" stroke="#ff5a2b" stroke-width="4" />
              <rect x="20" y="16" width="23" height="16" rx="8" fill="none" stroke="#090a0c" stroke-width="8" />
              <rect x="20" y="16" width="23" height="16" rx="8" fill="none" stroke="#c8f000" stroke-width="4" />
            </g>
          </svg>
        </span>
        <div>
          <h1>Guild · 节点目录</h1>
          <p class="muted">GUILD SERVER / COMMUNITY NODE FEED</p>
        </div>
      </div>
      <nav class="tabs" aria-label="控制台视图">
        <button type="button" class="tab" :class="{ active: activeTab === 'nodes' }"
          :aria-current="activeTab === 'nodes' ? 'page' : 'false'" @click="selectTab('nodes')">
          节点目录<span class="new-flag">NEW!</span>
        </button>
        <button type="button" class="tab" :class="{ active: activeTab === 'register' }"
          :aria-current="activeTab === 'register' ? 'page' : 'false'" @click="selectTab('register')">
          注册节点
        </button>
        <button type="button" class="tab" :class="{ active: activeTab === 'rotate' }"
          :aria-current="activeTab === 'rotate' ? 'page' : 'false'" @click="selectTab('rotate')">
          轮换公钥
        </button>
      </nav>
      <button id="logout-btn" type="button" class="btn btn-ghost" @click="logoutClick">登出</button>
    </header>

    <section v-show="activeTab === 'nodes'" id="tab-nodes" class="tab-panel">
      <div class="section-head">
        <div class="headline">
          <span class="skew-tag tag-orange">LIVE FEED</span>
          <h2>节点信号</h2>
        </div>
        <button id="refresh-btn" type="button" class="btn btn-ghost" @click="refreshNodes">刷新列表</button>
      </div>
      <div id="nodes-grid" class="nodes-grid">
        <div v-if="!nodes.length" class="empty-state">
          暂无注册节点。切到「注册节点」登记公钥，或由节点调用 POST /guild-remote/v1/node 上报快照。
        </div>
        <NodeCard v-for="node in nodes" :key="node.id || ''" :node="node"
          @toggle-flag="toggleFlag" @show-workspaces="showWorkspaces" />
      </div>
    </section>

    <section v-if="workspaceVisible" id="workspace-panel" class="card panel-contrast">
      <div class="section-head">
        <div class="headline">
          <span class="skew-tag tag-blue">WORKSPACES</span>
          <h2 id="workspace-title">{{ workspaceTitle }}</h2>
        </div>
        <button id="workspace-close" type="button" class="btn btn-ghost" @click="workspaceVisible = false">关闭</button>
      </div>
      <div v-if="!(workspaceNode?.workspaces || []).length" class="empty-state">该节点未上报工作区。</div>
      <div v-else id="workspace-content" class="ws-grid">
        <div v-for="ws in workspaceNode?.workspaces || []" :key="ws.id || ''" class="ws-card">
          <div class="ws-id">ID // {{ ws.id }}</div>
          <div class="ws-title">{{ ws.title || '(未命名)' }}</div>
          <div class="ws-meta">{{ ws.description || '' }}</div>
          <div class="ws-meta">UPDATED: {{ ws.descriptionUpdatedAt || '—' }}</div>
        </div>
      </div>
    </section>

    <section v-show="activeTab === 'register'" id="tab-register" class="tab-panel">
      <div class="card form-card">
        <div class="tag-row">
          <span class="skew-tag tag-lime">NEW NODE</span>
          <span class="skew-tag tag-dark">REGISTRY</span>
        </div>
        <h2>注册节点</h2>
        <p class="muted">用节点 id 与 base64url SPKI 公钥登记受信节点。</p>
        <form id="register-form" @submit.prevent="registerSubmit">
          <label for="reg-node-id">NODE ID</label>
          <input id="reg-node-id" v-model="registerForm.nodeId" required placeholder="winbox" />
          <label for="reg-public-key">PUBLIC KEY / SPKI</label>
          <textarea id="reg-public-key" v-model="registerForm.publicKey" rows="3" required
            placeholder="base64url SPKI DER"></textarea>
          <button type="submit" class="btn btn-lime">登记入网 <span aria-hidden="true">→</span></button>
        </form>
      </div>
    </section>

    <section v-show="activeTab === 'rotate'" id="tab-rotate" class="tab-panel">
      <div class="card form-card">
        <div class="tag-row">
          <span class="skew-tag tag-purple">KEY ROTATION</span>
          <span class="skew-tag tag-dark">AUTH RELOAD</span>
        </div>
        <h2>轮换公钥</h2>
        <p class="muted">替换现有节点的受信公钥，成功后认证快照立即重载。</p>
        <form id="rotate-form" @submit.prevent="rotateSubmit">
          <label for="rot-node-id">NODE ID</label>
          <input id="rot-node-id" v-model="rotateForm.nodeId" required placeholder="winbox" />
          <label for="rot-public-key">NEW PUBLIC KEY / SPKI</label>
          <textarea id="rot-public-key" v-model="rotateForm.publicKey" rows="3" required
            placeholder="base64url SPKI DER"></textarea>
          <button type="submit" class="btn btn-cyan">执行轮换 <span aria-hidden="true">→</span></button>
        </form>
      </div>
    </section>
  </main>
</template>
