<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { api, type BrowserMode, type ExternalSystem } from '../api'

const systems = ref<ExternalSystem[]>([])
const loading = ref(true)
const submitting = ref(false)
const showForm = ref(false)
const error = ref('')
const activity = ref<string[]>(['等待首次采集任务'])
const form = reactive({ name: '', loginUrl: '', browserMode: 'ON_DEMAND' as BrowserMode })

async function load() {
  try { systems.value = await api.systems() }
  catch { systems.value = [] }
  finally { loading.value = false }
}

async function save() {
  if (submitting.value) return
  submitting.value = true
  error.value = ''
  try {
    const created = await api.createSystem(form)
    systems.value.push(created)
    showForm.value = false
    activity.value.unshift(`已创建 ${created.name}`)
  } catch (exception) {
    error.value = exception instanceof Error ? exception.message : '保存失败'
  } finally { submitting.value = false }
}

function statusText(item: ExternalSystem) {
  if (['KEEP_ALIVE', 'HIBERNATED', 'ALWAYS_ON'].includes(item.status)) return '已登录'
  if (item.status === 'REAUTH_REQUIRED') return '需要补登'
  if (item.status === 'FAILED') return '运行异常'
  return '需要登录'
}

onMounted(load)
</script>

<template>
  <div class="dashboard-grid">
    <section class="content-pane">
      <div class="page-heading">
        <div><h1>外部运单系统</h1><p>每个平台、独立账号或租户都是一条连接，需要分别完成接入。</p></div>
        <button class="primary" @click="showForm = true">新增系统</button>
      </div>

      <div v-if="loading" class="empty-state">正在加载系统配置…</div>
      <div v-else-if="!systems.length" class="empty-state">
        <strong>还没有外部系统</strong>
        <span>添加第一个运单系统，完成登录并开始采集。</span>
        <button class="secondary" @click="showForm = true">添加外部系统</button>
      </div>
      <div v-else class="system-table">
        <div class="system-header"><span>系统名称</span><span>状态</span><span>浏览器模式</span><span>操作</span></div>
        <div v-for="item in systems" :key="item.id" class="system-row">
          <div class="system-name"><strong>{{ item.name }}</strong><a :href="item.loginUrl" target="_blank">{{ item.loginUrl }}</a></div>
          <div><span :class="['status-dot', statusText(item) === '已登录' ? 'success' : 'warning']"></span>{{ statusText(item) }}</div>
          <div>{{ item.browserMode === 'ON_DEMAND' ? '按需运行' : '常驻运行' }}<small v-if="item.alwaysOnSuggested">建议常驻</small></div>
          <div class="row-actions">
            <RouterLink class="text-action" :to="`/systems/${item.id}/login`">远程登录</RouterLink>
            <RouterLink class="text-action" :to="`/systems/${item.id}/collection`">接入与配置</RouterLink>
          </div>
        </div>
      </div>

      <section v-if="showForm" class="form-panel" aria-label="新增外部系统">
        <div class="panel-title"><h2>新增外部系统</h2><button class="icon-button" aria-label="关闭" @click="showForm = false">×</button></div>
        <form @submit.prevent="save">
          <label>系统名称<input v-model="form.name" required placeholder="例如：顺丰承运端" /></label>
          <label>登录页 URL<input v-model="form.loginUrl" required type="url" placeholder="https://example.com/login" /></label>
          <fieldset><legend>浏览器模式</legend>
            <label class="radio"><input v-model="form.browserMode" type="radio" value="ON_DEMAND" />按需运行（推荐）</label>
            <label class="radio"><input v-model="form.browserMode" type="radio" value="ALWAYS_ON" />常驻运行</label>
          </fieldset>
          <p v-if="error" class="error-message">{{ error }}</p>
          <div class="form-actions"><button type="button" class="secondary" @click="showForm = false">取消</button><button class="primary" :disabled="submitting">{{ submitting ? '保存中…' : '保存并登录' }}</button></div>
        </form>
      </section>
    </section>

    <aside class="activity-rail"><h2>最近任务</h2><div v-for="(entry, index) in activity" :key="index" class="activity-item"><span class="status-dot success"></span><p>{{ entry }}</p></div></aside>
  </div>
</template>
