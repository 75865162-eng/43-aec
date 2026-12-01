<template>
  <div class="ai-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <span class="title">AI 模型配置</span>
            <span class="subtitle">配置大模型凭证，供 Lili Skill / AI 对话调用（密钥仅存服务端）</span>
          </div>
          <el-button :loading="loading" @click="load">刷新</el-button>
        </div>
      </template>

      <el-alert type="info" :closable="false" show-icon class="tip">
        apiKey 仅保存在服务端 db_ai，保存后前端不再回传明文；留空表示沿用已保存密钥。凭证只在工作站本机内网调用模型端点，不经第三方中转。
      </el-alert>

      <el-form :model="form" label-width="130px" class="form" v-loading="loading">
        <el-form-item label="配置状态">
          <el-tag :type="view.configured ? 'success' : 'warning'" size="small">
            {{ view.configured ? '已配置，可调用' : '未配置' }}
          </el-tag>
          <span class="hint" v-if="view.apiKeyConfigured">（密钥已保存）</span>
        </el-form-item>

        <el-form-item label="供应商">
          <el-select v-model="form.provider" placeholder="选择或自定义" allow-create filterable clearable style="width:320px">
            <el-option v-for="p in providers" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="接口协议">
          <el-radio-group v-model="form.wireApi">
            <el-radio-button value="chat_completions">Chat Completions</el-radio-button>
            <el-radio-button value="responses">Responses</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="模型 endpoint">
          <el-input v-model="form.endpoint" placeholder="https://.../v1/chat/completions" clearable />
          <div class="hint">完整 URL。Chat Completions 一般是 .../v1/chat/completions；Responses 一般是 .../v1/responses</div>
        </el-form-item>

        <el-form-item label="模型名">
          <el-input v-model="form.model" placeholder="如 gpt-4o-mini / deepseek-chat / qwen-plus" clearable style="width:320px" />
        </el-form-item>

        <el-form-item label="API Key">
          <el-input v-model="form.apiKey" type="password" show-password clearable placeholder="留空表示沿用已保存密钥" style="width:420px" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
          <el-button :loading="probing" @click="probe">测试连通</el-button>
        </el-form-item>
      </el-form>

      <el-alert v-if="result" :type="result.ok ? 'success' : 'error'" :closable="false" show-icon class="result">
        <template #title>{{ result.ok ? '调用成功' : '调用失败' }}</template>
        <div v-if="result.ok" class="result-text">{{ result.text }}</div>
        <div v-else class="result-text">错误码：{{ result.error }}</div>
      </el-alert>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { aiApi } from '@/api/sys/tool/aiApi.js'

const loading = ref(false)
const saving = ref(false)
const probing = ref(false)
const result = ref(null)
const view = reactive({ configured: false, apiKeyConfigured: false, model: '', provider: '', wireApi: 'chat_completions', endpoint: '' })
const form = reactive({ apiKey: '', model: '', provider: '', wireApi: 'chat_completions', endpoint: '' })
const providers = [
  { value: 'openai', label: 'OpenAI 兼容' },
  { value: 'deepseek', label: 'DeepSeek' },
  { value: 'qwen', label: '通义千问' },
  { value: 'custom', label: '自定义' }
]

function applyView(v) {
  Object.assign(view, v || {})
  form.model = view.model || ''
  form.provider = view.provider || ''
  form.wireApi = view.wireApi || 'chat_completions'
  form.endpoint = view.endpoint || ''
  form.apiKey = '' // 永不回填明文
}

async function load() {
  loading.value = true
  try {
    const v = await aiApi.getLlmSettings()
    applyView(v)
  } catch (e) {
    ElMessage.error('读取配置失败：' + (e?.message || e))
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    const payload = {
      apiKey: form.apiKey || '',
      model: form.model || '',
      provider: form.provider || '',
      wireApi: form.wireApi,
      endpoint: form.endpoint || ''
    }
    const v = await aiApi.saveLlmSettings(payload)
    applyView(v)
    ElMessage.success('配置已保存')
  } catch (e) {
    ElMessage.error('保存失败：' + (e?.message || e))
  } finally {
    saving.value = false
  }
}

async function probe() {
  probing.value = true
  result.value = null
  try {
    result.value = await aiApi.llmProbe({ user: 'ping，请只回复 pong' })
  } catch (e) {
    result.value = { ok: false, error: e?.message || String(e) }
  } finally {
    probing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.ai-page { padding: 16px; }
.card-header { display: flex; align-items: center; justify-content: space-between; }
.title { font-size: 16px; font-weight: 600; }
.subtitle { font-size: 12px; color: #909399; margin-left: 12px; }
.tip { margin-bottom: 18px; }
.form { max-width: 760px; }
.hint { font-size: 12px; color: #909399; margin-left: 8px; }
.result { margin-top: 18px; max-width: 760px; }
.result-text { font-size: 13px; white-space: pre-wrap; word-break: break-all; margin-top: 4px; }
</style>
