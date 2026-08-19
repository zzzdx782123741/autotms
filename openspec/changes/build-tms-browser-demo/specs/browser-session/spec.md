# 浏览器会话规格

## Requirements

### Requirement: 隔离的真实浏览器登录

系统 SHALL 为每个外部系统账号创建独立浏览器会话，浏览器 MUST 运行在可视 Chromium 环境中，并通过 noVNC 将连续键鼠操作转发给浏览器操作系统。

#### Scenario: 用户启动登录

- GIVEN 用户已创建外部系统配置
- WHEN 用户点击“去登录”
- THEN 系统创建或恢复该配置专属的浏览器 Pod
- AND 返回带过期时间的一次性 noVNC 访问地址
- AND 账号密码不得进入业务 API 请求体或业务日志

### Requirement: 验证码由用户本人处理

系统 MUST NOT 自动打码、破解验证码、伪造设备指纹或自动提交验证码。

#### Scenario: 页面出现滑块验证码

- GIVEN 远程浏览器显示滑块验证码
- WHEN 用户在 noVNC 画面中拖动滑块
- THEN 鼠标轨迹由远程桌面连续传入真实浏览器
- AND 业务后端不得生成或修改该轨迹

### Requirement: 混合生命周期

系统 SHALL 默认使用按需模式，并允许单个外部系统配置切换为常驻模式。

#### Scenario: 按需模式登录完成

- GIVEN 配置的运行模式为 ON_DEMAND
- WHEN 登录完成且 30 分钟保活期结束
- THEN 系统停止浏览器 Pod
- AND 保留该配置的加密浏览器档案

#### Scenario: 常驻模式登录完成

- GIVEN 配置的运行模式为 ALWAYS_ON
- WHEN 登录完成
- THEN 浏览器 Pod保持运行
- AND 健康检查失败时允许重建并重新挂载浏览器档案

### Requirement: 自动建议常驻

系统 SHALL 在最近 7 天内记录到至少 3 次“浏览器重启后登录失效”时，将该配置标记为建议常驻，但 MUST NOT 自动改变用户选择。

### Requirement: 单写者约束

同一外部系统配置的浏览器档案 MUST 在同一时间只被一个登录或采集 Pod 写入。

### Requirement: 网络访问安全

系统 MUST 拒绝非 HTTP(S) URL、localhost、环回地址、链路本地地址、云元数据地址、私网地址和 Kubernetes 内部域名，并在每次跳转前重新校验解析结果以防止 DNS 重绑定。
