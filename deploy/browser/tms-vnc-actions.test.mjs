import test from 'node:test';
import assert from 'node:assert/strict';
import { pasteText } from './tms-vnc-actions.js';

test('先通过容器端点同步UTF-8剪贴板，再向当前焦点发送原生Ctrl+V', async () => {
    const calls = [];
    const rfb = {
        clipboardPasteFrom: () => assert.fail('中文不得再经过 noVNC 的 Latin-1 剪贴板回退'),
        sendKey: (...args) => calls.push(['key', ...args]),
    };

    await pasteText(rfb, '客户账号-A13800138000', {
        controlKey: 0xffe3,
        setRemoteClipboard: async (text) => calls.push(['clipboard', text]),
        wait: async () => calls.push(['wait']),
    });

    assert.deepEqual(calls, [
        ['clipboard', '客户账号-A13800138000'],
        ['wait'],
        ['key', 0xffe3, 'ControlLeft', true],
        ['key', 0x76, 'KeyV'],
        ['key', 0xffe3, 'ControlLeft', false],
    ]);
});
