# 技术设计

1. `CollectionController` 获取外部系统及其运单页 URL，把真实页面读取交给 `BrowserRuntime`。
2. `SharedBrowserRuntime` 从受信任 CDP `/json/list` 找到 URL 匹配的标签页，通过 Java 21 原生 WebSocket 调用 `Runtime.evaluate`。
3. 固定只读表达式只访问 `document` 与同源 iframe，定位 `.tk-light-table > .el-table`，读取顶层表头和顶层第一页行；不执行点击、表单提交或任意用户脚本。
4. 提取结果最多 100 行、每个字段最多 2000 字符；页面未加载时短暂重试，结构不匹配则明确报错。
5. 归一化规则：`任务信息` 中的 `ID` 映射为 `运单号`、其中的状态映射为 `状态`、`承运商名称` 映射为 `承运商`；其他字段原样保存在 `rawPayload`。
6. `DemoBrowserRuntime` 与尚未实现读取的运行时明确抛出“不支持真实归集”，生产链路不得返回样例。

## 风险与验证分级

- 高风险：真实/假数据来源、只读边界、唯一键。使用 RED/GREEN 单元测试、完整后端测试和真实已登录页面验收。
- 中风险：CDP WebSocket、iframe/表格结构和行数限制。使用解析测试、真实浏览器第一页冒烟。
- 低风险：按钮与提示文案。使用现有前端测试与构建，不增加截图回归。
