# 开发自检工具

## check_responsive.js —— 页面响应式（屏幕自适应）自检

**用途**：新增或修改页面后跑一遍，快速发现遗漏的屏幕自适应处理。

**用法**

```bash
node tools/check_responsive.js arch-start/src/main/resources/static/relic-edit.html
# 可传多个文件
node tools/check_responsive.js arch-start/src/main/resources/static/*.html
```

**检查项**

| # | 检查内容 | 级别 |
|---|---|---|
| 1 | `<meta name="viewport">` 是否存在 | 必须修 |
| 2 | 是否有 `@media` 断点；是否含 ≤900px 的主断点 | 必须修 / 建议确认 |
| 3 | 固定像素宽度（≥480px 且不在断点内） | 必须修 / 建议确认 |
| 4 | `<table>` 是否有 `overflow-x:auto` 滚动容器包裹 | 必须修 |
| 5 | flex/grid 等分列（`repeat(N,1fr)`）是否缺 `minmax` 或断点降列 | 建议确认 |
| 6 | `position:fixed` 元素（移动端易错位） | 建议确认 |

**退出码**：有"必须修"问题时返回 1，否则返回 0。可直接接进 CI。

**本项目响应式约定**

- 主断点统一用 `@media(max-width:900px)`（现有 square-edit / relic-edit 均如此）
- 表格/矩阵类内容：外层 `overflow-x:auto` + 表格 `min-width`，窄屏横向滚动
- 栅格布局：`repeat(auto-fill/auto-fit,minmax(XXXpx,1fr))`，或在断点内降列
- 窄屏（≤560px）进一步收紧内边距、按钮整行排列
