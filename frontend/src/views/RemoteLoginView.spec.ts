import { fireEvent, render, screen, waitFor } from '@testing-library/vue'
import { beforeEach, vi } from 'vitest'
import RemoteLoginView from './RemoteLoginView.vue'

const { startBrowser, completeLogin, captureCurrentPage, updateWaybillUrl, push } = vi.hoisted(() => ({
  startBrowser: vi.fn(async () => ({
    id: 'session-1',
    status: 'AWAITING_LOGIN',
    remoteUrl: '/browser/vnc.html?autoconnect=true',
  })),
  completeLogin: vi.fn(async () => ({ status: 'KEEP_ALIVE' })),
  captureCurrentPage: vi.fn(async () => ({ currentUrl: 'https://example.com/waybills/from-cdp' })),
  updateWaybillUrl: vi.fn(async () => ({ id: 1 })),
  push: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { id: '1' } }),
  useRouter: () => ({ push }),
}))
vi.mock('../api', () => ({ api: { startBrowser, completeLogin, captureCurrentPage, updateWaybillUrl } }))

describe('远程登录页面', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    sessionStorage.clear()
  })

  it('只在noVNC确认输入完成后显示成功', async () => {
    render(RemoteLoginView)
    const frame = await screen.findByTitle('真实 Chromium 远程浏览器') as HTMLIFrameElement
    const postMessage = vi.spyOn(frame.contentWindow!, 'postMessage')

    window.dispatchEvent(new MessageEvent('message', {
      data: { type: 'tms-paste-ready' },
      origin: window.location.origin,
      source: frame.contentWindow,
    }))
    await fireEvent.update(screen.getByLabelText('待输入到远程浏览器的内容'), '客户账号-13800138000')
    await fireEvent.click(screen.getByRole('button', { name: '粘贴到远程输入框' }))

    await waitFor(() => expect(postMessage).toHaveBeenCalledWith(
      { type: 'tms-paste', text: '客户账号-13800138000' },
      window.location.origin,
    ))
    expect(screen.getByText('正在输入到远程浏览器…')).toBeTruthy()

    window.dispatchEvent(new MessageEvent('message', {
      data: { type: 'tms-paste-result', ok: true },
      origin: window.location.origin,
      source: frame.contentWindow,
    }))
    expect(await screen.findByText('已发送原生粘贴指令，请确认远程输入框内容。')).toBeTruthy()
  })

  it('先确认登录再读取列表页并进入字段检测', async () => {
    render(RemoteLoginView)
    await screen.findByTitle('真实 Chromium 远程浏览器')

    await fireEvent.click(screen.getByRole('button', { name: '登录完成并继续' }))

    await waitFor(() => expect(completeLogin).toHaveBeenCalledWith('session-1'))
    expect(push).not.toHaveBeenCalled()
    expect(await screen.findByText('请在远程浏览器中进入运单列表页')).toBeTruthy()

    await fireEvent.click(screen.getByRole('button', { name: '读取当前页面并继续' }))
    await waitFor(() => expect(captureCurrentPage).toHaveBeenCalledWith('session-1'))
    expect(updateWaybillUrl).toHaveBeenCalledWith(1, 'https://example.com/waybills/from-cdp')
    expect(push).toHaveBeenCalledWith('/systems/1/collection?setup=1')
  })

})
