---
name: mockup-to-project-page
description: 将 modao/Tailwind 原型 HTML 复刻为 arch-center 项目真实页面（本地资源、真实后端数据）。当用户给出 Downloads 下的原型 HTML 并要求"在项目里生成该页面效果代替/接入"时使用。
---

# 原型页 → arch-center 真实页面 复刻流程

用户常提供 `C:/Users/.../Downloads/*.html`（modao 原型：Tailwind CDN + iconify CDN + 模拟数据），要求"在项目中生成该页面效果代替"。本工程**禁止外网 CDN、静态资源必须本地化**（`static/lib/`），且用 layui + 本地 iconify。

## 关键铁律
1. **不要引入 Tailwind / 任意外网 CDN**。用项目既有本地资源：`lib/layui.css`、`lib/layui.js`、`lib/iconify-icons.js`、`lib/iconify-icon.min.js`（iconify web component 本地可用，`<iconify-icon icon="lucide:xxx">` 直接生效）。
2. 视觉用**手写 CSS + CSS 变量**复刻暖色/主题，不要照搬 Tailwind 类名。
3. 数据接**真实后端**，不要保留原型的 mock 数组。先用接口核实字段再写渲染。

## 定位入口（免改导航）
- 项目页面集中在 `arch-start/src/main/resources/static/*.html`，无后缀访问路径登记于 `arch-start/.../common/constant/PageConstants.java` 的 `PAGES`，并由 `WebMvcConfig` 视图控制器转发到 `.html`。
- 多数页共享同一侧边栏，入口靠 `<a href="某路径">`。**替换目标 html 即生效**，通常无需改其它页导航。
- 改静态文件须双向同步：`src/main/resources/static/...` ↔ `target/classes/static/...`（运行时读 target/classes）。

## 复刻步骤
1. **解析原型**：读 HTML，提炼 布局（侧栏/头部/统计卡/筛选/表格/弹层）、配色（提主色板成 CSS 变量）、交互（筛选、详情、通过/驳回、标已读）、数据字段（原型的字段名往往与后端不同）。
2. **核 backend 字段**：用 `python`(managed venv) + pymysql 或已登录会话 `fetch` 对应接口，打印 `list[0]` 的 keys，确认映射。`arch-center` 接口成功码 `code==='00000'`，上下文路径 `/ncyz`。
   - 审批类：`/approval/todoList`、`/approval/doneList`、`/approval/approve`、`/approval/reject`、`/approval/detail`；VO 常见字段 taskId/bizType/bizTypeName/bizId/applicantName/stageLabel/status/statusName/createTime。
   - 消息类：`/message/list`、`/message/markRead`、`/message/markAllRead`、`/message/unreadCount`。
3. **写页面**：保留项目标准侧边栏（与兄弟页一致）；主体复刻原型视觉；JS 用 `fetch(..., {credentials:'include'})` 拉真实数据并渲染；字段缺失时做**合理映射并在代码注释说明**（如后端无"紧急程度"，按 stageLabel 含"终审"→较急）。
4. **同步与校验**：
   - `cp src/.../x.html target/classes/static/x.html`
   - `node --check`：用 python 正则抽取内联 `<script>`（无 `src=`）写为临时 .js 再跑 `node --check`（路径见 runtime 说明：`C:/Users/.../binaries/node/versions/22.12.0/node.exe`）。
5. **验证**：服务器在 8080（项目用 run7.sh 或 IDEA 启动，读 target/classes）。**注意**：未登录访问页面路径会被 `LoginInterceptor` 302 到登录页——验证页面须先 `POST /user/login`（userName=显示名, password=654321）拿会话 cookie 再 `GET` 页面，确认返回新内容（体积/标记匹配）。

## 常见坑
- 未登录 fetch 页面返回的是登录页 HTML，别误判"页面没更新"。
- 后端字段是 camelCase（lombok @Data + Jackson 默认），如 `createTime`、`updateTime`，不要按 snake_case 取。
- iconify 用本地 `lib/iconify-icons.js`（图标数据）+ `lib/iconify-icon.min.js`（运行时）；缺其一图标不显示。
- "本月已处理"等统计：后端无现成计数时，拉列表在客户端按当月过滤（如 `String(t).indexOf('YYYY-M')===0`）。
