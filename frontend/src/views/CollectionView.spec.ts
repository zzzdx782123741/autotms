import { fireEvent, render, screen, waitFor } from '@testing-library/vue'
import { beforeEach, vi } from 'vitest'
import CollectionView from './CollectionView.vue'

const mocks = vi.hoisted(() => ({
  systems: vi.fn(async () => [{ id: 1, name: '顺丰承运端', loginUrl: 'https://example.com/login', waybillUrl: 'https://example.com/waybills', browserMode: 'ON_DEMAND', status: 'KEEP_ALIVE' }]),
  setupStatus: vi.fn(async () => ({
    completed: false, successfulTrial: false, scheduleEnabled: false, sourceSchemaFingerprint: null, mappingVersion: 0,
    steps: [
      { code: 'LOGIN', name: '登录外部系统', status: 'COMPLETE' },
      { code: 'SOURCE_PAGE', name: '确认运单列表页', status: 'COMPLETE' },
      { code: 'SOURCE_SCHEMA', name: '检测来源字段', status: 'CURRENT' },
      { code: 'MAPPING', name: '配置并验证映射', status: 'LOCKED' },
      { code: 'TRIAL_RUN', name: '首次归集并推送', status: 'LOCKED' },
    ],
  })),
  detectSourceSchema: vi.fn(async () => ({
    snapshot: { fingerprint: 'schema-v1', sourceUrl: 'https://example.com/waybills', detectedAt: '2026-08-19T08:00:00Z', fields: [
      { name: '运单号', type: 'STRING', derived: true }, { name: '状态', type: 'STRING', derived: true },
    ] },
    sampleRows: [{ 运单号: 'WB-001', 状态: '已完成' }, { 运单号: 'WB-002', 状态: '运输中' }],
    recommendedRules: [
      { sourceField: '运单号', targetField: 'sourceRecordNo', transform: 'DIRECT' },
      { sourceField: '状态', targetField: 'status', transform: 'DIRECT' },
    ],
  })),
  mappingMetadata: vi.fn(async () => ({
    standardFields: [
      { code: 'sourceRecordNo', name: '来源记录号', type: 'STRING', required: true, description: '来源系统内防重复的稳定标识', allowedTransforms: ['DIRECT'] },
      { code: 'status', name: '业务状态', type: 'STRING', required: false, description: '来源业务状态', allowedTransforms: ['DIRECT', 'ENUM_MAP'] },
    ],
    transforms: [{ code: 'DIRECT', name: '直接映射' }, { code: 'ENUM_MAP', name: '枚举转换' }],
  })),
  mappingPreview: vi.fn(async () => ({
    validation: { valid: true, errors: [] },
    samples: [{ raw: { 运单号: 'WB-001' }, canonical: { sourceRecordNo: 'WB-001' }, ruleResults: [{ sourceField: '运单号', targetField: 'sourceRecordNo', output: 'WB-001' }] }],
  })),
  saveMappings: vi.fn(async (_id: number, fingerprint: string, rules: unknown[]) => ({ version: 1, active: true, sourceSchemaFingerprint: fingerprint, rules })),
  collect: vi.fn(async () => ({ status: 'SUCCESS', collectedCount: 2, successCount: 2, exceptionCount: 0 })),
  collectionConfig: vi.fn(async () => ({ enabled: false, frequency: 'DAILY', dailyTime: '00:00:00', timezone: 'Asia/Shanghai' })),
  updateCollectionConfig: vi.fn(),
}))

vi.mock('vue-router', () => ({ useRoute: () => ({ params: { id: '1' }, query: { setup: '1' } }) }))
vi.mock('../api', () => ({ api: {
  systems: mocks.systems,
  setupStatus: mocks.setupStatus,
  detectSourceSchema: mocks.detectSourceSchema,
  sourceSchema: vi.fn(async () => null),
  mappingMetadata: mocks.mappingMetadata,
  collectionConfig: mocks.collectionConfig,
  updateCollectionConfig: mocks.updateCollectionConfig,
  mappings: vi.fn(async () => ({ version: 0, active: false, sourceSchemaFingerprint: null, rules: [] })),
  mappingPreview: mocks.mappingPreview,
  saveMappings: mocks.saveMappings,
  collect: mocks.collect,
  collectionRuns: vi.fn(async () => []),
} }))

describe('外部系统接入与配置页面', () => {
  beforeEach(() => vi.clearAllMocks())

  const renderView = () => render(CollectionView, {
    global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
  })

  it('按连接展示五步向导并锁定未满足前置条件的步骤', async () => {
    renderView()
    expect(await screen.findByRole('heading', { name: '外部系统接入向导' })).toBeTruthy()
    expect(screen.getByText('顺丰承运端')).toBeTruthy()
    expect(screen.getByText('步骤 3/5')).toBeTruthy()
    expect(screen.getByText('本向导仅配置当前外部系统连接')).toBeTruthy()
    expect(screen.getByText('检测来源字段').closest('[aria-current="step"]')).toBeTruthy()
  })

  it('检测字段后采用推荐规则且验证通过前不能启用映射', async () => {
    renderView()
    await screen.findByRole('heading', { name: '外部系统接入向导' })
    await fireEvent.click(screen.getByRole('button', { name: '检测字段' }))
    await waitFor(() => expect(mocks.detectSourceSchema).toHaveBeenCalledWith(1))
    expect(await screen.findByText('来源字段已检测：2 个字段')).toBeTruthy()
    expect((screen.getAllByLabelText('来源字段')[0] as HTMLSelectElement).value).toBe('运单号')
    expect((screen.getAllByLabelText('映射到标准字段')[0] as HTMLSelectElement).value).toBe('sourceRecordNo')
    expect(screen.getByText(/样例：WB-001/)).toBeTruthy()
    expect((screen.getByRole('button', { name: '启用此映射' }) as HTMLButtonElement).disabled).toBe(true)

    await fireEvent.click(screen.getByRole('button', { name: '验证映射' }))
    await waitFor(() => expect(mocks.mappingPreview).toHaveBeenCalled())
    expect((screen.getByRole('button', { name: '启用此映射' }) as HTMLButtonElement).disabled).toBe(false)
    await fireEvent.click(screen.getByRole('button', { name: '启用此映射' }))
    await waitFor(() => expect(mocks.saveMappings).toHaveBeenCalledWith(1, 'schema-v1', expect.any(Array)))
  })

  it('映射修改会使验证失效且首次试运行前不允许开启调度', async () => {
    renderView()
    await screen.findByRole('heading', { name: '外部系统接入向导' })
    await fireEvent.click(screen.getByRole('button', { name: '检测字段' }))
    await fireEvent.click(await screen.findByRole('button', { name: '验证映射' }))
    await waitFor(() => expect((screen.getByRole('button', { name: '启用此映射' }) as HTMLButtonElement).disabled).toBe(false))

    await fireEvent.update(screen.getAllByLabelText('映射到标准字段')[1], 'sourceRecordNo')
    expect((screen.getByRole('button', { name: '启用此映射' }) as HTMLButtonElement).disabled).toBe(true)
    expect((screen.getByLabelText('启用自动归集') as HTMLInputElement).disabled).toBe(true)
    expect(screen.getByText('首次归集并推送成功后才能开启')).toBeTruthy()
  })

  it('完成接入后展示配置总览和明确的完整执行按钮', async () => {
    mocks.setupStatus.mockResolvedValueOnce({ completed: true, successfulTrial: true, scheduleEnabled: true, sourceSchemaFingerprint: 'schema-v1', mappingVersion: 2, steps: [] })
    renderView()
    expect(await screen.findByRole('heading', { name: '外部系统配置总览' })).toBeTruthy()
    expect(screen.getByRole('button', { name: '立即归集并推送' })).toBeTruthy()
    expect(screen.getByText('最近试运行')).toBeTruthy()
  })

  it('已接入连接局部失效时保留维护模式并明确提示受影响步骤', async () => {
    mocks.setupStatus.mockResolvedValueOnce({
      completed: true, successfulTrial: true, scheduleEnabled: false, sourceSchemaFingerprint: 'schema-v2', mappingVersion: 2,
      steps: [
        { code: 'LOGIN', name: '登录外部系统', status: 'COMPLETE' },
        { code: 'SOURCE_PAGE', name: '确认运单列表页', status: 'COMPLETE' },
        { code: 'SOURCE_SCHEMA', name: '检测来源字段', status: 'COMPLETE' },
        { code: 'MAPPING', name: '配置并验证映射', status: 'ERROR', message: '来源字段结构已变化，请重新验证映射' },
        { code: 'TRIAL_RUN', name: '首次归集并推送', status: 'COMPLETE' },
      ],
    })
    renderView()
    expect(await screen.findByRole('heading', { name: '外部系统配置总览' })).toBeTruthy()
    expect(screen.getByText('来源字段结构已变化，请重新验证映射')).toBeTruthy()
    expect(screen.getByText('需要处理：配置并验证映射')).toBeTruthy()
  })
})
