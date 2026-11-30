---
name: layui-dialog-content
description: Fix layui type:1 (page-layer) dialog that does not show when opened from a hidden template node — use HTML-string content instead of a cloned/detached DOM node, and scope value reading to the live layer node.
---

# layui type:1 对话框不显示的修复模式（arch-center 探方/遗迹编辑页等）

## 适用场景
- 用 layui `layer.open({type:1, content: ...})` 打开一个「页面层」对话框。
- 对话框内容取自页面里一个**隐藏模板**（如 `<div id="entry-modal" class="nc-modal">`，且 `.nc-modal{display:none}`）。
- 现象：点击「新增/编辑」按钮后**对话框完全不显示**（或只在第一次显示、关闭后再次打开就空了）。

## 根因
arch-center 用的是 layui 2.9.16，内置 jQuery。常见两种错误写法都会出问题：

1. **传游离的克隆 DOM 节点**：`const clone = document.getElementById('entry-modal').cloneNode(true); layer.open({content: layui.$(clone)})`
   - layui 对「对象/DOM 节点」内容会把它 `.wrap()` 进弹层并 `.show()`，但传一个**脱离文档的克隆节点（detached clone）**时行为不稳定，弹层经常不渲染。
2. **直接传文档里的真实节点**：`layer.open({content: $('#entry-modal')})`
   - layui 会把这个节点**移动**进弹层；关闭弹层后该节点被带走（脱离文档），第二次打开时 `$('#entry-modal')` 取到的是游离节点 → 内容空。

## 正确做法（字符串内容 + 作用域到真实弹层节点）
1. 先把隐藏模板里的动态内容填好（如 `$('entry-fields').innerHTML = buildEntryFields(...)`）。
2. **取模板的 outerHTML 作为字符串**传给 `content`，并：
   - 去掉外层 `id`（避免与隐藏模板重复 id）：`html.replace(/\sid="entry-modal"/,'')`
   - 给 `.nc-modal` 注入内联 `style="display:block"`，**覆盖模板默认的 `display:none`**：`html.replace('class="nc-modal"','class="nc-modal" style="display:block"')`
   - 传 `content: html`（字符串）。layui 会**直接把字符串插入弹层**，渲染稳定、可反复打开。
3. 打开后拿到弹层里**真实渲染的节点**，供取值/校验/聚焦作用域使用：
   ```js
   const idx = layer.open(layerCfg);
   const layero = document.getElementById('layui-layer' + idx);
   activeEntryModal = layero ? layero.querySelector('.nc-modal') : null;
   ```
4. 所有「读值/长度校验/聚焦报错」函数都用 `const root = activeEntryModal || document;` 再 `root.querySelector('#entry-fields [name="f_'+ci+'"]')`。由于作用域到弹层节点，即使页面里存在同 id 的隐藏模板副本，`querySelector` 也只查弹层内，不会读错。

## 保留的配套修复（防重复提交）
- `submitEntry` 开头加 `entrySubmitting` 在途锁：发起 fetch 前置 `true` 并 `btn.disabled=true`，`.finally` 中解锁，避免连点造成重复入库。
- `closeEntryModal` 只做 `activeEntryModal=null; layer.closeAll('page');`（无需再把节点还原，因为字符串内容每次都是新副本）。

## 注意
- 沙箱 Maven 损坏无法编译，**仅前端静态文件可改**；改完必须同步 `src/main/resources/static ↔ arch-start/target/classes/static`，浏览器硬刷新（必要时重启 Spring Boot 进程）。
- 改完用 node 抽取内联 `<script>` 跑 `new Function(src)` 做语法校验；检查 `layui.$(clone)` 已不存在、`tpl.outerHTML` / `layero.querySelector` 已就位。
- 重复 id（`#entry-fields`、`warn_*`）在弹层打开期间会暂时存在两份，**务必作用域查询**，不要依赖全局 `getElementById`。
