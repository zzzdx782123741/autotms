import { render, screen } from '@testing-library/vue'
import { vi } from 'vitest'
import SystemsView from './SystemsView.vue'

vi.mock('../api', () => ({ api: {
  systems: vi.fn(async () => [{ id: 1, name: '顺丰承运端', loginUrl: 'https://example.com/login', browserMode: 'ON_DEMAND', status: 'NEW' }]),
} }))

describe('外部系统页面', () => {
  it('展示核心操作和新增系统表单', async () => {
    render(SystemsView, {
      global: {
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(screen.getByRole('heading', { name: '外部运单系统' })).toBeTruthy()
    await screen.getByRole('button', { name: '新增系统' }).click()
    expect(screen.getByLabelText('登录页 URL')).toBeTruthy()
    expect(screen.queryByLabelText('运单页 URL')).toBeNull()
    expect(screen.getByRole('button', { name: '保存并登录' })).toBeTruthy()
    expect(await screen.findByText('接入与配置')).toBeTruthy()
  })
})
