<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  api,
  type CollectionConfig,
  type ExternalSystem,
  type MappingRule,
  type SetupStatus,
  type SourceSchemaSnapshot,
  type StandardField,
} from '../api'

const route = useRoute()
const systemId = Number(route.params.id)
const loading = ref(true)
const busyAction = ref('')
const notice = ref<{ type: 'success' | 'error' | 'warning'; text: string } | null>(null)
const system = ref<ExternalSystem | null>(null)
const setup = ref<SetupStatus | null>(null)
const schema = ref<SourceSchemaSnapshot | null>(null)
const sampleRows = ref<Record<string, unknown>[]>([])
const standardFields = ref<StandardField[]>([])
const transforms = ref<{ code: MappingRule['transform']; name: string; parameterHint?: string }[]>([])
const rules = ref<MappingRule[]>([])
const mappingVersion = ref(0)
const preview = ref<any[]>([])
const mappingValidated = ref(false)
const runs = ref<any[]>([])
const config = ref<CollectionConfig>({ enabled: false, frequency: 'DAILY', dailyTime: '00:00', timezone: 'Asia/Shanghai' })

const isBusy = computed(() => Boolean(busyAction.value))
const isSetupMode = computed(() => !setup.value?.completed)
const currentStepIndex = computed(() => {
  const index = setup.value?.steps.findIndex(step => step.status === 'CURRENT' || step.status === 'ERROR') ?? -1
  return index < 0 ? 5 : index + 1
})
const nextRunText = computed(() => config.value.nextRunAt ? new Date(config.value.nextRunAt).toLocaleString('zh-CN') : '未安排')
const lastRun = computed(() => runs.value[0])
const maintenanceAttention = computed(() => {
  if (isSetupMode.value) return null
  return setup.value?.steps.find(step => step.status === 'ERROR' || step.status === 'CURRENT') || null
})

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [systems, loadedSetup, loadedConfig, loadedMappings, metadata, loadedRuns] = await Promise.all([
      api.systems(), api.setupStatus(systemId), api.collectionConfig(systemId), api.mappings(systemId),
      api.mappingMetadata(), api.collectionRuns(),
    ])
    system.value = systems.find(item => item.id === systemId) || null
    setup.value = loadedSetup
    config.value = { ...loadedConfig, dailyTime: loadedConfig.dailyTime?.slice(0, 5) }
    mappingVersion.value = loadedMappings.version
    rules.value = loadedMappings.rules || []
    standardFields.value = metadata.standardFields
    transforms.value = metadata.transforms
    runs.value = loadedRuns.filter(item => item.sourceSystemId === systemId)
    schema.value = await api.sourceSchema(systemId).catch(() => null)
  } catch (error) {
    showError(error, '配置加载失败')
  } finally {
    loading.value = false
  }
}

async function detectFields() {
  if (isBusy.value) return
  busyAction.value = 'detect'
  try {
    const result = await api.detectSourceSchema(systemId)
    schema.value = result.snapshot
    sampleRows.value = result.sampleRows
    rules.value = result.recommendedRules
    mappingValidated.value = false
    preview.value = []
    notice.value = { type: 'success', text: `来源字段已检测：${result.snapshot.fields.length} 个字段` }
  } catch (error) {
    showError(error, '字段检测失败')
  } finally { busyAction.value = '' }
}

function invalidateMapping() {
  mappingValidated.value = false
  preview.value = []
  notice.value = { type: 'warning', text: '映射已经修改，请重新验证两条真实数据。' }
}

async function validateMapping() {
  if (!schema.value || !rules.value.length || isBusy.value) return
  busyAction.value = 'preview'
  try {
    const result = await api.mappingPreview(systemId, rules.value)
    preview.value = result.samples
    mappingValidated.value = result.validation.valid
    notice.value = result.validation.valid
      ? { type: 'success', text: '映射验证通过，可以启用此映射。' }
      : { type: 'error', text: result.validation.errors.join('；') || '映射验证失败' }
  } catch (error) {
    mappingValidated.value = false
    showError(error, '映射验证失败')
  } finally { busyAction.value = '' }
}

async function activateMapping() {
  if (!schema.value || !mappingValidated.value || isBusy.value) return
  busyAction.value = 'activate'
  try {
    const saved = await api.saveMappings(systemId, schema.value.fingerprint, rules.value)
    mappingVersion.value = saved.version
    setup.value = await api.setupStatus(systemId)
    notice.value = { type: 'success', text: `映射 v${saved.version} 已启用，仅影响后续归集。` }
  } catch (error) {
    showError(error, '映射启用失败')
  } finally { busyAction.value = '' }
}

async function runCollection(firstRun = false) {
  if (isBusy.value) return
  busyAction.value = 'run'
  try {
    const result = await api.collect(systemId)
    runs.value = (await api.collectionRuns()).filter(item => item.sourceSystemId === systemId)
    setup.value = await api.setupStatus(systemId)
    const text = `${firstRun ? '首次试运行' : '归集并推送'}完成：抓取 ${result.collectedCount} 条，成功 ${result.successCount} 条，异常 ${result.exceptionCount} 条。`
    notice.value = result.successCount > 0 ? { type: result.exceptionCount ? 'warning' : 'success', text } : { type: 'error', text }
  } catch (error) {
    showError(error, '归集并推送失败')
  } finally { busyAction.value = '' }
}

async function saveSchedule() {
  if (isBusy.value) return
  busyAction.value = 'schedule'
  try {
    config.value = await api.updateCollectionConfig(systemId, {
      enabled: config.value.enabled,
      frequency: config.value.frequency,
      dailyTime: config.value.frequency === 'DAILY' ? `${(config.value.dailyTime || '00:00').slice(0, 5)}:00` : undefined,
      intervalHours: config.value.frequency === 'INTERVAL' ? Number(config.value.intervalHours || 1) : undefined,
    })
    notice.value = { type: 'success', text: config.value.enabled ? '自动归集已启用。' : '自动归集配置已保存。' }
  } catch (error) {
    showError(error, '自动归集配置保存失败')
  } finally { busyAction.value = '' }
}

function standardField(code: string) {
  return standardFields.value.find(field => field.code === code)
}

function sampleValue(sourceField: string) {
  const value = sampleRows.value.find(row => row[sourceField] !== undefined)?.[sourceField]
  return value === undefined || value === null || value === '' ? '暂无样例' : String(value)
}

function showError(error: unknown, fallback: string) {
  notice.value = { type: 'error', text: error instanceof Error ? error.message : fallback }
}
</script>

<template>
  <section>
    <div v-if="loading" class="empty-state">正在读取当前外部系统的接入状态…</div>
    <template v-else>
      <div class="page-heading">
        <div>
          <p class="eyebrow">{{ system?.name || `外部系统 #${systemId}` }}</p>
          <h1>{{ isSetupMode ? '外部系统接入向导' : '外部系统配置总览' }}</h1>
          <p>{{ isSetupMode ? '按顺序完成当前连接的真实登录、字段识别和首次推送。' : '查看连接就绪状态，并按需维护来源、映射和调度。' }}</p>
        </div>
        <button v-if="!isSetupMode" class="primary" :disabled="isBusy" @click="runCollection(false)">
          {{ busyAction === 'run' ? '正在归集并推送…' : '立即归集并推送' }}
        </button>
      </div>

      <div v-if="notice" :class="['notice', notice.type]" role="status" aria-live="polite">{{ notice.text }}</div>

      <div v-if="maintenanceAttention" class="maintenance-attention" role="alert">
        <strong>需要处理：{{ maintenanceAttention.name }}</strong>
        <span>{{ maintenanceAttention.message || '当前配置已不再满足运行条件，请完成该步骤后再继续。' }}</span>
      </div>

      <section v-if="isSetupMode" class="onboarding-card" aria-label="当前系统接入进度">
        <div class="onboarding-intro">
          <div><strong>本向导仅配置当前外部系统连接</strong><span>新增其他账号、租户或业务主体时，需要单独创建连接并重新接入。</span></div>
          <span class="step-count">步骤 {{ currentStepIndex }}/5</span>
        </div>
        <ol class="stepper">
          <li v-for="(step, index) in setup?.steps" :key="step.code" :class="step.status.toLowerCase()">
            <span class="step-marker">{{ step.status === 'COMPLETE' ? '✓' : index + 1 }}</span>
            <span class="step-copy" :aria-current="step.status === 'CURRENT' || step.status === 'ERROR' ? 'step' : undefined">
              <strong>{{ step.name }}</strong>
              <small>{{ step.status === 'COMPLETE' ? '已完成' : step.status === 'LOCKED' ? '等待前一步' : step.status === 'ERROR' ? step.message : '当前需要完成' }}</small>
            </span>
          </li>
        </ol>
      </section>

      <section v-else class="readiness-grid" aria-label="连接状态总览">
        <article><span>登录状态</span><strong>{{ system?.status === 'REAUTH_REQUIRED' ? '需要重新登录' : '已连接' }}</strong></article>
        <article><span>运单列表页</span><strong>{{ system?.waybillUrl ? '已确认' : '未配置' }}</strong></article>
        <article><span>来源字段</span><strong>{{ schema ? `${schema.fields.length} 个` : '未检测' }}</strong></article>
        <article><span>当前映射</span><strong>v{{ mappingVersion }}</strong></article>
        <article><span>自动归集</span><strong>{{ config.enabled ? `已启用 · ${nextRunText}` : '已关闭' }}</strong></article>
        <article><span>最近试运行</span><strong>{{ lastRun?.status || '暂无记录' }}</strong></article>
      </section>

      <section class="config-panel">
        <div class="panel-heading">
          <div><span class="section-number">01</span><h2>运单数据来源</h2><p>系统只采集已确认列表页，不进入任务详情。</p></div>
          <RouterLink class="secondary" :to="`/systems/${systemId}/login`">重新登录或更换页面</RouterLink>
        </div>
        <dl class="source-summary"><div><dt>当前列表页</dt><dd>{{ system?.waybillUrl || '尚未确认' }}</dd></div><div><dt>字段结构</dt><dd>{{ schema ? `${schema.fields.length} 个字段 · ${new Date(schema.detectedAt).toLocaleString('zh-CN')}` : '尚未检测' }}</dd></div></dl>
        <div class="action-explainer"><div><strong>检测字段会做什么？</strong><span>读取当前表头和两条临时样例，用于生成映射建议；不会创建运单或推送 TMS。</span></div><button class="secondary" :disabled="isBusy || !system?.waybillUrl" @click="detectFields">{{ busyAction === 'detect' ? '正在检测…' : '检测字段' }}</button></div>
      </section>

      <section class="config-panel">
        <div class="panel-heading">
          <div><span class="section-number">02</span><h2>字段映射</h2><p>管理员确认第三方字段如何进入统一运单模型。当前活动版本 v{{ mappingVersion }}。</p></div>
          <span class="admin-badge">管理员配置项</span>
        </div>
        <div v-if="!schema" class="compact-empty">请先检测来源字段，系统才会生成确定性映射建议。</div>
        <template v-else>
          <div class="mapping-help"><strong>如何理解这张表？</strong><span>“来源字段”来自第三方页面；“标准字段”是本系统统一保存的位置；“转换方式”决定值是否需要提取、转换或清洗。</span></div>
          <div class="mapping-table" role="table" aria-label="字段映射规则">
            <div class="mapping-row mapping-head" role="row"><span>来源字段与样例</span><span>映射到标准字段</span><span>转换方式</span><span>验证结果</span></div>
            <div v-for="(rule, index) in rules" :key="`${rule.sourceField}-${index}`" class="mapping-row" role="row">
              <label><span class="mobile-label">来源字段</span><select v-model="rule.sourceField" aria-label="来源字段" disabled><option v-for="field in schema.fields" :key="field.name" :value="field.name">{{ field.name }}{{ field.derived ? '（系统派生）' : '' }}</option></select><small>样例：{{ sampleValue(rule.sourceField) }}</small></label>
              <label><span class="mobile-label">标准字段</span><select v-model="rule.targetField" aria-label="映射到标准字段" @change="invalidateMapping"><option v-for="field in standardFields" :key="field.code" :value="field.code">{{ field.name }}{{ field.required ? '（必填）' : '' }}</option></select><small v-if="standardField(rule.targetField)">{{ standardField(rule.targetField)?.code }} · {{ standardField(rule.targetField)?.description }}</small></label>
              <label><span class="mobile-label">转换方式</span><select v-model="rule.transform" aria-label="转换方式" @change="invalidateMapping"><option v-for="item in transforms.filter(item => standardField(rule.targetField)?.allowedTransforms.includes(item.code))" :key="item.code" :value="item.code">{{ item.name }}</option></select><small>{{ transforms.find(item => item.code === rule.transform)?.parameterHint || '来源值直接写入标准字段' }}</small></label>
              <div class="rule-result"><span v-if="preview.length && preview[0]?.ruleResults?.[index]?.error" class="result-error">{{ preview[0].ruleResults[index].error }}</span><span v-else-if="preview.length" class="result-ok">{{ preview[0]?.ruleResults?.[index]?.output ?? '空值' }}</span><span v-else>等待验证</span></div>
            </div>
          </div>
          <div class="mapping-actions"><div><strong>{{ mappingValidated ? '验证已通过' : '启用前必须验证' }}</strong><span>{{ mappingValidated ? '当前规则可安全激活；后续修改会使本次验证失效。' : '系统会读取两条实时数据，仅验证转换结果，不创建运单。' }}</span></div><button class="secondary" :disabled="isBusy || !rules.length" @click="validateMapping">{{ busyAction === 'preview' ? '正在验证…' : '验证映射' }}</button><button class="primary" :disabled="isBusy || !mappingValidated" @click="activateMapping">{{ busyAction === 'activate' ? '正在启用…' : '启用此映射' }}</button></div>
          <div v-if="preview.length" class="preview-grid"><article v-for="(sample, index) in preview" :key="index"><strong>实时样例 {{ index + 1 }}</strong><p v-if="sample.error" class="error-message">{{ sample.error }}</p><pre>{{ JSON.stringify(sample.canonical || sample.raw, null, 2) }}</pre></article></div>
        </template>
      </section>

      <section class="config-panel">
        <div class="panel-heading"><div><span class="section-number">03</span><h2>{{ setup?.successfulTrial ? '手动执行与自动归集' : '首次试运行' }}</h2><p>完整执行抓取、映射、标准化和 TMS 推送；映射异常进入异常中心，推送失败保留在运单中心。</p></div></div>
        <div v-if="!setup?.successfulTrial" class="trial-box"><div><strong>先证明真实链路可以走通</strong><span>映射启用后执行一次真实归集；存在成功记录后才开放自动归集。</span></div><button class="primary" :disabled="isBusy || mappingVersion === 0" @click="runCollection(true)">{{ busyAction === 'run' ? '正在首次归集并推送…' : '首次归集并推送' }}</button></div>
        <form class="schedule-grid" @submit.prevent="saveSchedule">
          <label class="switch"><input v-model="config.enabled" aria-label="启用自动归集" type="checkbox" :disabled="!setup?.successfulTrial">启用自动归集</label>
          <label>执行频率<select v-model="config.frequency"><option value="DAILY">每日指定时间</option><option value="INTERVAL">按小时间隔</option></select></label>
          <label v-if="config.frequency === 'DAILY'">每日执行时间<input v-model="config.dailyTime" type="time"></label>
          <label v-else>间隔小时<select v-model.number="config.intervalHours"><option v-for="n in [1,2,4,6,12]" :key="n" :value="n">每 {{ n }} 小时</option></select></label>
          <div class="schedule-summary"><span>时区 Asia/Shanghai</span><span>下次执行 {{ nextRunText }}</span><span v-if="!setup?.successfulTrial" class="gate-text">首次归集并推送成功后才能开启</span></div>
          <button class="secondary" :disabled="isBusy">保存自动归集配置</button>
        </form>
      </section>

      <section class="config-panel">
        <div class="panel-heading"><div><span class="section-number">04</span><h2>执行记录</h2><p>登录、页面、映射和整批运行错误均可在这里追踪。</p></div></div>
        <div v-if="!runs.length" class="compact-empty">暂无执行记录</div>
        <div v-else class="data-table"><table><thead><tr><th>开始时间</th><th>触发方式</th><th>状态</th><th>抓取</th><th>成功</th><th>异常</th><th>失败原因</th></tr></thead><tbody><tr v-for="run in runs" :key="run.id"><td>{{ new Date(run.startedAt).toLocaleString('zh-CN') }}</td><td>{{ run.triggerType }}</td><td>{{ run.status }}</td><td>{{ run.collectedCount }}</td><td>{{ run.successCount }}</td><td>{{ run.exceptionCount }}</td><td>{{ run.errorMessage || '—' }}</td></tr></tbody></table></div>
      </section>
    </template>
  </section>
</template>

<style scoped>
.eyebrow{margin:0 0 6px!important;color:var(--blue)!important;font-size:12px!important;font-weight:700}.notice{padding:12px 14px;margin-bottom:18px;border-radius:9px;font-size:13px}.notice.success{background:#eaf8f1;color:#11794a}.notice.warning{background:#fff6e8;color:#9a5a08}.notice.error{background:#fff0f0;color:#b62f2f}.maintenance-attention{display:grid;gap:5px;padding:14px 16px;margin-bottom:18px;border:1px solid #e4ad67;border-radius:10px;background:#fff8ec;color:#8c5108}.maintenance-attention span{font-size:12px}.onboarding-card,.config-panel{background:#fff;border:1px solid var(--line);border-radius:12px;margin-bottom:18px;padding:20px}.onboarding-intro{display:flex;justify-content:space-between;gap:20px;align-items:flex-start;margin-bottom:20px}.onboarding-intro>div{display:grid;gap:5px}.onboarding-intro span{color:var(--muted);font-size:12px}.step-count{padding:5px 9px;background:#edf3ff;color:var(--blue)!important;border-radius:999px;font-weight:700}.stepper{list-style:none;margin:0;padding:0;display:grid;grid-template-columns:repeat(5,1fr);gap:10px}.stepper li{display:flex;gap:9px;min-width:0;padding:12px;border:1px solid var(--line);border-radius:9px;background:#fafbfd}.stepper li.current{border-color:#7fa7f5;background:#f3f7ff}.stepper li.error{border-color:#e59b9b;background:#fff5f5}.stepper li.locked{opacity:.62}.step-marker{display:grid;place-items:center;flex:0 0 24px;height:24px;border-radius:50%;background:#e8edf5;color:#60708a;font-size:12px;font-weight:700}.complete .step-marker{background:#dff4e9;color:#11794a}.current .step-marker{background:var(--blue);color:#fff}.step-copy{display:grid;gap:4px;min-width:0}.step-copy strong{font-size:12px}.step-copy small{color:var(--muted);font-size:10px}.readiness-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:12px;margin-bottom:18px}.readiness-grid article{display:grid;gap:6px;padding:16px;background:#fff;border:1px solid var(--line);border-radius:10px}.readiness-grid span{color:var(--muted);font-size:11px}.readiness-grid strong{font-size:14px}.panel-heading{display:flex;align-items:flex-start;justify-content:space-between;gap:18px;margin-bottom:18px}.panel-heading>div{display:grid;grid-template-columns:auto 1fr;gap:0 8px;align-items:center}.panel-heading h2{grid-column:2}.panel-heading p{grid-column:2;margin:5px 0 0;color:var(--muted);font-size:12px}.section-number{grid-row:1/3;display:grid;place-items:center;width:30px;height:30px;border-radius:7px;background:#edf3ff;color:var(--blue);font-size:11px;font-weight:800}.admin-badge{padding:5px 9px;border-radius:999px;background:#f0f3f7;color:#59667a;font-size:11px}.source-summary{display:grid;grid-template-columns:2fr 1fr;gap:12px;margin:0 0 14px}.source-summary>div{padding:12px;background:#fafbfd;border-radius:8px}.source-summary dt{color:var(--muted);font-size:11px}.source-summary dd{margin:5px 0 0;word-break:break-all;font-size:12px}.action-explainer,.mapping-actions,.trial-box{display:flex;align-items:center;justify-content:space-between;gap:14px;padding:14px;border:1px solid var(--line);border-radius:9px}.action-explainer>div,.mapping-actions>div,.trial-box>div{display:grid;gap:5px}.action-explainer span,.mapping-actions span,.trial-box span{color:var(--muted);font-size:11px}.mapping-help{display:grid;gap:5px;padding:12px 14px;margin-bottom:12px;background:#f7f9fc;border-radius:8px;font-size:12px}.mapping-help span{color:var(--muted)}.mapping-table{border:1px solid var(--line);border-radius:9px;overflow:hidden}.mapping-row{display:grid;grid-template-columns:1fr 1.25fr 1fr .8fr;gap:10px;padding:11px 12px;border-bottom:1px solid var(--line);align-items:start}.mapping-row:last-child{border-bottom:0}.mapping-head{background:#fafbfd;color:var(--muted);font-size:11px;font-weight:700}.mapping-row label{display:grid;gap:5px}.mapping-row select,.schedule-grid select,.schedule-grid input{min-width:0;padding:9px 10px;border:1px solid #cfd7e4;border-radius:7px;background:#fff}.mapping-row small{color:var(--muted);font-size:10px;line-height:1.45}.mobile-label{display:none}.rule-result{padding:10px 8px;font-size:11px;color:var(--muted)}.result-ok{color:#11794a}.result-error{color:#b62f2f}.mapping-actions{justify-content:flex-end;margin-top:14px}.mapping-actions>div{margin-right:auto}.preview-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-top:14px}.preview-grid article{border:1px solid var(--line);border-radius:8px;padding:14px;min-width:0}.preview-grid pre{white-space:pre-wrap;word-break:break-all;font-size:11px;color:#536078}.trial-box{margin-bottom:14px;background:#f8fbff}.schedule-grid{display:grid;grid-template-columns:180px 180px 180px minmax(190px,1fr) auto;gap:12px;align-items:end}.schedule-grid label{display:grid;gap:7px;font-size:12px;font-weight:650}.schedule-grid .switch{display:flex;align-items:center;align-self:center}.schedule-summary{display:grid;gap:4px;color:var(--muted);font-size:11px}.gate-text{color:#a35e08}.compact-empty{padding:28px;text-align:center;color:var(--muted);font-size:13px;border:1px dashed var(--line);border-radius:8px}@media(max-width:1100px){.stepper{grid-template-columns:1fr}.readiness-grid{grid-template-columns:repeat(2,1fr)}.schedule-grid{grid-template-columns:1fr 1fr}.mapping-row{grid-template-columns:1fr 1fr}.mapping-head{display:none}.mobile-label{display:block;font-size:10px;color:var(--muted)}}@media(max-width:680px){.onboarding-intro,.panel-heading,.action-explainer,.mapping-actions,.trial-box{flex-direction:column;align-items:stretch}.readiness-grid,.source-summary,.schedule-grid,.mapping-row,.preview-grid{grid-template-columns:1fr}.panel-heading .secondary{width:100%;text-align:center}}
</style>
