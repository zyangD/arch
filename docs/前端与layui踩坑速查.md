# 前端 / layui / 前后端联调 踩坑速查

> 从 MEMORY.md 迁出的密集技术细节。原 MEMORY.md 仅保留指针，避免文件超限被截断。
> 仍生效的 ★ 条目在 MEMORY.md 有简版；本文是展开版。

## 一、layui 弹窗

| # | 坑 | 正确做法 |
| --- | --- | --- |
| 1 | ★弹窗是**模板副本**（id 与隐藏模板重复），直接 `q('#id')` 会拿到隐藏那个 | `document.getElementById('layui-layer'+idx).querySelector('.nc-modal')` + `q(id)` |
| 2 | ★`layer.style` 无效 | 直接改 `layero.style.width/height/top/left` |
| 3 | ★★`layer.confirm(..., function(idx){...})` 的 `idx` 是**弹层索引（≥1）**，不是按钮索引 | 禁止写 `if(idx!==0) return`（曾致 artifact/bone/card/trench-artifact 删除全部失效）；点"确定"直接执行业务；关框用 `layer.close(idx)` |
| 4 | ★测自然高度 | 先 `height='auto'; overflow='hidden'`，再读 `scrollHeight` |
| 5 | ★事件绑定 | document 级委托 + `closest()` |
| 6 | ★隐藏模板 | `display:none` |

## 二、无头浏览器验证（headless Edge + CDP）

```
--headless=new --remote-debugging-port=9333 --no-sandbox
```

| 项 | 要点 |
| --- | --- |
| 新建标签页 | `/json/new?url` 必须用 **PUT** |
| 截图 | `Page.captureScreenshot` 返回 base64，落盘为 png |
| 元素定位 | 限定 `.layui-layer .nc-modal`，避免命中隐藏模板 |
| 缓存 | `Network.setCacheDisabled` + 全新 profile 目录 |
| Python 依赖 | `websockets` 在默认 venv：`C:\Users\zhuozhuo\.workbuddy\binaries\python\envs\default\Scripts\python.exe` |

**纯截图（不需交互）**：
```bash
msedge --headless --screenshot=out.png --window-size=W,H file://...
```
★预览页用「复制 html 再替换 body」的方式做。

**jsdom 限制**：jsdom 无布局引擎，**元素尺寸必须真实浏览器验证**。
★测高度时：测试页放 `static/` 下、`--no-sandbox`，测完删页。

## 三、角色注入（前端验证的前提）

角色**存在 localStorage**，不是 Cookie：

```
nanchenCurrentRole
nanchenCurrentUserCode
```

★必须先 `setItem` 再导航到目标页，否则页面按未登录渲染。

## 四、测试数据与断言

- ★测试数据**取源 Excel**，勿手写（避免口径漂移）
- ★**逐值断言**，不要只断言行数
- ★区分 JS 与 Python 的数值语义（Python 的 `Decimal` / JS 的 `Number`）
- ★表格结构改动后，逐列比对 `getBoundingClientRect().left` 验证列对齐

## 五、探方编辑页的已知"非 Bug"现象

★探方编辑页三个统计表弹窗（**陶片数量 / 陶片重量 / 器型**）**不显示「导入文件」按钮**：
- 模板 `style=display:none`
- 三个 `trench-pottery-*.js` 的 `updateWordDownloadButtons` 恒隐藏

**勿再当成只读 bug 去"修复"。** 出土器物登记表弹窗**仍保留**导入按钮。

## 六、探方压缩包导出

端点：`/trench/export` → `TrenchInfoServiceImpl.exportCombinedZip`

产物结构：
```
探方编号/
├── 登记模块/          12 个登记项 Word（含砖瓦登记 regType=8）
│                     与页面「下载Word登记表」同模板同内容，无数据则跳过
│                     （旧 9 个 xls 登记模块仅作无动态文档时的回退）
└── 统计表/            动态生成的统计表 docx（含出土器物登记表）
```

实现要点：service 层生成 `Map<entryName, bytes>` → manager 层写 ZIP。

## 七、遗迹侧已知约束

- ★遗迹页原本无表格基础设施，数据表从零搭建（参考探方侧实现）
- ★保存流程：主表 `updateRelicInfo` 全字段覆盖 + 跳 `relic-list`；
  **子表必须走独立接口**，绝不并入 `collectEditablePayload()`
- ★`fileType` 取值错位（探方/遗迹不同）：

  | 登记项 | 探方 | 遗迹 |
  | --- | --- | --- |
  | 陶片重量 | 4 | 5 |
  | 器型 | 5 | 6 |
  | 出土器物 | 2 | 3 |
  | 影像 | 6 | 9 |

- `subType` 白名单仅 `ft=9/10`
- 层位 `OPEN_LAYER` 为 `varchar(20)` 自由文本
- 权限链：`TRENCH_CODE` → `LEADER_CODE`
- 审批 `bizId`：探方用 `TRENCH_CODE`，遗迹用 `DB_ID`；子表关联键 `RELIC_CODE`
- `esc` / `$` / `ensureLayer` / `layer弹窗` / `isDataOwner` 两个页面**逐字相同**
