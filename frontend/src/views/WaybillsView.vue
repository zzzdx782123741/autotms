<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api, type ExternalSystem } from '../api'

const rows = ref<any[]>([])
const systems = ref<ExternalSystem[]>([])
const source = ref('')
const businessStatus = ref('')
const pushStatus = ref('')
const message = ref('')

const filtered = computed(() => rows.value.filter(row =>
  (!source.value || String(row.sourceSystemId) === source.value)
  && (!businessStatus.value || row.status === businessStatus.value)
  && (!pushStatus.value || row.pushStatus === pushStatus.value),
))
const businessStatuses = computed(() => [...new Set(rows.value.map(row => row.status).filter(Boolean))])

async function load() {
  // 名称来自外部系统连接，ID 继续作为筛选值和历史数据追溯键。
  const [loadedRows, loadedSystems] = await Promise.all([api.waybills(), api.systems()])
  rows.value = loadedRows
  systems.value = loadedSystems
}

function sourceSystem(id: number) {
  return systems.value.find(system => system.id === id)
}

function sourceSystemName(id: number) {
  return sourceSystem(id)?.name || `系统 #${id}`
}

async function retry(row: any) {
  const updated = await api.pushWaybill(row.id)
  Object.assign(row, updated)
  message.value = `${row.sourceRecordNo} 已完成推送处理`
}

onMounted(load)
</script>

<template>
  <section>
    <div class="page-heading">
      <div>
        <h1>运单中心</h1>
        <p>所有成功标准化的运单及其 TMS 推送状态。</p>
      </div>
    </div>
    <p v-if="message" class="success-message">{{ message }}</p>
    <div class="filter-bar">
      <label>来源系统
        <select v-model="source" aria-label="来源系统">
          <option value="">全部来源系统</option>
          <option v-for="system in systems" :key="system.id" :value="String(system.id)">
            {{ system.name }}
          </option>
        </select>
      </label>
      <label>业务状态
        <select v-model="businessStatus">
          <option value="">全部</option>
          <option v-for="status in businessStatuses" :key="status">{{ status }}</option>
        </select>
      </label>
      <label>推送状态
        <select v-model="pushStatus">
          <option value="">全部</option>
          <option v-for="status in ['PENDING','PUSHING','RETRY_WAIT','SUCCESS','FAILED']" :key="status">
            {{ status }}
          </option>
        </select>
      </label>
    </div>
    <div v-if="!rows.length" class="empty-state">暂无标准运单，系统将在计划时间自动归集。</div>
    <div v-else class="data-table wide-table">
      <table>
        <thead>
          <tr>
            <th>来源记录号</th><th>外部订单号</th><th>业务状态</th><th>起点</th><th>终点</th>
            <th>运输方式</th><th>计划靠车时间</th><th>承运商</th><th>审批状态</th><th>来源系统</th>
            <th>更新时间</th><th>推送状态</th><th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in filtered" :key="row.id">
            <td><strong>{{ row.sourceRecordNo }}</strong></td>
            <td>{{ row.externalOrderNo || '—' }}</td>
            <td>{{ row.status || '—' }}</td>
            <td>{{ row.origin || '—' }}</td>
            <td>{{ row.destination || '—' }}</td>
            <td>{{ row.transportMode || '—' }}</td>
            <td>{{ row.plannedVehicleArrivalAt || '—' }}</td>
            <td>{{ row.carrier || '—' }}</td>
            <td>{{ row.approvalStatus || '—' }}</td>
            <td>
              <span class="source-system">
                <strong>{{ sourceSystemName(row.sourceSystemId) }}</strong>
                <small v-if="sourceSystem(row.sourceSystemId)">#{{ row.sourceSystemId }}</small>
              </span>
            </td>
            <td>{{ new Date(row.updatedAt).toLocaleString('zh-CN') }}</td>
            <td><span :class="['status-label', String(row.pushStatus).toLowerCase()]">{{ row.pushStatus }}</span></td>
            <td>
              <button v-if="row.pushStatus === 'FAILED'" class="text-action" @click="retry(row)">重试推送</button>
              <span v-else>—</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<style scoped>
.filter-bar{display:flex;gap:12px;align-items:end;margin-bottom:16px}
.filter-bar label{display:grid;gap:6px;font-size:12px;font-weight:650}
.filter-bar select{min-width:180px;padding:9px 10px;border:1px solid #cfd7e4;border-radius:7px;background:#fff}
.wide-table{overflow-x:auto}
.wide-table table{min-width:1500px}
.source-system{display:grid;gap:2px;min-width:120px}
.source-system small{color:var(--muted);font-size:11px;font-weight:500}
.status-label{font-size:11px;font-weight:700}
.status-label.success{color:var(--success)}
.status-label.failed{color:#c73b3b}
.status-label.retry_wait{color:var(--warning)}
@media(max-width:620px){.filter-bar{display:grid;grid-template-columns:1fr}.filter-bar select{width:100%}}
</style>
