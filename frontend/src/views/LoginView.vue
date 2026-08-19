<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const username = ref('demo')
const password = ref('demo123')
const error = ref('')
const submitting = ref(false)

async function submit() {
  submitting.value = true
  error.value = ''
  try {
    await api.login(username.value, password.value)
    await router.push('/')
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '登录失败'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-card">
      <div class="brand login-brand"><span class="brand-mark">T</span><span>运单归集控制台</span></div>
      <h1>登录 Demo</h1>
      <p>进入隔离浏览器，人工完成第三方账号、短信或图片验证。</p>
      <form @submit.prevent="submit">
        <label>用户名<input v-model="username" aria-label="用户名" autocomplete="username" /></label>
        <label>密码<input v-model="password" aria-label="密码" type="password" autocomplete="current-password" /></label>
        <p v-if="error" class="error-message">{{ error }}</p>
        <button class="primary" :disabled="submitting">{{ submitting ? '登录中…' : '进入控制台' }}</button>
      </form>
      <small>演示账号：demo / demo123</small>
    </section>
  </div>
</template>
