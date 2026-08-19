import { fireEvent, render, screen, waitFor } from '@testing-library/vue'
import { vi } from 'vitest'
import LoginView from './LoginView.vue'

const push = vi.fn()
vi.mock('vue-router', () => ({ useRouter: () => ({ push }) }))
vi.mock('../api', () => ({ api: { login: vi.fn(async () => ({ username: 'demo' })) } }))

describe('LoginView', () => {
  it('使用演示账号登录后进入系统列表', async () => {
    render(LoginView)
    await fireEvent.update(screen.getByLabelText('用户名'), 'demo')
    await fireEvent.update(screen.getByLabelText('密码'), 'demo123')
    await fireEvent.click(screen.getByRole('button', { name: '进入控制台' }))
    await waitFor(() => expect(push).toHaveBeenCalledWith('/'))
  })
})
