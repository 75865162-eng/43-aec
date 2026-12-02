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
            <el-tag :type="health && health.status === 'UP' ? 'success' : 'warning'" size="small">
              {{ health && health.status === 'UP' ? '服务正常' : '服务状态未知' }}
            </el-tag>
            <el-button link @click="clearChat">新对话</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="chatError" type="error" :closable="true" show-icon class="tip" @close="chatError = ''">
        {{ chatError }}
      </el-alert>

      <div class="messages" ref="messagesRef">
        <div v-if="messages.length === 0" class="empty-hint">
          <p>你好，我是 AEC 经营分析助手。</p>
          <p class="sub">我会基于真实数据回答，缺失的数据会明确标注，不会编造。试试问我一个经营问题。</p>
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
          :rows="2"
          :disabled="loading"
          placeholder="输入你的问题，Enter 发送，Shift+Enter 换行"
          @keydown.enter.exact.prevent="send"
        />
        <el-button type="primary" :loading="loading" @click="send" class="send-btn">发送</el-button>
      </div>

      <div class="scope-bar">
        <span>租户标识（一般由网关注入，可手动指定）：</span>
        <el-input v-model="scope.org" size="small" style="width:110px" placeholder="org" />
        <el-input v-model="scope.ws" size="small" style="width:110px" placeholder="workspace" />
        <el-input v-model="scope.user" size="small" style="width:110px" placeholder="user" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { aiApi } from '@/api/sys/tool/aiApi.js'

const health = ref(null)
const messages = ref([])
const input = ref('')
const loading = ref(false)
const chatError = ref('')
const conversationId = ref('')
const messagesRef = ref(null)
const scope = reactive({ org: 'system', ws: 'default', user: 'admin' })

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

async function loadHealth() {
  try { health.value = await aiApi.health() } catch (e) { health.value = null }
}

function clearChat() {
  messages.value = []
  conversationId.value = ''
  chatError.value = ''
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
    if (res && res.conversationId) conversationId.value = res.conversationId
    const ans = res && res.answer ? res.answer : null
    if (ans) {
      messages.value.push({
        role: 'assistant',
        html: toHtml(ans.text || ''),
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

onMounted(loadHealth)
</script>

<style scoped>
.ai-page { padding: 16px; }
.chat-page :deep(.el-card) { max-width: 980px; margin: 0 auto; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 16px; font-weight: 600; }
.subtitle { margin-left: 12px; color: #909399; font-size: 12px; }
.header-actions { display: flex; align-items: center; gap: 12px; }
.tip { margin-bottom: 12px; }
.messages { min-height: 360px; max-height: 60vh; overflow-y: auto; padding: 8px 4px; }
.empty-hint { text-align: center; color: #606266; padding: 60px 20px; }
.empty-hint .sub { color: #909399; font-size: 13px; margin-top: 8px; }
.msg { display: flex; margin-bottom: 14px; }
.msg.user { justify-content: flex-end; }
.msg.assistant { justify-content: flex-start; }
.bubble { max-width: 82%; padding: 10px 14px; border-radius: 8px; background: #f4f4f5; }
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
</style>
