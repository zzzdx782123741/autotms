import UI from './ui.js';
import KeyTable from '../core/input/keysym.js';
import { pasteText } from './tms-vnc-actions.js';

const MAX_INPUT_LENGTH = 10000;

async function setRemoteClipboard(text) {
    const response = await fetch('/browser-clipboard', {
        method: 'POST',
        credentials: 'same-origin',
        headers: { 'Content-Type': 'text/plain;charset=UTF-8' },
        body: text,
    });
    if (!response.ok) throw new Error('远程剪贴板写入失败');
}

function reply(target, message) {
    target?.postMessage(message, window.location.origin);
}

function announceReady() {
    if (!UI.rfb) return false;
    reply(window.parent, { type: 'tms-paste-ready' });
    return true;
}

// noVNC 的 RFB 对象在页面脚本加载后才建立，因此等待真实连接就绪再开放粘贴按钮。
const readyTimer = window.setInterval(() => {
    if (announceReady()) window.clearInterval(readyTimer);
}, 200);

window.addEventListener('message', async (event) => {
    if (event.origin !== window.location.origin || event.source !== window.parent) return;
    if (event.data?.type === 'tms-paste-probe') {
        announceReady();
        return;
    }
    if (event.data?.type !== 'tms-paste' || typeof event.data.text !== 'string') return;
    if (!event.data.text || event.data.text.length > MAX_INPUT_LENGTH || !UI.rfb) {
        reply(event.source, { type: 'tms-paste-result', ok: false, error: '远程粘贴通道尚未就绪。' });
        return;
    }

    try {
        UI.rfb.focus();
        // 先恢复 noVNC 焦点，再走远程原生剪贴板；真实业务输入框比逐字模拟 keysym 更兼容此方式。
        await new Promise((resolve) => window.setTimeout(resolve, 40));
        await pasteText(UI.rfb, event.data.text, {
            controlKey: KeyTable.XK_Control_L,
            setRemoteClipboard,
        });
        reply(event.source, { type: 'tms-paste-result', ok: true });
    } catch {
        reply(event.source, { type: 'tms-paste-result', ok: false, error: '远程按键发送失败，请重试。' });
    }
});
