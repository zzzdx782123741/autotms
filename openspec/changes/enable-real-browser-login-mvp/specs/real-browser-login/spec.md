# 真实远程浏览器登录需求

## Requirement: 共享真实浏览器

系统 MUST 在 `shared` 运行时中返回真实 noVNC 地址，MUST NOT 返回本地模拟登录页面。

### Scenario: 打开真实登录页

- GIVEN 已配置一个 HTTPS 外部系统登录 URL
- WHEN 用户启动远程登录会话
- THEN 后端通过共享 Chromium 的 CDP 打开该 URL
- AND 返回同源 `/browser/vnc.html` 地址

## Requirement: 最小访问保护

系统 MUST 使用控制台登录 Session 保护 `/browser/` HTTP 与 WebSocket 入口。

### Scenario: 未登录访问

- WHEN 未登录用户请求 `/browser/`
- THEN Web 层拒绝请求

## Requirement: MVP 边界透明

系统 MUST 明确标识真实远程登录与样例采集的边界，不得把样例采集描述成真实第三方采集。

## Requirement: 中文浏览器体验

系统 MUST 为共享 Chromium 安装简体中文语言包，并以 `zh-CN` 语言和首选语言启动；noVNC 页面也 MUST 默认选择简体中文。

### Scenario: 客户打开远程浏览器

- WHEN 客户进入远程登录页
- THEN Chromium 和 noVNC 控件默认显示简体中文
- AND 网站语言协商优先使用简体中文

## Requirement: 本地文字粘贴到远程输入框

系统 MUST 提供不依赖 HTTPS Clipboard API 的本地文字粘贴入口，并通过浏览器容器内 UTF-8 X11 剪贴板与 noVNC 原生粘贴快捷键把文字输入远程桌面当前焦点。

### Scenario: 粘贴账号或验证码

- GIVEN 客户已将远程网页输入框置于焦点
- WHEN 客户把本机文字粘贴到辅助输入框并点击“一键粘贴到远程输入框”
- THEN 文字通过浏览器内同源消息发送给 noVNC
- AND 同源鉴权端点将 UTF-8 文字写入浏览器容器的 X11 剪贴板
- AND noVNC 向当前焦点发送原生粘贴快捷键
- AND 文字不经过业务 API、不落盘且不记录日志
- AND 控制台只在剪贴板写入成功且 noVNC 完成按键发送后提示已发送，并要求客户确认远程输入框内容

## Requirement: 远程画面完整展示

系统 MUST 让远程画面容器与 1440×900 虚拟桌面保持相同比例，并 MUST 让 Chromium 窗口覆盖虚拟桌面可用区域。

### Scenario: 打开远程登录页

- WHEN 客户打开远程登录页
- THEN noVNC 画面不因固定高度产生额外黑边
- AND Chromium 页面不因最大化参数失效只占据部分桌面

## Requirement: 登录后配置运单页

系统 MUST 允许创建系统时暂不填写运单页 URL，并 MUST 在用户完成真实登录后提供运单页 URL 配置入口。

### Scenario: 登录后保存运单页 URL

- GIVEN 客户已在远程 Chromium 中完成登录并打开运单页
- WHEN 客户点击“完成登录”
- THEN 系统确认浏览器会话并进入采集配置页
- AND 客户可以填写并保存当前运单页 URL

## Requirement: 从远程浏览器取回当前网址

系统 MUST 在完成登录时通过 Chromium CDP 读取当前活动标签页地址，并 MUST 把读取结果自动带入运单页 URL 配置。

### Scenario: 读取并带入运单页网址

- GIVEN 客户已在远程 Chromium 中打开运单页
- WHEN 客户点击“完成登录”
- THEN 浏览器运行时通过受信任的 CDP 端点读取当前活动 HTTP(S) 标签页 URL
- AND 运单页 URL 输入框自动预填该地址
- AND 系统不得记录 URL 中可能存在的查询参数
