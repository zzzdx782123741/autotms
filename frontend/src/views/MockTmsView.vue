<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '../api'

const rows = ref<any[]>([])
onMounted(async () => {
  rows.value = await api.received()
})
</script>
<template><section><div class="page-heading"><div><h1>模拟 TMS</h1><p>展示内置接收端已成功接收的运单。</p></div></div><div v-if="!rows.length" class="empty-state">尚未收到推送数据。</div><div v-else class="data-table"><table><thead><tr><th>来源系统</th><th>运单号</th><th>状态</th></tr></thead><tbody><tr v-for="r in rows" :key="r.sourceSystemId+r.waybillNo"><td>{{r.sourceSystemId}}</td><td>{{r.waybillNo}}</td><td>{{r.status}}</td></tr></tbody></table></div></section></template>
