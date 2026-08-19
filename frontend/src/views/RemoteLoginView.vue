<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const session = ref<{ id: string; remoteUrl: string; status: string } | null>(null)
const loading = ref(true)
const message = ref('正在连接真实 Chromium…')
const frame = ref<HTMLIFrameElement | null>(null)
const pasteText = ref('')
const pasteMessage = ref('')
const pasteReady = ref(false)
const pasting = ref(false)
const completing = ref(false)
const phase = ref<'login' | 'source-page'>('login')
let pasteTimer: ReturnType<typeof setTimeout> | undefined

onMounted(async () => {
  window.addEventListener('message', handleRemoteMessage)
  try { session.value = await api.startBrowser(Number(route.params.id)); message.value = '浏览器已就绪，请在画面内完成登录和验证码。' }
  catch (e) { message.value = e instanceof Error ? e.message : '浏览器启动失败' }
  finally { loading.value = false }
})

onBeforeUnmount(() => {
  window.removeEventListener('message', handleRemoteMessage)
  if (pasteTimer) clearTimeout(pasteTimer)
})

async function completeLogin() {
  if (!session.value || completing.value) return
  completing.value = true
  try {
    await api.completeLogin(session.value.id)
    phase.value = 'source-page'
    message.value = '请在远程浏览器中进入运单列表页，再读取当前页面。'
  } catch (e) {
    message.value = e instanceof Error ? e.message : '确认登录失败，请重试。'
  } finally { completing.value = false }
}

async function captureSourcePage() {
  if (!session.value || completing.value) return
  completing.value = true
  try {
    const captured = await api.captureCurrentPage(session.value.id)
    await api.updateWaybillUrl(Number(route.params.id), captured.currentUrl)
    await router.push(`/systems/${route.params.id}/collection?setup=1`)
  } catch (e) {
    message.value = e instanceof Error ? e.message : '读取当前页面失败，请重试。'
  } finally { completing.value = false }
}

function pasteIntoRemote() {
  if (!pasteText.value || !pasteReady.value || pasting.value || !frame.value?.contentWindow) return
  pasting.value = true
  pasteMessage.value = '正在输入到远程浏览器…'
  frame.value.contentWindow.postMessage(
    { type: 'tms-paste', text: pasteText.value },
    window.location.origin,
  )
  pasteTimer = setTimeout(() => {
    pasting.value = false
    pasteReady.value = false
    pasteMessage.value = '远程浏览器未确认输入，请刷新页面后重试。'
  }, 5000)
}

function probePasteBridge() {
  pasteReady.value = false
  frame.value?.contentWindow?.postMessage({ type: 'tms-paste-probe' }, window.location.origin)
}

function handleRemoteMessage(event: MessageEvent) {
  if (event.origin !== window.location.origin || event.source !== frame.value?.contentWindow) return
  if (event.data?.type === 'tms-paste-ready') {
    pasteReady.value = true
    if (!pasting.value) pasteMessage.value = '粘贴通道已就绪，请先点击远程输入框。'
    return
  }
  if (event.data?.type !== 'tms-paste-result' || !pasting.value) return
  if (pasteTimer) clearTimeout(pasteTimer)
  pasting.value = false
  if (event.data.ok) {
    pasteText.value = ''
    pasteMessage.value = '已发送原生粘贴指令，请确认远程输入框内容。'
  } else {
    pasteMessage.value = event.data.error || '远程输入失败，请重新点击目标输入框后重试。'
  }
}
</script>

<template><section><div class="page-heading"><div><h1>远程登录</h1><p aria-live="polite">{{ message }}</p></div><button v-if="phase === 'login'" class="primary" :disabled="!session || completing" @click="completeLogin">{{ completing ? '正在确认登录…' : '登录完成并继续' }}</button><button v-else class="primary" :disabled="!session || completing" @click="captureSourcePage">{{ completing ? '正在读取当前页面…' : '读取当前页面并继续' }}</button></div><div v-if="phase === 'source-page'" class="step-instruction"><strong>请在远程浏览器中进入运单列表页</strong><span>确认页面已经展示运单表格后，再点击右上角“读取当前页面并继续”。</span></div><div v-if="session" class="remote-paste"><label for="remote-paste-text">待输入到远程浏览器的内容</label><div class="remote-paste-row"><input id="remote-paste-text" v-model="pasteText" autocomplete="off" placeholder="先点击远程目标输入框，再在这里粘贴或输入文字" @keydown.enter.prevent="pasteIntoRemote"><button class="secondary" :disabled="!pasteText || !pasteReady || pasting" @click="pasteIntoRemote">{{ pasting ? '正在粘贴…' : '粘贴到远程输入框' }}</button></div><small>{{ pasteMessage || '正在连接远程粘贴通道…' }}</small></div><div class="remote-frame"><div v-if="loading" class="empty-state">正在连接真实浏览器…</div><iframe v-else-if="session" ref="frame" :src="session.remoteUrl" title="真实 Chromium 远程浏览器" @load="probePasteBridge"></iframe><div v-else class="empty-state">无法启动真实浏览器，请返回后重试。</div></div><p class="security-note">本页分两步完成真实登录和运单列表页确认。系统直接从 Chromium 读取当前标签页 URL，不需要在本地与远程桌面之间复制地址。账号密码和验证码仍只在 noVNC 浏览器内传递。</p></section></template>

<style scoped>
.remote-frame{width:min(100%,1440px);height:auto;aspect-ratio:16/10;margin-inline:auto}
.step-instruction{display:grid;gap:5px;margin-bottom:12px;padding:12px 14px;border:1px solid #b8cdf8;background:#eef4ff;border-radius:10px;font-size:13px}.step-instruction span{color:var(--muted);font-size:12px}
.remote-paste{margin-bottom:12px;padding:12px 14px;background:#fff;border:1px solid var(--line);border-radius:10px}.remote-paste label{display:block;margin-bottom:7px;font-size:12px;font-weight:650}.remote-paste-row{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:10px}.remote-paste input{min-width:0;padding:9px 11px;border:1px solid #cfd7e4;border-radius:8px;outline:none}.remote-paste input:focus{border-color:var(--blue);box-shadow:0 0 0 3px rgba(23,94,231,.1)}.remote-paste small{display:block;margin-top:7px;color:var(--muted);font-size:11px}@media(max-width:620px){.remote-paste-row{grid-template-columns:1fr}}
</style>
