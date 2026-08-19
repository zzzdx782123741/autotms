#!/usr/bin/env python3
import os
import subprocess
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


MAX_BODY_BYTES = 40_000


def write_clipboard(text, runner=subprocess.run, display=None):
    """把用户文字按 UTF-8 写入 Chromium 所在 X11 剪贴板，不落盘也不输出内容。"""
    environment = os.environ.copy()
    environment["DISPLAY"] = display or environment.get("DISPLAY", ":99")
    runner(
        ["xclip", "-selection", "clipboard", "-in"],
        input=text.encode("utf-8"),
        env=environment,
        check=True,
        timeout=3,
    )


class ClipboardHandler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path != "/health":
            self.send_error(404)
            return
        self.send_response(204)
        self.end_headers()

    def do_POST(self):
        if self.path != "/clipboard":
            self.send_error(404)
            return

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_error(400)
            return
        if length <= 0 or length > MAX_BODY_BYTES:
            self.send_error(413)
            return

        try:
            text = self.rfile.read(length).decode("utf-8", errors="strict")
            write_clipboard(text)
        except UnicodeDecodeError:
            self.send_error(400)
            return
        except (OSError, subprocess.SubprocessError):
            self.send_error(503)
            return

        self.send_response(204)
        self.send_header("Cache-Control", "no-store")
        self.end_headers()

    def log_message(self, _format, *_args):
        # 粘贴内容可能是账号或密码，端点禁止记录请求与正文。
        return


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 6081), ClipboardHandler).serve_forever()
