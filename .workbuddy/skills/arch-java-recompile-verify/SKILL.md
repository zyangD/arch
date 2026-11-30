---
name: arch-java-recompile-verify
description: arch-center 项目改了 Java 源码（VO/DO/Manager/Controller 等任意 .java）后，用 javac @argfile 只重编译改动文件、重启 8080 服务、并验证「新 class 是否真正生效」+「前端渲染是否正确」的完整流程。适用于：新增/修改后端字段或逻辑后需重启验证、接口返回缺字段怀疑旧 class 未加载、无浏览器时验证前端 DOM 渲染。mvn 不可用；改 Java 必须重启。
agent_created: true
---

# arch-center：改 Java 后重编译 → 重启 → 双层验证

## 何时触发
- 改动任意 `.java`（给 VO 加字段、改 Manager/ServiceImpl 逻辑、新增类等），需要让运行中的服务加载新代码。
- 接口响应「看起来没变化」或缺少新增字段，怀疑 JVM 仍加载旧 class。
- 需要在无浏览器环境下验证前端页面对真实接口 JSON 的渲染（标题格式、按钮可见性、表格行等）。

## 核心铁律
1. **改 Java 必须重启**：JVM 只在启动时加载 class，重编译出 `.class` 后旧进程仍用旧类。判断依据：调接口看新增字段的 key 是否存在——不存在就是旧 class，先重启。
2. **改静态 HTML 不用重启**（但需同步两份 + 硬刷新）：`src/main/resources/static` ↔ `arch-start/target/classes/static`，运行时读 target。改完 `cmp -s` 确认一致。
3. `run7.sh` 的 `-classpath` 已含 5 模块 `target/classes`（arch-start 最前）+ 全部 jar，所以 class 编到「对应模块」的 target/classes 即可被加载，无需手动拷贝。

## 步骤 1：只重编译改动的 .java（javac @argfile，mvn 不可用）
classpath = 5 模块 target/classes + `.compile-tmp/cp.txt`（仅 jar），太长必须写进 argfile（每行一个参数）：
```bash
cd "D:/project/arch-center"
MODS="D:/project/arch-center/arch-start/target/classes;D:/project/arch-center/arch-service/target/classes;D:/project/arch-center/arch-manager/target/classes;D:/project/arch-center/arch-dao/target/classes;D:/project/arch-center/arch-domain/target/classes"
CP="$MODS;$(cat .compile-tmp/cp.txt)"
{
  echo "-encoding UTF-8"; echo "-nowarn"; echo "-cp"; echo "$CP"; echo "-d";
  echo "D:/project/arch-center/arch-domain/target/classes";   # -d = 被改文件所属模块的 target/classes
  echo "arch-domain/src/main/java/.../ApprovalTodoVO.java";
} > .compile-tmp/_arg_dom.txt
"/c/Program Files/Java/jdk1.8.0_45/bin/javac.exe" @.compile-tmp/_arg_dom.txt
```
- 改哪个模块就 `-d` 到哪个模块的 target/classes；多个文件可各写一份 argfile 依次编译（顺序：domain→dao→manager→service→start，被依赖的先编）。
- 中文注释必须 `-encoding UTF-8`；EXIT=0 且 `ls -l --time-style=full-iso <class>` 时间戳更新即成功。
- 详见技能 `spring-requestparam-value` 的编译小节（javac 未加 `-parameters` 的根因）。

## 步骤 2：重启 8080
```bash
# 1) 找占用 8080 的 PID
netstat -ano 2>/dev/null | grep -i 8080 | grep -i LISTENING
# 2) 杀进程（Git Bash：//F 会被 MSYS 路径转换破坏，必须加 MSYS_NO_PATHCONV=1 并用单斜杠）
MSYS_NO_PATHCONV=1 taskkill /F /PID <pid>
# 3) 后台启动（run7.sh 已带 --server.port=8080 与完整 classpath）
cd "D:/project/arch-center" && bash .compile-tmp/run7.sh > .compile-tmp/run7_<tag>.log 2>&1 &
# 4) 轮询日志就绪（约 5~12s，实测有过 9.9s），别固定 sleep
for i in $(seq 1 45); do grep -aq "Started ArchManagerApplication" .compile-tmp/run7_<tag>.log && break; sleep 1; done
netstat -ano 2>/dev/null | grep -i 8080 | grep -i LISTENING   # 见新 PID 即成功
```
- PowerShell 的 `Get-CimInstance`/`Get-NetTCPConnection`/`Stop-Process` 在部分会话里输出为空，优先用上面的 bash 方案。
- 不要只看旧日志文件（如 run7_restart_now.log）判断，它可能是几天前那次启动的；用本次新日志 + 新 PID。

## 步骤 3：登录态验证接口（python urllib，禁用 bash curl）
- context-path=`/ncyz`；登录 `POST /user/login` 表单 `userName`+`password`，**userName 必须是中文姓名**（如"陈思远"/NC_002/654321），传编码 NC_00x 报 99999；学生甲 NC_008/123456。
- 禁用代理 + 保持 Session：`ProxyHandler({})` + `HTTPCookieProcessor(CookieJar())`；`PYTHONIOENCODING=utf-8`；用 `127.0.0.1` 别用 localhost。
- 断言新字段/新逻辑出现在真实响应 JSON 里；需要造数据/核对值时用 managed venv python + pymysql 直连 `ARCH_MANAGER`(root/1234) 查表（确认 bizId→记录存在、字段有值）。

## 步骤 3b：验证状态机/写接口（构造隔离数据 + try/finally 清理）
改了状态流转（如审批 approve/reject 落库状态）时，光看代码不够，应构造测试数据真实调接口再查库：
- **彻底隔离**：所有测试行用统一前缀（如 `ZZTEST`），`DB_ID`/`BIZ_ID`/`INSTANCE_ID` 都带前缀；现有数据 DB_ID 多为随机 hex，不会冲突。用 `try/finally` 在 finally 里按 `LIKE 'ZZTEST%'` 删除所有测试行（含副作用表 `message`/`approval_log`/`approval_task`/`approval_instance` 及业务表），开头也先 cleanup 一次保证幂等。
- **先查列约束**：`information_schema.COLUMNS` 查 `IS_NULLABLE='NO' AND COLUMN_DEFAULT IS NULL` 得必填列；注意短 varchar（如 `relic_info.RELIC_NAME varchar(5)`，中文 3 字节/字，最长 1 字）和唯一索引（如 `uk_relic_code`，多条测试记录要不同 RELIC_CODE）。
- **审批接口**：`POST /approval/reject?taskId=..&opinion=..`（需登录态，且 `task.APPROVER_CODE` = 登录人 userCode，否则报"无权审批该节点"）。构造 `approval_task(STATUS=0 待审批, ROUND=1/2)` + `approval_instance(STATUS/CURRENT_ROUND 对应)` + 业务表行；驳回后同时校验 `approval_instance.STATUS` 与业务表 `STATUS`（`updateBizStatus` 两处都写）。
- **回归对照**：同时测一个不该变的业务类型（如日记仍→5），确认没误伤；再测重新送审接口 `submitInitial`/`submitFinal` 不抛"无法重复提交"。注意这两个接口要求 role=组长/学生，**不能用领队账号**，用学生甲 NC_008/123456。
- 副作用：`notifyApplicant`/`saveLog`/`markTodoRead` 会写 message/approval_log，清理别漏。

## 步骤 4：无浏览器验证前端渲染（Node + 假 DOM 桩）
用 `vm.runInContext` eval 页面内联 `<script>`，stub `fetch` 返回步骤 3 的真实 JSON，stub `document.getElementById`（返回带 innerHTML/textContent/style/classList 的假元素）、`localStorage`、`layer`、`setInterval`，然后断言渲染出的 HTML。
- **坑**：`let`/`const` 是词法绑定，不会挂到 sandbox 对象上（`sandbox.todos === undefined`）。要在同一 context 内用 `vm.runInContext('todos.push(...); render();', sandbox)` 追加数据；`function` 声明才可通过 `sandbox.fnName` 直接调用。
- 断言示例：`innerHTML` 含预期标题、某 class 出现次数、按钮 display 值等。src 与 target 两份各跑一遍，先 `cmp -s` 确认一致。

## 关联
- `@RequestParam` 必须带显式 value、编译/重启细节：`spring-requestparam-value`。
- 登录口径、角色体系、静态两份同步、审批中心标题口径：见项目 `.workbuddy/memory/MEMORY.md`。
- 本次实战样例：遗迹待办标题「探方号 遗迹号 初审/终审」——`ApprovalTodoVO` 加 `relicCode`/`trenchCode`，`ApprovalManagerImpl.listTodo` 对 relic 用 `relicInfoMapper.selectByDbId(bizId)` 回填；`message-center.html` 的 `buildTitleText` 按 `stageLabel.indexOf('终审')===0` 判轮次，遗迹行不再渲染 `.title-sub`。
