---
name: arch-frontend-field-length-validation
description: This skill should be used when adding database-column-length-based field validation to a frontend form page in the arch-center Spring Boot project (e.g. square-edit.html, relic-list.html, relic-edit.html). It enforces that user input cannot exceed the corresponding MySQL varchar column length, showing an in-dialog warning instead of silently truncating.
agent_created: true
---

# 前端字段长度校验（按数据库列长）

为 arch-center 项目的静态 HTML 表单页添加「按数据库 varchar 列长」的前端输入校验。
效果：输入框实时告警「该字段最多输入 N 个字，已超出 M 个字」并加红框（不显示实时字数计数）；
提交前若仍有超限字段则聚焦该字段并 `layer.msg` 拦截，阻断保存。

适用触发语：「对某某页面能输入的字段加长度校验」「录入时按数据库字段长度校验」「字段超长提示」。

## 关键约定（务必遵守）

- 静态资源有两份，必须同步：`arch-start/src/main/resources/static/<page>.html`
  与 `arch-start/target/classes/static/<page>.html`。改完用 `cp` 同步，浏览器硬刷新即生效（纯前端，无需重启 IDEA）。
- MySQL `ARCH_MANAGER`（root/1234，utf8mb4）中 `varchar(N)` 按**字符**计（一个汉字 = 1），
  故 JS `el.value.length` 与 DB 上限 1:1 对应，无需按字节换算。
- `year(numeric)` 数值列、`<select>` 下拉框（如所属探方）**不参与**长度校验。
- 只读字段（如年度/工作区域/所属探方/发掘者）仅以 input 样式区分，不参与校验。

## 工作流程

### 1. 取权威列长
用 managed venv 的 python + pymysql 直连 `ARCH_MANAGER`，`DESCRIBE <表名>` 取 varchar 长度。
脚本要用 Write 工具写绝对 Windows 路径再运行（Git Bash 下 heredoc 路径会被错误改写）。
已知长度见 `references/column-lengths.md`（relic_info / trench 各表）；若表有变动以 live DESCRIBE 为准。

### 2. 标记可编辑字段
在目标页找出所有可编辑的 input/textarea（排除 readonly 与下拉框），建立
`DOM name 属性 → DB 列名 → 列长` 的映射。

### 3. 加 CSS
编辑页 input 类为 `.nc-input`/`.nc-textarea`；弹窗（layer 弹出）为 `.nc-modal-input`/`.nc-modal-textarea`。
在 `<style>` 内追加：
```css
.nc-warn{display:none;font-size:12px;color:var(--c-danger);margin-top:5px;font-weight:600;}
.<input-class>.over{border-color:var(--c-danger);background:#fff4ee;}
```

### 4. 改 HTML
对每个可编辑字段，去掉原本静默截断的 `maxlength`（以便触发实时告警），改为：
```html
<input class="<input-class>" name="<name>" oninput="checkXxxLen(this)">
<span class="nc-warn" id="warn_<name>">该字段最多输入 N 个字</span>
```
textarea 同样加 `oninput` 与 warn span。年代(era) 字段特殊：用 `inputmode="numeric" maxlength="4"` +
`oninput="checkXxxEra(this)"` + 专用告警文案「年代须输入4位数字（如2026）」（4 位数字业务规则，即便 DB 列实际更宽）。

### 5. 加 JS
```javascript
const xxxFieldMaxLen={ name:5, plan:10, /* ... DOM name → 列长 ... */ };
const xxxFieldLabel={ name:'遗迹名称', /* ... DOM name → 中文名 ... */ };
function checkXxxLen(el){
  const max=xxxFieldMaxLen[el.name]; if(!max) return;
  const warn=document.getElementById('warn_'+el.name); const len=el.value.length;
  if(warn){ if(len>max){ warn.style.display='block'; warn.textContent='该字段最多输入 '+max+' 个字，已超出 '+(len-max)+' 个字'; el.classList.add('over'); }
    else { warn.style.display='none'; el.classList.remove('over'); } }
}
function checkXxxEra(el){ /* el.value.replace(/\D/g,'').slice(0,4) 过滤非数字截断4位；不足4位且非空则告警 */ }
function resetXxxWarnings(){ /* 遍历 maxLen 移除 .over 并隐藏 warn；era 单独复位 */ }
function validateXxxFields(){
  for(const k in xxxFieldMaxLen){ const fld=document.querySelector('[name="'+k+'"]'); const v=fld?fld.value:'';
    if(v.length>xxxFieldMaxLen[k]){ checkXxxLen(fld); fld.focus(); layer.msg('「'+xxxFieldLabel[k]+'」内容过长，最多可输入 '+xxxFieldMaxLen[k]+' 个字符',{icon:0}); return false; } }
  /* era 4 位校验：非空且 !/^\d{4}$/.test 则 checkXxxEra+focus+msg 拦截 */
  return true;
}
```

### 6. 接线
- 提交函数（如 `saveAndBackToList` / `submitRelicForm`）开头、`collectEditablePayload()` 之前调用 `if(!validateXxxFields()){ return; }`。
- 详情加载回填前（如 `applyDetail` / `openRelicModal`）调用 `resetXxxWarnings()` 清掉上次残留红框/告警。

### 7. 同步 + 验证
`cp` 源文件到 target/classes/static 对应路径；用浏览器硬刷新（地址栏回车会读缓存，旧 .html 跳过拦截器）。
可用 `preview_url` 打开页面试超长输入是否告警、保存是否被拦截。

## 易错点
- 只改 src 不 cp target → 服务器仍吐旧页面。
- 用 maxlength 静默截断时「超出」分支永不触发，告警失效——务必移除 maxlength（era 除外）。
- era 的 4 位规则是业务约束（DB ERA 实为 varchar(10)）；库内旧数据若非 4 位，编辑保存会被拦截，与新增对话框一致。
- Git Bash 下运行 pymysql 脚本：路径用 `cd <dir> && python script.py`，或 Write 绝对路径脚本；heredoc 写文件会被路径改写坑。
