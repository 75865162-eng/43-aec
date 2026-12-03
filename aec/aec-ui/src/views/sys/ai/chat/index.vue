<template>
  <div class="ai-page chat-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <span class="title">AEC AI 问答</span>
            <span class="subtitle">多轮编排 · 受控只读工具 · 真实模型推理</span>
          </div>
          <div class="header-actions">
            <el-tag :type="health && (health.status === 'UP' || health.ok) ? 'success' : 'warning'" size="small">
              {{ health && (health.status === 'UP' || health.ok) ? '服务正常' : '服务状态未知' }}
            </el-tag>
          </div>
        </div>
      </template>

      <div class="workbench">
        <!-- 左侧：聊天记录 -->
        <aside class="conv-panel">
          <div class="panel-head">
            <span>聊天记录</span>
            <el-button link type="primary" :disabled="loading" @click="newConversation">+ 新对话</el-button>
          </div>
          <div class="conv-list" v-loading="convLoading">
            <div v-if="conversations.length === 0" class="conv-empty">暂无历史对话</div>
            <div
              v-for="c in conversations"
              :key="c.id"
              class="conv-item"
              :class="{ active: c.id === conversationId }"
              @click="openConversation(c)"
            >
              <div class="conv-title" :title="c.title">{{ c.title || '未命名对话' }}</div>
              <div class="conv-meta">
                <span>{{ formatTime(c.updatedAt || c.createdAt) }}</span>
                <el-button link class="conv-del" title="删除对话" @click.stop="removeConversation(c)">删除</el-button>
              </div>
            </div>
          </div>
        </aside>

        <!-- 中间：对话区 -->
        <section class="chat-panel">
          <el-alert v-if="chatError" type="error" :closable="true" show-icon class="tip" @close="chatError = ''">
            {{ chatError }}
          </el-alert>

          <div class="messages" ref="messagesRef">
            <div v-if="messages.length === 0" class="empty-hint">
              <p>你好，我是 AEC 经营分析助手。</p>
              <p class="sub">我会基于真实数据回答，缺失的数据会明确标注，不会编造。你也可以从右侧选择技能或工作流开始。</p>
            </div>
            <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
              <div class="bubble">
                <div class="role-line">{{ m.role === 'user' ? '我' : 'AEC 助手' }}</div>
                <div class="content" v-html="m.html"></div>
                <div v-if="m.coverage && m.coverage.length" class="meta">范围：{{ m.coverage.join('、') }}</div>
              </div>
            </div>
            <div v-if="loading" class="msg assistant">
              <div class="bubble"><div class="role-line">AEC 助手</div><div class="content typing">正在思考…</div></div>
            </div>
          </div>

          <div class="composer">
            <el-input
              v-model="input"
              type="textarea"
              :rows="3"
              :disabled="loading"
              placeholder="输入你的问题，Enter 发送，Shift+Enter 换行；也可从右侧注入技能/工作流"
              @keydown.enter.exact.prevent="send"
            />
            <el-button type="primary" :loading="loading" @click="send" class="send-btn">发送</el-button>
          </div>

          <div class="scope-bar">
            <span>租户标识（一般由网关注入，可手动指定）：</span>
            <el-input v-model="scope.org" size="small" style="width:100px" placeholder="org" />
            <el-input v-model="scope.ws" size="small" style="width:100px" placeholder="workspace" />
            <el-input v-model="scope.user" size="small" style="width:100px" placeholder="user" />
          </div>
        </section>

        <!-- 右侧：技能 / 工作流 -->
        <aside class="catalog-panel">
          <div class="panel-head"><span>技能与工作流</span></div>
          <el-tabs v-model="catalogTab" class="catalog-tabs">
            <el-tab-pane label="技能" name="skills">
              <div class="catalog-list">
                <div v-if="skills.length === 0" class="conv-empty">暂无技能</div>
                <div v-for="s in skills" :key="s.slug" class="catalog-item" @click="usePrompt(s, 'skill')">
                  <div class="cat-name">{{ s.nameZh || s.nameEn || s.slug }}</div>
                  <div class="cat-desc">{{ s.summaryZh || s.summaryEn || '' }}</div>
                </div>
              </div>
            </el-tab-pane>
            <el-tab-pane label="工作流" name="workflows">
              <div class="catalog-list">
                <div v-if="workflows.length === 0" class="conv-empty">暂无工作流</div>
                <div v-for="w in workflows" :key="w.slug" class="catalog-item" @click="usePrompt(w, 'workflow')">
                  <div class="cat-name">{{ w.titleZh || w.titleEn || w.slug }}</div>
                  <div class="cat-desc">{{ w.summaryZh || w.summaryEn || '' }}</div>
                </div>
              </div>
            </el-tab-pane>
          </el-tabs>
          <div class="catalog-tip">点击后将提示词填入输入框，可编辑后再发送。</div>
        </aside>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { aiApi } from '@/api/sys/tool/aiApi.js'

const health = ref(null)
const messages = ref([])
const input = ref('')
const loading = ref(false)
const chatError = ref('')
const conversationId = ref('')
const messagesRef = ref(null)
const scope = reactive({ org: 'system', ws: 'default', user: 'admin' })

const conversations = ref([])
const convLoading = ref(false)
const skills = ref([])
const workflows = ref([])
const catalogTab = ref('skills')

function escapeHtml(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}
function toHtml(text) {
  // 轻量渲染：保留换行，粗体，行内代码。不做富文本，避免 XSS。
  return escapeHtml(text)
    .replace(/```([\s\S]*?)```/g, (_, c) => `<pre>${c}</pre>`)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/\n/g, '<br/>')
}
function scrollBottom() {
  nextTick(() => { if (messagesRef.value) messagesRef.value.scrollTop = messagesRef.value.scrollHeight })
}
function formatTime(ts) {
  if (!ts) return ''
  const d = new Date(ts)
  if (isNaN(d.getTime())) return ''
  const p = n => String(n).padStart(2, '0')
  return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

async function loadHealth() {
  try { health.value = await aiApi.health() } catch (e) { health.value = null }
}

async function loadConversations() {
  convLoading.value = true
  try {
    const data = await aiApi.listConversations(scope)
    conversations.value = Array.isArray(data) ? data : []
  } catch (e) {
    conversations.value = []
  } finally {
    convLoading.value = false
  }
}

async function loadCatalog() {
  try {
    const [s, w] = await Promise.all([aiApi.skills(), aiApi.workflows()])
    skills.value = Array.isArray(s) ? s : []
    workflows.value = Array.isArray(w) ? w : []
  } catch (e) {
    skills.value = []
    workflows.value = []
  }
}

function newConversation() {
  conversationId.value = ''
  messages.value = []
  chatError.value = ''
  input.value = ''
}

async function openConversation(c) {
  if (loading.value || c.id === conversationId.value) return
  conversationId.value = c.id
  chatError.value = ''
  messages.value = []
  try {
    const data = await aiApi.getConversation(scope, c.id)
    const list = data && Array.isArray(data.messages) ? data.messages : []
    messages.value = list
      .filter(m => m && (m.role === 'user' || m.role === 'assistant'))
      .map(m => ({ role: m.role, html: toHtml(m.content || '') }))
    scrollBottom()
  } catch (e) {
    chatError.value = '加载会话失败：' + (e && e.message ? e.message : String(e))
  }
}

async function removeConversation(c) {
  try {
    await ElMessageBox.confirm('确认删除对话「' + (c.title || '未命名对话') + '」？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await aiApi.deleteConversation(scope, c.id)
    if (conversationId.value === c.id) newConversation()
    ElMessage.success('已删除')
    await loadConversations()
  } catch (e) {
    ElMessage.error('删除失败：' + (e && e.message ? e.message : String(e)))
  }
}

function usePrompt(item, kind) {
  const prompt = item && (item.promptZh || item.promptEn || item.prompt)
  if (!prompt) {
    ElMessage.warning('该' + (kind === 'skill' ? '技能' : '工作流') + '暂无可注入的提示词')
    return
  }
  input.value = (input.value ? input.value + '\n\n' : '') + prompt
  ElMessage.success('已填入' + (kind === 'skill' ? '技能' : '工作流') + '提示词，可编辑后发送')
}

async function send() {
  const q = input.value.trim()
  if (!q || loading.value) return
  messages.value.push({ role: 'user', html: toHtml(q) })
  input.value = ''
  loading.value = true
  chatError.value = ''
  scrollBottom()
  try {
    const payload = { question: q }
    if (conversationId.value) payload.conversationId = conversationId.value
    const res = await aiApi.chat(scope, payload)
    if (res && res.conversationId) {
      const isNew = !conversationId.value
      conversationId.value = res.conversationId
      if (isNew) await loadConversations()
    }
    const ans = res && res.answer ? res.answer : null
    if (ans) {
      messages.value.push({
        role: 'assistant',
        html: toHtml(ans.text || ans.content || ''),
        coverage: ans.coverage || []
      })
    } else {
      chatError.value = '模型未返回答案，请检查模型配置或重试。'
    }
  } catch (e) {
    chatError.value = '调用失败：' + (e && e.message ? e.message : String(e))
  } finally {
    loading.value = false
    scrollBottom()
  }
}

onMounted(() => {
  loadHealth()
  loadConversations()
  loadCatalog()
})
</script>

<style scoped>
.ai-page { padding: 16px; }
.chat-page :deep(.el-card) { max-width: 1500px; margin: 0 auto; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 16px; font-weight: 600; }
.subtitle { margin-left: 12px; color: #909399; font-size: 12px; }
.header-actions { display: flex; align-items: center; gap: 12px; }
.tip { margin-bottom: 12px; }

.workbench { display: flex; gap: 12px; align-items: stretch; min-height: 560px; }
.conv-panel { width: 240px; flex: 0 0 240px; border: 1px solid #ebeef5; border-radius: 6px; display: flex; flex-direction: column; }
.chat-panel { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.catalog-panel { width: 280px; flex: 0 0 280px; border: 1px solid #ebeef5; border-radius: 6px; display: flex; flex-direction: column; padding-bottom: 8px; }

.panel-head { display: flex; align-items: center; justify-content: space-between; padding: 10px 12px; font-size: 13px; font-weight: 600; color: #303133; border-bottom: 1px solid #ebeef5; }
.conv-list { flex: 1; overflow-y: auto; max-height: 520px; }
.conv-empty { color: #909399; font-size: 12px; text-align: center; padding: 18px 8px; }
.conv-item { padding: 10px 12px; cursor: pointer; border-bottom: 1px solid #f0f2f5; }
.conv-item:hover { background: #f5f7fa; }
.conv-item.active { background: #ecf5ff; }
.conv-title { font-size: 13px; color: #303133; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.conv-meta { display: flex; align-items: center; justify-content: space-between; margin-top: 4px; font-size: 11px; color: #909399; }
.conv-del { padding: 0; font-size: 11px; }

.messages { flex: 1; min-height: 360px; max-height: 52vh; overflow-y: auto; padding: 8px 4px; }
.empty-hint { text-align: center; color: #606266; padding: 50px 20px; }
.empty-hint .sub { color: #909399; font-size: 13px; margin-top: 8px; }
.msg { display: flex; margin-bottom: 14px; }
.msg.user { justify-content: flex-end; }
.msg.assistant { justify-content: flex-start; }
.bubble { max-width: 86%; padding: 10px 14px; border-radius: 8px; background: #f4f4f5; }
.msg.user .bubble { background: #409eff; color: #fff; }
.role-line { font-size: 12px; opacity: .7; margin-bottom: 4px; }
.content { line-height: 1.6; font-size: 14px; word-break: break-word; }
.content :deep(pre) { background: #1f1f1f; color: #e8e8e8; padding: 8px; border-radius: 4px; overflow-x: auto; }
.content :deep(code) { background: rgba(0,0,0,.06); padding: 1px 4px; border-radius: 3px; }
.typing { color: #909399; }
.meta { margin-top: 8px; font-size: 12px; color: #909399; }

.composer { display: flex; gap: 10px; align-items: flex-end; margin-top: 8px; }
.composer :deep(.el-textarea) { flex: 1; }
.send-btn { height: 40px; }
.scope-bar { margin-top: 10px; font-size: 12px; color: #909399; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }

.catalog-tabs { padding: 0 12px; flex: 1; min-height: 0; }
.catalog-list { max-height: 470px; overflow-y: auto; }
.catalog-item { padding: 9px 10px; margin-bottom: 6px; border: 1px solid #ebeef5; border-radius: 5px; cursor: pointer; }
.catalog-item:hover { border-color: #409eff; background: #f5faff; }
.cat-name { font-size: 13px; color: #303133; font-weight: 500; }
.cat-desc { font-size: 11px; color: #909399; margin-top: 3px; line-height: 1.4; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.catalog-tip { padding: 8px 12px 0; font-size: 11px; color: #909399; border-top: 1px solid #ebeef5; }
</style>
