<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'

const route = useRoute()
const router = useRouter()
const isLogin = computed(() => route.path === '/login')

async function logout() {
  await api.logout()
  await router.push('/login')
}
</script>

<template>
  <RouterView v-if="isLogin" />
  <div v-else class="app-shell">
    <aside class="sidebar">
      <div class="brand"><span class="brand-mark">T</span><span>运单归集控制台</span></div>
      <nav aria-label="主导航">
        <RouterLink to="/">外部系统</RouterLink>
        <RouterLink to="/waybills">运单中心</RouterLink>
        <RouterLink to="/exceptions">异常中心</RouterLink>
        <RouterLink to="/technical">技术方案</RouterLink>
      </nav>
      <div class="sidebar-note">Demo 环境<br />单用户 · Kubernetes 架构</div>
    </aside>
    <section class="workspace">
      <header class="topbar">
        <span class="environment">演示环境</span>
        <div class="account"><span class="avatar">演</span><span>Demo 用户</span><button class="text-action" @click="logout">退出</button></div>
      </header>
      <main><RouterView /></main>
    </section>
  </div>
</template>
