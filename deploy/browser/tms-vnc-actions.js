export async function pasteText(rfb, text, options = {}) {
    const controlKey = options.controlKey ?? 0xffe3;
    const wait = options.wait ?? (() => new Promise((resolve) => window.setTimeout(resolve, 120)));
    const setRemoteClipboard = options.setRemoteClipboard;

    if (typeof setRemoteClipboard !== 'function') {
        throw new Error('缺少远程剪贴板写入器');
    }

    // x11vnc 的传统 RFB 剪贴板只能可靠承载 Latin-1；中文必须直接写入同容器 X11 剪贴板。
    await setRemoteClipboard(text);
    await wait();
    rfb.sendKey(controlKey, 'ControlLeft', true);
    rfb.sendKey(0x76, 'KeyV');
    rfb.sendKey(controlKey, 'ControlLeft', false);
}
