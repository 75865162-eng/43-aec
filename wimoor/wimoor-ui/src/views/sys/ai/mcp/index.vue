<template>
  <div class="ai-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <span class="title">MCP 服务配置</span>
            <span class="subtitle">Lili MCP 服务端点状态与已注册工具（只读能力，服务端代理 ERP 登录态）</span>
          </div>
          <el-button :loading="loading" @click="load">刷新</el-button>
        </div>
      </template>

      <el-alert type="info" :closable="false" show-icon class="tip">
        本页展示 ERP 对外提供的 MCP 服务运行状态。工具调用由服务端使用系统调度账号代理完成，调用方无需也无法拿到 ERP 登录态；所有 ERP 工具均为只读（readOnlyHint=true）。
      </el-alert>

      <div class="stats" v-if="health">
        <el-statistic title="服务状态" :value="health.status || '—'" />
        <el-statistic title="工具数" :value="health.tools ?? 0" />
        <el-statistic title="技能数" :value="health.skills ?? 0" />
        <el-statistic title="工作流数" :value="health.workflows ?? 0" />
        <el-statistic title="Lili 版本" :value="health.liliVersion || '—'" />
      </div>

      <el-descriptions :column="2" border class="desc" size="small">
        <el-descriptions-item label="服务模块">{{ health?.module || '—' }}</el-descriptions-item>
        <el-descriptions-item label="MCP 端点">
          <code>{{ endpoint }}</code>
          <el-button link type="primary" size="small" @click="copy(endpoint)">复制</el-button>
        </el-descriptions-item>
        <el-descriptions-item label="范围">{{ info.scope || '—' }}</el-descriptions-item>
        <el-descriptions-item label="来源">{{ info.source || '—' }}</el-descriptions-item>
        <el-descriptions-item label="协议版本">{{ probe.protocolVersion || '—' }}</el-descriptions-item>
        <el-descriptions-item label="服务标识">{{ probe.serverName || '—' }} {{ probe.serverVersion || '' }}</el-descriptions-item>
      </el-descriptions>

      <div class="actions">
        <el-button type="primary" :loading="probing" @click="testConnection">测试连接</el-button>
        <span class="hint">仅发送 MCP initialize，不执行任何业务工具调用</span>
      </div>
      <el-alert v-if="probeResult" :type="probeResult.ok ? 'success' : 'error'" :closable="false" show-icon class="result">
        <template #title>{{ probeResult.ok ? '连接正常' : '连接失败' }}</template>
        <div class="result-text">{{ probeResult.message }}</div>
        <div v-if="probeResult.instructions" class="result-text instructions">{{ probeResult.instructions }}</div>
      </el-alert>
    </el-card>

    <el-card shadow="never" class="tools-card">
      <template #header>
        <div class="card-header">
          <div>
            <span class="title">市场数据源 MCP</span>
            <span class="subtitle">卖家精灵 / 西柚：配置密钥后可测试连接并查看远程只读工具目录</span>
          </div>
          <el-button :loading="marketLoading" @click="loadAllMarket">刷新</el-button>
        </div>
      </template>
      <el-tabs v-model="marketTab">
        <el-tab-pane v-for="p in marketProviders" :key="p.key" :label="p.label" :name="p.key">
          <el-alert type="info" :closable="false" show-icon class="tip">
            {{ p.tip }}
          </el-alert>
          <el-form :model="market[p.key]" label-width="120px" class="form" v-loading="marketLoading">
            <el-form-item label="配置状态">
              <el-tag :type="market[p.key].configured ? 'success' : 'warning'" size="small">
                {{ market[p.key].configured ? '已配置，可调用' : '未配置' }}
              </el-tag>
              <span class="hint" v-if="market[p.key].hasApiKey">（密钥已保存）</span>
            </el-form-item>
            <el-form-item label="启用">
              <el-switch v-model="market[p.key].enabled" />
            </el-form-item>
            <el-form-item label="MCP 端点">
              <el-input v-model="market[p.key].serverUrl" :placeholder="p.defaultUrl" clearable />
              <div class="hint">跟随官网配置：{{ p.tip }}</div>
            </el-form-item>
            <el-form-item :label="p.keyLabel">
              <el-input v-model="market[p.key].apiKey" type="password" show-password clearable
                :placeholder="p.keyPlaceholder" style="width:420px" />
            </el-form-item>
            <el-form-item label="默认站点">
              <el-input v-model="market[p.key].marketplace" placeholder="US" style="width:160px" />
            </el-form-item>
            <el-form-item label="超时(秒)">
              <el-input-number v-model="market[p.key].timeoutSeconds" :min="5" :max="180" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="marketSaving[p.key]" @click="saveMarket(p.key)">保存配置</el-button>
              <el-button :loading="marketTesting[p.key]" @click="testMarket(p.key)">测试连接</el-button>
              <el-button :loading="marketToolsLoading[p.key]" @click="loadMarketTools(p.key)">查看工具目录</el-button>
            </el-form-item>
          </el-form>
          <el-alert v-if="marketResult[p.key]" :type="marketResult[p.key].ok ? 'success' : 'error'" :closable="false" show-icon class="result">
            <template #title>{{ marketResult[p.key].ok ? '成功' : '失败' }}</template>
            <div class="result-text">{{ marketResult[p.key].message }}</div>
          </el-alert>
          <el-table v-if="marketToolList[p.key]?.length" :data="marketToolList[p.key]" stripe size="small" max-height="360" class="market-tools">
            <el-table-column prop="name" label="工具名" min-width="240" />
            <el-table-column label="只读" width="80">
              <template #default="{ row }">
                <el-tag :type="row.readOnlyHint ? 'success' : 'warning'" size="small">{{ row.readOnlyHint ? '是' : '否' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="description" label="说明" min-width="360" show-overflow-tooltip />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-card shadow="never" class="tools-card">
      <template #header>
        <div class="card-header">
          <div>
            <span class="title">已注册 MCP 工具</span>
            <span class="subtitle">来自 runtime-registry，共 {{ tools.length }} 个</span>
          </div>
          <el-input v-model="keyword" placeholder="搜索工具名/说明" clearable class="search" />
        </div>
      </template>
      <el-table :data="filteredTools" v-loading="loading" stripe size="small" max-height="560">
        <el-table-column prop="name" label="工具名" min-width="240" />
        <el-table-column prop="provider" label="提供方" width="120" />
        <el-table-column prop="permission" label="权限" width="90">
          <template #default="{ row }">
            <el-tag :type="row.permission === 'read' ? 'success' : 'info'" size="small">{{ row.permission || '—' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="只读" width="80">
          <template #default="{ row }">
            <el-tag :type="row.annotations?.readOnlyHint ? 'success' : 'warning'" size="small">
              {{ row.annotations?.readOnlyHint ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="可用性" width="100">
          <template #default="{ row }">{{ row.availability || '—' }}</template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="360" show-overflow-tooltip />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewTool(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="toolVisible" :title="'工具详情 · ' + currentTool.name" width="640px">
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="说明">{{ currentTool.description || '—' }}</el-descriptions-item>
        <el-descriptions-item label="提供方 / 权限">{{ currentTool.provider || '—' }} / {{ currentTool.permission || '—' }}</el-descriptions-item>
        <el-descriptions-item label="只读标记">{{ currentTool.annotations?.readOnlyHint ? 'true' : 'false' }}</el-descriptions-item>
        <el-descriptions-item label="输入 Schema">
          <pre class="schema">{{ schemaText }}</pre>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { aiApi } from '@/api/sys/tool/aiApi.js'

const loading = ref(false)
const probing = ref(false)
const health = ref(null)
const info = reactive({ scope: '', source: '' })
const probe = reactive({ protocolVersion: '', serverName: '', serverVersion: '' })
const probeResult = ref(null)
const tools = ref([])
const keyword = ref('')
const toolVisible = ref(false)
const currentTool = ref({})
const schemaText = ref('')

const endpoint = typeof window !== 'undefined' ? window.location.origin + '/ai/api/v1/mcp' : '/ai/api/v1/mcp'

const filteredTools = computed(() => {
  if (!keyword.value) return tools.value
  const k = keyword.value.toLowerCase()
  return tools.value.filter(t =>
    (t.name || '').toLowerCase().includes(k) || (t.description || '').toLowerCase().includes(k))
})

async function load() {
  loading.value = true
  try {
    const [h, i, r] = await Promise.all([
      aiApi.health(), aiApi.mcpInfo(),
      aiApi.mcpRpc({ jsonrpc: '2.0', id: 'mcp-ui-init', method: 'initialize',
        params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'wimoor-ui', version: '1.0.0' } } })
    ])
    health.value = h
    info.scope = i?.scope || ''
    info.source = i?.source || ''
    tools.value = Array.isArray(i?.tools) ? i.tools : []
    const result = r?.result || {}
    probe.protocolVersion = result.protocolVersion || ''
    probe.serverName = result.serverInfo?.name || ''
    probe.serverVersion = result.serverInfo?.version || ''
  } catch (e) {
    ElMessage.error('加载失败：' + (e?.message || e))
  } finally {
    loading.value = false
  }
}

async function testConnection() {
  probing.value = true
  probeResult.value = null
  try {
    const r = await aiApi.mcpRpc({ jsonrpc: '2.0', id: 'mcp-ui-probe', method: 'initialize',
      params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'wimoor-ui', version: '1.0.0' } } })
    if (r?.error) {
      probeResult.value = { ok: false, message: 'MCP 返回错误：' + (r.error.message || JSON.stringify(r.error)) }
    } else {
      const result = r?.result || {}
      probeResult.value = {
        ok: true,
        message: '协议 ' + (result.protocolVersion || '—') + ' · ' + (result.serverInfo?.name || 'lili-mcp') + ' ' + (result.serverInfo?.version || ''),
        instructions: result.instructions || ''
      }
    }
  } catch (e) {
    probeResult.value = { ok: false, message: e?.message || String(e) }
  } finally {
    probing.value = false
  }
}

function viewTool(row) {
  currentTool.value = row
  schemaText.value = JSON.stringify(row.inputSchema || {}, null, 2)
  toolVisible.value = true
}

function copy(text) {
  if (navigator?.clipboard?.writeText) {
    navigator.clipboard.writeText(text).then(() => ElMessage.success('已复制')).catch(() => ElMessage.warning('复制失败，请手动复制'))
  } else {
    ElMessage.warning('当前浏览器不支持自动复制')
  }
}

// ---------- 市场数据源 MCP（卖家精灵 / 西柚） ----------
const marketTab = ref('sellersprite')
const marketProviders = [
  { key: 'sellersprite', label: '卖家精灵 SellerSprite', keyLabel: 'secret-key',
    defaultUrl: 'https://mcp.sellersprite.com/v2/mcp',
    keyPlaceholder: '填写卖家精灵 MCP 密钥（secret-key）',
    tip: '在卖家精灵数据开放平台创建 MCP 密钥；header 固定 secret-key。V1 的 /mcp 将于 2026-12-08 停服，请用 V2 地址。' },
  { key: 'xiyou', label: '西柚洞察 XianYou', keyLabel: 'MCP Token',
    defaultUrl: 'https://mcp.xydc.com/mcp',
    keyPlaceholder: '填写西柚 MCP Token（不含 Bearer 前缀）',
    tip: '在西柚洞察开放平台创建 MCP Token，粘贴 Token 本身，不加 Bearer 前缀。' },
]
const marketLoading = ref(false)
const market = reactive({
  sellersprite: reactive({ enabled: false, serverUrl: '', apiKey: '', marketplace: 'US', timeoutSeconds: 30, protocolVersion: 'streamableHttp', configured: false, hasApiKey: false }),
  xiyou: reactive({ enabled: false, serverUrl: '', apiKey: '', marketplace: 'US', timeoutSeconds: 30, protocolVersion: 'streamableHttp', configured: false, hasApiKey: false }),
})
const marketSaving = reactive({ sellersprite: false, xiyou: false })
const marketTesting = reactive({ sellersprite: false, xiyou: false })
const marketToolsLoading = reactive({ sellersprite: false, xiyou: false })
const marketResult = reactive({ sellersprite: null, xiyou: null })
const marketToolList = reactive({ sellersprite: [], xiyou: [] })

function applyMarket(key, v) {
  Object.assign(market[key], {
    enabled: !!v?.enabled,
    serverUrl: v?.serverUrl || marketProviders.find(p => p.key === key).defaultUrl,
    apiKey: '', // 密钥永不回填
    marketplace: v?.marketplace || 'US',
    timeoutSeconds: v?.timeoutSeconds || 30,
    protocolVersion: v?.protocolVersion || 'streamableHttp',
    configured: !!v?.configured,
    hasApiKey: !!v?.hasApiKey,
  })
}

async function loadAllMarket() {
  marketLoading.value = true
  try {
    const [s, x] = await Promise.all([aiApi.marketMcpSettings('sellersprite'), aiApi.marketMcpSettings('xiyou')])
    applyMarket('sellersprite', s)
    applyMarket('xiyou', x)
  } catch (e) {
    ElMessage.error('读取市场数据源配置失败：' + (e?.message || e))
  } finally {
    marketLoading.value = false
  }
}

async function saveMarket(key) {
  marketSaving[key] = true
  marketResult[key] = null
  try {
    const v = market[key]
    const v2 = await aiApi.saveMarketMcpSettings(key, {
      enabled: v.enabled, serverUrl: v.serverUrl, apiKey: v.apiKey,
      marketplace: v.marketplace, timeoutSeconds: v.timeoutSeconds, protocolVersion: v.protocolVersion,
    })
    applyMarket(key, v2)
    marketResult[key] = { ok: true, message: '配置已保存（密钥仅存服务端）。' }
    ElMessage.success('配置已保存')
  } catch (e) {
    marketResult[key] = { ok: false, message: e?.message || String(e) }
  } finally {
    marketSaving[key] = false
  }
}

async function testMarket(key) {
  marketTesting[key] = true
  marketResult[key] = null
  try {
    const r = await aiApi.testMarketMcp(key)
    marketResult[key] = { ok: !!r?.ok, message: r?.message || JSON.stringify(r) }
  } catch (e) {
    marketResult[key] = { ok: false, message: e?.message || String(e) }
  } finally {
    marketTesting[key] = false
  }
}

async function loadMarketTools(key) {
  marketToolsLoading[key] = true
  marketResult[key] = null
  try {
    const r = await aiApi.marketMcpTools(key)
    if (r?.ok) {
      marketToolList[key] = Array.isArray(r.tools) ? r.tools : []
      marketResult[key] = { ok: true, message: `发现 ${marketToolList[key].length} 个远程工具。` }
    } else {
      marketResult[key] = { ok: false, message: r?.message || '读取工具目录失败' }
    }
  } catch (e) {
    marketResult[key] = { ok: false, message: e?.message || String(e) }
  } finally {
    marketToolsLoading[key] = false
  }
}

onMounted(() => { load(); loadAllMarket() })
</script>

<style scoped>
.ai-page { padding: 16px; }
.card-header { display: flex; align-items: center; justify-content: space-between; }
.title { font-size: 16px; font-weight: 600; }
.subtitle { font-size: 12px; color: #909399; margin-left: 12px; }
.tip { margin-bottom: 18px; }
.stats { display: flex; gap: 40px; padding: 4px 0 20px; }
.desc { max-width: 900px; }
.actions { margin-top: 16px; display: flex; align-items: center; gap: 12px; }
.hint { font-size: 12px; color: #909399; }
.result { margin-top: 16px; max-width: 900px; }
.result-text { font-size: 13px; white-space: pre-wrap; word-break: break-all; margin-top: 4px; }
.instructions { color: #909399; font-size: 12px; max-height: 120px; overflow: auto; }
.tools-card { margin-top: 16px; }
.search { width: 300px; }
.form { max-width: 820px; }
.market-tools { margin-top: 12px; max-width: 900px; }
.schema { font-size: 12px; max-height: 360px; overflow: auto; background: #f5f7fa; padding: 12px; border-radius: 4px; margin: 0; }
code { font-size: 12px; background: #f5f7fa; padding: 2px 6px; border-radius: 3px; word-break: break-all; }
</style>
