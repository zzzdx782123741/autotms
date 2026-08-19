import { fireEvent, render, screen, waitFor } from '@testing-library/vue'
import { vi } from 'vitest'
import ExceptionsView from './ExceptionsView.vue'

const { exceptions, updateException, resolveException } = vi.hoisted(() => ({
  exceptions: vi.fn(async () => [{ id: 8, sourceSystemId: 1, status: 'OPEN', errorMessage: '来源记录号必填',
    rawPayload: '{"任务信息":"没有任务号"}', draftPayload: '{}', createdAt: '2026-08-18T00:00:00Z' }]),
  updateException: vi.fn(async () => ({})),
  resolveException: vi.fn(async () => ({ status: 'RESOLVED' })),
}))
vi.mock('../api', () => ({ api: { exceptions, updateException, resolveException } }))

it('原始数据只读且可修正标准字段后手动推送', async () => {
  render(ExceptionsView)
  await fireEvent.click(await screen.findByRole('button', { name: '修正并推送' }))
  expect(screen.getByText('原始数据（只读）')).toBeTruthy()
  await fireEvent.update(screen.getByLabelText('来源记录号'), 'MANUAL-8')
  await fireEvent.click(screen.getByRole('button', { name: '保存并推送到 TMS' }))
  await waitFor(() => expect(updateException).toHaveBeenCalledWith(8, expect.objectContaining({ sourceRecordNo: 'MANUAL-8' })))
  expect(resolveException).toHaveBeenCalledWith(8)
})
