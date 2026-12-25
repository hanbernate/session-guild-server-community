/* Guild Server community admin console - plain static JS, no dependencies. */
(() => {
  'use strict';

  const CSRF_HEADER = 'X-Guild-Web-Request';
  const CSRF_VALUE = '1';
  const DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX";

  const banner = document.getElementById('banner');
  const loginView = document.getElementById('login-view');
  const adminView = document.getElementById('admin-view');
  const loginForm = document.getElementById('login-form');
  const logoutBtn = document.getElementById('logout-btn');
  const refreshBtn = document.getElementById('refresh-btn');
  const nodesBody = document.getElementById('nodes-body');
  const registerForm = document.getElementById('register-form');
  const rotateForm = document.getElementById('rotate-form');
  const workspacePanel = document.getElementById('workspace-panel');
  const workspaceTitle = document.getElementById('workspace-title');
  const workspaceContent = document.getElementById('workspace-content');
  const workspaceClose = document.getElementById('workspace-close');

  // Each component composes its own BOM; the server has no default BOM.
  const Boms = {
    nodeList() {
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
      };
    },
    workspaces() {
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
      };
    }
  };

  function showMessage(text, ok = false) {
    banner.textContent = text;
    banner.classList.toggle('ok', ok);
    banner.hidden = !text;
  }

  function clearMessage() {
    showMessage('');
  }

  async function api(path, options = {}) {
    const headers = Object.assign({ [CSRF_HEADER]: CSRF_VALUE }, options.headers || {});
    let body = options.body;
    if (body !== undefined && typeof body !== 'string') {
      headers['Content-Type'] = 'application/json';
      body = JSON.stringify(body);
    }
    let response;
    try {
      response = await fetch(path, Object.assign({}, options, {
        headers,
        body,
        credentials: 'same-origin'
      }));
    } catch (networkError) {
      throw new Error('网络请求失败: ' + networkError.message);
    }
    let payload = null;
    const text = await response.text();
    if (text) {
      try {
        payload = JSON.parse(text);
      } catch (_ignored) {
        payload = null;
      }
    }
    if (!response.ok) {
      if (response.status === 401 && path !== '/api/web/login') {
        enterLoginView();
      }
      const detail = payload && (payload.error || payload.code);
      throw new Error((detail ? detail + ' ' : '') + 'HTTP ' + response.status);
    }
    return payload;
  }

  function queryNodes(bom) {
    return api('/api/web/nodes/query', {
      method: 'POST',
      body: { bom }
    }).then(payload => (payload && payload.data && payload.data.nodes) || []);
  }

  function enterLoginView() {
    loginView.hidden = false;
    adminView.hidden = true;
    workspacePanel.hidden = true;
    document.getElementById('password').value = '';
  }

  function enterAdminView(nodes) {
    loginView.hidden = true;
    adminView.hidden = false;
    if (nodes) {
      renderNodes(nodes);
    } else {
      refreshNodes();
    }
  }

  function cell(text) {
    const td = document.createElement('td');
    td.textContent = text === null || text === undefined ? '' : String(text);
    return td;
  }

  function flagCell(node, field, label) {
    const td = document.createElement('td');
    const wrapper = document.createElement('label');
    wrapper.className = 'flag';
    const input = document.createElement('input');
    input.type = 'checkbox';
    input.checked = Boolean(node[field]);
    input.disabled = node.id === undefined || node.id === null;
    input.setAttribute('aria-label', node.id + ' ' + label);
    input.addEventListener('change', () => toggleFlag(node.id, field, input.checked));
    wrapper.appendChild(input);
    wrapper.appendChild(document.createTextNode(node[field] ? '✓' : '—'));
    td.appendChild(wrapper);
    return td;
  }

  function pill(value) {
    const span = document.createElement('span');
    span.className = 'pill ' + (value ? 'yes' : 'no');
    span.textContent = value ? 'yes' : 'no';
    return span;
  }

  function renderNodes(nodes) {
    nodesBody.replaceChildren();
    if (!nodes.length) {
      const row = document.createElement('tr');
      const td = document.createElement('td');
      td.colSpan = 12;
      td.className = 'empty';
      td.textContent = '暂无注册节点。可在下方注册公钥，或使用 POST /guild-remote/v1/node 上报节点快照。';
      row.appendChild(td);
      nodesBody.appendChild(row);
      return;
    }
    for (const node of nodes) {
      const row = document.createElement('tr');
      row.appendChild(cell(node.id));
      row.appendChild(cell(node.name));
      row.appendChild(cell(node.description));
      row.appendChild(cell(Array.isArray(node.groups) ? node.groups.join(', ') : ''));
      row.appendChild(flagCell(node, 'enabled', 'enabled'));
      row.appendChild(flagCell(node, 'origin', 'origin'));
      row.appendChild(flagCell(node, 'worker', 'worker'));
      const available = document.createElement('td');
      available.appendChild(pill(node.available));
      row.appendChild(available);
      const reported = document.createElement('td');
      reported.appendChild(pill(node.reported));
      row.appendChild(reported);
      row.appendChild(cell(node.publicKeyFingerprint));
      row.appendChild(cell(node.profileUpdatedAt));
      const ws = document.createElement('td');
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'ghost mini';
      button.textContent = '工作区 (' + ((node.workspaces || []).length) + ')';
      button.addEventListener('click', () => showWorkspaces(node.id, node.name));
      ws.appendChild(button);
      row.appendChild(ws);
      nodesBody.appendChild(row);
    }
  }

  async function refreshNodes() {
    try {
      const nodes = await queryNodes(Boms.nodeList());
      renderNodes(nodes);
      clearMessage();
    } catch (failure) {
      showMessage('加载节点失败: ' + failure.message);
    }
  }

  async function showWorkspaces(nodeId, nodeName) {
    try {
      // Workspace detail component composes its own narrower BOM.
      const nodes = await queryNodes(Boms.workspaces());
      const node = nodes.find(entry => entry.id === nodeId) || { id: nodeId, workspaces: [] };
      workspaceTitle.textContent = '工作区 · ' + (nodeName || node.id);
      workspaceContent.replaceChildren();
      const list = node.workspaces || [];
      if (!list.length) {
        const empty = document.createElement('p');
        empty.className = 'empty';
        empty.textContent = '该节点未上报工作区。';
        workspaceContent.appendChild(empty);
      } else {
        const table = document.createElement('table');
        table.innerHTML = '<thead><tr><th>id</th><th>title</th><th>description</th>'
          + '<th>descriptionUpdatedAt</th></tr></thead>';
        const body = document.createElement('tbody');
        for (const item of list) {
          const row = document.createElement('tr');
          row.appendChild(cell(item.id));
          row.appendChild(cell(item.title));
          row.appendChild(cell(item.description));
          row.appendChild(cell(item.descriptionUpdatedAt));
          body.appendChild(row);
        }
        table.appendChild(body);
        workspaceContent.appendChild(table);
      }
      workspacePanel.hidden = false;
      clearMessage();
    } catch (failure) {
      showMessage('加载工作区失败: ' + failure.message);
    }
  }

  async function toggleFlag(nodeId, field, value) {
    try {
      await api('/api/web/nodes/' + encodeURIComponent(nodeId), {
        method: 'PATCH',
        body: { [field]: value }
      });
      showMessage('已更新 ' + nodeId + ' 的 ' + field, true);
      await refreshNodes();
    } catch (failure) {
      showMessage('更新失败: ' + failure.message);
      await refreshNodes();
    }
  }

  loginForm.addEventListener('submit', async event => {
    event.preventDefault();
    try {
      await api('/api/web/login', {
        method: 'POST',
        body: { password: document.getElementById('password').value }
      });
      clearMessage();
      enterAdminView();
    } catch (failure) {
      showMessage('登录失败: ' + failure.message);
      enterLoginView();
    }
  });

  logoutBtn.addEventListener('click', async () => {
    try {
      await api('/api/web/logout', { method: 'POST' });
      showMessage('已登出', true);
    } catch (failure) {
      showMessage('登出失败: ' + failure.message);
    }
    enterLoginView();
  });

  refreshBtn.addEventListener('click', refreshNodes);
  workspaceClose.addEventListener('click', () => { workspacePanel.hidden = true; });

  registerForm.addEventListener('submit', async event => {
    event.preventDefault();
    try {
      await api('/api/web/nodes', {
        method: 'POST',
        body: {
          nodeId: document.getElementById('reg-node-id').value.trim(),
          publicKey: document.getElementById('reg-public-key').value.trim()
        }
      });
      registerForm.reset();
      showMessage('节点已注册', true);
      await refreshNodes();
    } catch (failure) {
      showMessage('注册失败: ' + failure.message);
    }
  });

  rotateForm.addEventListener('submit', async event => {
    event.preventDefault();
    const nodeId = document.getElementById('rot-node-id').value.trim();
    try {
      await api('/api/web/nodes/' + encodeURIComponent(nodeId) + '/public-key', {
        method: 'PUT',
        body: { publicKey: document.getElementById('rot-public-key').value.trim() }
      });
      rotateForm.reset();
      showMessage('公钥已轮换', true);
      await refreshNodes();
    } catch (failure) {
      showMessage('轮换失败: ' + failure.message);
    }
  });

  // Check an existing session without prompting for the password.
  queryNodes(Boms.nodeList())
    .then(nodes => enterAdminView(nodes))
    .catch(() => enterLoginView());
})();
