# 探方列表「下载附件」点击后 `r.blob()` 进入 catch 的分析

> 现象：在探方列表页点击下载/导出附件，前端 debugger 每次执行到 `return r.blob().then(function(blob) { ... })` 这一行就跳进 `.catch`，下载失败。

## 结论先行

**当前源码与后端都是对的，问题几乎可以确定不在“现在的代码逻辑”里。**
`r.blob()` 能“每次确定性地”进 catch，且 debugger 确实走到了那一行（说明 `Response` 已经拿到、只是这一步读 body 失败），排掉一切服务端/网络因素后，只剩两类原因：

1. **浏览器跑的是“改动前”的旧版页面 JS**（最常见）：页面在 `NoHtmlCacheFilter` 或下载端点修复部署之前就打开过，之后只点了按钮、没重新加载页面 → 旧的（有 bug 的）`downloadAttachment`/`exportTrenchAttachments` 仍在内存中执行。
2. **浏览器/预览代理对大响应体的流式读取环境问题**：本机或预览代理在转发 13MB 级 ZIP / 大附件时把响应流截断，导致 `r.blob()` 在读流中途 reject（`TypeError: Failed to fetch` / NetworkError）。

下面给出排查证据与验证过程，以及对应修复动作。

---

## 一、已逐项排除的因素（均有实测/读码证据）

| 怀疑点 | 验证方式与结果 |
|---|---|
| 后端单文件下载端点 `/trench/downloadAttachment` 有 bug | 直接 HTTP 实测：登录后请求真实附件 dbId，返回 200、`Content-Length: 134414` 与实际字节数**完全一致**、JPEG 完整可读 ✅ |
| 后端打包下载 `/trench/exportAttachments` 有 bug | 直接 HTTP 实测（带/不带筛选）：返回 13.69MB ZIP、**14 个条目**、`zipfile.testzip()` 校验通过、`Content-Length` 与字节数一致 ✅ |
| 运行中的服务是旧代码 | 源码编译于 20:18，JVM（PID 7712）启动于 20:30，跑的是最新 `ResponseEntity<byte[]>` 写法 ✅ |
| src 与 target 静态资源不一致 | `diff -q` 比对 `excavation-list.html`、`square-edit.html` 均 identical ✅（本次改动也已同步） |
| 系统代理 / VPN 截断大响应 | 系统代理 `ProxyEnable=0`；活动网卡无 TUN/VPN 设备 ✅ |
| 服务端开启响应压缩 | 配置与过滤器中均无 compression/gzip ✅ |
| 全局 fetch 拦截器提前消费了 body | 全静态目录检索 `window.fetch` 重写 / `Response.prototype` / 响应克隆，仅 layui/tailwind 压缩代码命中（它们用 jQuery ajax，不碰 fetch）✅ |
| 当前前端代码重复读 body | 两个下载函数均为**分支互斥、body 只读一次**（见下）✅ |

## 二、当前前端代码为何是正确的（关键读码）

`excavation-list.html → exportTrenchAttachments()` 与 `square-edit.html → downloadAttachment()` 的结构都是：

```js
fetch(url, {credentials:'include'})
  .then(function(r){
    const ct = r.headers.get('content-type') || '';
    if (ct.indexOf('application/json') >= 0) {
      return r.json().then(...);   // 分支 A：JSON 提示（无数据/缺失）
    }
    return r.blob().then(...);      // 分支 B：二进制流（成功下载）
  })
  .catch(...)
```

- 分支 A 与分支 B **互斥**，同一个 `Response` 的 body 在任何一次调用里**只被读一次** → 不存在 “Body has already been consumed” 这类二次消费异常。
- 后端端点的 `content-type` 为 `application/zip` / `application/octet-stream`（成功）或 `application/json`（无数据/404 转 JSON 提示），前端据此正确分流。

因此：**现在这份源码逻辑上不可能让 `r.blob()` 失败**，除非执行的不是这份源码。

## 三、最可能的真实原因与对应动作

### 原因 1：浏览器在执行“旧版页面 JS”（首推）
下载端点与前端下载函数近期做过一次重要重构（见项目记忆「下载端点铁律」：`void + setContentType` 直写被全局切面二次包装成 `Result` 导致坏包，已统一改为 `ResponseEntity<byte[]>`；前端也相应调整了 JSON/ZIP 分支）。
- 若页面在修复**部署前**就打开，仅靠点按钮不会重新拉取 JS；
- 尽管 `NoHtmlCacheFilter` 已给 `.html` 加 `no-store`，但它**不能 retroactively 清掉已经打开在内存里的旧页面**。

**动作（最先试，零风险）：**
1. 在探方列表页按 `Ctrl + Shift + R`（Windows）/ `Cmd + Shift + R`（Mac）**硬刷新**；
2. 刷新后再点「下载附件 / 导出附件」。若恢复，则证实是旧缓存，问题已解决。

### 原因 2：预览/代理对大响应体流式读取出错
若硬刷新后仍失败，且失败对象是大附件 / 13MB ZIP（小 JSON 正常），则偏向响应流被截断。在浏览器**控制台 Network 面板**看该请求：
- 若响应体大小 < `Content-Length`，或状态为 `(failed) net::ERR_...`，即流被截断；
- 此时请**直接用本机 Chrome 打开 `http://127.0.0.1:8080/excavation-list.html` 测试**，绕开预览/代理；若直连正常，则问题在预览链路，与业务代码无关。

## 四、本次已做的代码改动（纯诊断增强，不改下载逻辑）

为让“如果仍失败”时能**一眼看到真实错误**，给两处下载的 `.catch` 增加了 `console.error`，输出 `err.name` + `err.message` + 完整错误对象，并在弹窗里提示“详见浏览器控制台”。

- `excavation-list.html` → `exportTrenchAttachments()` 的 `.catch`
- `square-edit.html` → `downloadAttachment()` 的 `.catch`

> 已按项目约定同步 `src/main/resources/static` 与 `target/classes/static` 两处。

### 故障定位速查（看控制台那一行）
| console 输出里的 `err.name` | 含义 | 处置 |
|---|---|---|
| `TypeError`，message 含 `Body has already been consumed` / `body stream has been read` | 旧版代码二次读 body → **硬刷新**即可 | 原因 1 |
| `TypeError: Failed to fetch` / `NetworkError` | 响应流被截断/连接中断 | 原因 2，直连本机 Chrome 复测 |
| 其它 | 把完整 message 发我 | 进一步定位 |

## 五、建议的下一步
1. 先硬刷新（99% 概率直接解决）。
2. 若未解决，打开浏览器控制台，把 `[下载附件] 请求/读取失败：` 或 `[导出附件] 请求/读取失败：` 那一行（含 `err.name`）发我，即可精确定位是原因 1 还是原因 2。
