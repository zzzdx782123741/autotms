import unittest

from tms_clipboard_server import write_clipboard


class ClipboardServerTest(unittest.TestCase):
    def test_writes_exact_utf8_bytes_to_x11_clipboard(self):
        calls = []

        def fake_run(command, **kwargs):
            calls.append((command, kwargs))

        write_clipboard("客户账号-A13800138000", runner=fake_run, display=":99")

        self.assertEqual(calls[0][0], ["xclip", "-selection", "clipboard", "-in"])
        self.assertEqual(calls[0][1]["input"], "客户账号-A13800138000".encode("utf-8"))
        self.assertEqual(calls[0][1]["env"]["DISPLAY"], ":99")
        self.assertTrue(calls[0][1]["check"])


if __name__ == "__main__":
    unittest.main()
