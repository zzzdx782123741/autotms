FROM debian:bookworm-slim

ENV DEBIAN_FRONTEND=noninteractive \
    DISPLAY=:99 \
    PROFILE_DIR=/browser-profile \
    BROWSER_RUNTIME_HOME=/tmp/browser-runtime \
    START_URL=about:blank

RUN apt-get update \
    && apt-get install -y --no-install-recommends chromium chromium-l10n xvfb x11vnc novnc websockify ca-certificates fonts-noto-cjk \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --uid 10001 --create-home --shell /usr/sbin/nologin browser \
    && mkdir -p /browser-profile /tmp/.X11-unix \
    && chown -R browser:browser /browser-profile /tmp/.X11-unix

# Debian Chromium 只在 loopback 暴露 DevTools；用容器内 TCP 转发提供给集群内 API Service。
RUN apt-get update \
    && apt-get install -y --no-install-recommends socat xclip \
    && rm -rf /var/lib/apt/lists/*

COPY entrypoint.sh /opt/tms-browser/entrypoint.sh
COPY tms-novnc-bridge.js /usr/share/novnc/app/tms-novnc-bridge.js
COPY tms-vnc-actions.js /usr/share/novnc/app/tms-vnc-actions.js
COPY tms_clipboard_server.py /opt/tms-browser/tms_clipboard_server.py
RUN chmod 0555 /opt/tms-browser/entrypoint.sh /opt/tms-browser/tms_clipboard_server.py \
    && sed -i 's|</body>|<script type="module" src="app/tms-novnc-bridge.js"></script></body>|' /usr/share/novnc/vnc.html

USER 10001:10001
EXPOSE 6080 6081 9222
ENTRYPOINT ["/opt/tms-browser/entrypoint.sh"]
