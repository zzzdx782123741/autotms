import { fireEvent, render, screen, waitFor, within } from '@testing-library/vue'
import { vi } from 'vitest'
import WaybillsView from './WaybillsView.vue'

const { systems, waybills, pushWaybill } = vi.hoisted(() => ({
  systems: vi.fn(async () => [
    { id: 1, name: '顺丰陆运系统', loginUrl: 'https://sf.example/login', browserMode: 'ON_DEMAND', status: 'KEEP_ALIVE', alwaysOnSuggested: false },
    { id: 4, name: '京东 TMS', loginUrl: 'https://jd.example/login', browserMode: 'ON_DEMAND', status: 'KEEP_ALIVE', alwaysOnSuggested: false },
  ]),
  waybills: vi.fn(async () => [
    { id: 3, sourceRecordNo: 'SF-010788703', externalOrderNo: 'OUT-1', status: '已完成',
      origin: '371WH', destination: '021WW', transportMode: '陆运', plannedVehicleArrivalAt: '2026-08-19 00:00',
      carrier: '真实承运商', approvalStatus: '通过', sourceSystemId: 1, updatedAt: '2026-08-18T00:00:00Z', pushStatus: 'FAILED' },
    { id: 4, sourceRecordNo: 'JD-20260819001', externalOrderNo: 'JD-OUT-1', status: '待派车',
      origin: '上海', destination: '北京', transportMode: '整车', plannedVehicleArrivalAt: '2026-08-20 00:00',
      carrier: '', approvalStatus: '', sourceSystemId: 4, updatedAt: '2026-08-19T00:00:00Z', pushStatus: 'SUCCESS' },
  ]),
  pushWaybill: vi.fn(async () => ({ pushStatus: 'SUCCESS' })),
}))
vi.mock('../api', () => ({ api: { systems, waybills, pushWaybill } }))

it('展示标准运单价值字段并允许单条重试', async () => {
  render(WaybillsView)
  expect(await screen.findByText('来源记录号')).toBeTruthy()
  expect(screen.getByText('外部订单号')).toBeTruthy()
  expect(screen.getByText('起点')).toBeTruthy()
  expect(screen.getByText('计划靠车时间')).toBeTruthy()
  await fireEvent.click(await screen.findByRole('button', { name: '重试推送' }))
  await waitFor(() => expect(pushWaybill).toHaveBeenCalledWith(3))
})

it('使用系统名称展示来源并通过下拉框筛选运单', async () => {
  render(WaybillsView)

  const sfRow = (await screen.findByText('SF-010788703')).closest('tr')
  expect(sfRow).not.toBeNull()
  expect(within(sfRow!).getByText('顺丰陆运系统')).toBeTruthy()
  expect(within(sfRow!).getByText('#1')).toBeTruthy()

  const sourceFilter = screen.getByLabelText('来源系统')
  expect(sourceFilter.tagName).toBe('SELECT')
  expect(screen.getByRole('option', { name: '京东 TMS' })).toBeTruthy()

  await fireEvent.update(sourceFilter, '4')
  expect(await screen.findByText('JD-20260819001')).toBeTruthy()
  expect(screen.queryByText('SF-010788703')).toBeNull()
})
