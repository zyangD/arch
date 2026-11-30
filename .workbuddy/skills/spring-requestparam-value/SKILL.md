---
name: spring-requestparam-value
description: 本项目（arch-center）用 JDK1.8+裸 javac 编译且未加 -parameters，所有 @RequestParam 必须写显式 value，否则运行期报 "Name for argument of type [java.lang.String] not specified, and parameter name information not found in class file either."。本技能用于新增/修改 Spring MVC 控制器方法时规避该坑，并覆盖编译与重启流程。
---

# Spring @RequestParam 必须带显式 value

## 适用范围
- 任何给 `arch-start` 下 web 控制器（`*Controller.java`）的 `@RequestParam` 参数改动或新增。
- 报错特征（HTTP 500 或全局异常处理后的 JSON）：
  `Name for argument of type [java.lang.String] not specified, and parameter name information not found in class file either.`

## 根因
1. 项目用 `C:/Program Files/Java/jdk1.8.0_45/bin/javac.exe` 经 `.compile-tmp/arg_*.txt`（`@argfile`）编译，**未带 `-parameters`**，产物 class 不含形参名。
2. 当 `@RequestParam` 写成裸形式（无显式 `value`/`("...")`）时，Spring `RequestParamMethodArgumentResolver` 在 class 文件里找不到形参名 → 抛上述错。
3. 注意：未登录时该错误常被登录拦截器（返回 401 A0001）提前挡住，**只有登录后请求真正进入控制器方法才会触发形参解析报错**。所以验证时务必用登录态。

## 规则（必须遵守）
- 写 `@RequestParam("bizId") String bizId`，或 `@RequestParam(value = "pageNum", defaultValue = "1") long pageNum`。
- 凡 `@RequestParam` 一律带显式 `value`（与 RelicController/TrenchController/UserController 既有写法一致），**禁止裸写** `@RequestParam String x` / `@RequestParam(required=false) X y` / `@RequestParam(defaultValue="1") long z`。
- 改动后做一次全量扫描：`grep` 所有 `@RequestParam`，确认每个都含 `value=` 或 `("`。

## 编译（沙箱 Maven 损坏，走 javac @argfile）
1. 复制现有 argfile：`cp .compile-tmp/arg_trench_web.txt .compile-tmp/arg_<name>.txt`
2. 把文件末尾的 `.../TrenchController.java` 那行替换为本次要编译的源文件（可多行并列）。argfile 里已含 `-d D:/project/arch-center/arch-start/target/classes` 与完整 classpath，产物直接落到运行时 classpath。
3. 编译：`"/c/Program Files/Java/jdk1.8.0_45/bin/javac.exe" @.compile-tmp/arg_<name>.txt`（EXIT=0 且无报错即成功；class 时间戳更新即生效）。

## 重启（让新 class 生效）
- **改完 Java 必须重启**：运行中的 JVM 只加载启动时的 class，仅把 `.class` 重编译到 `target/classes` 不够，旧进程仍用旧类。典型征兆是接口响应里**连新增字段的 key 都没有**（如给 VO 加了字段但 JSON 中不存在），此时先重启，别急着怀疑代码写错。
- 运行进程：`bash .compile-tmp/run7.sh` 是 bash 父进程，真正持有 8080 的是其 java 子进程（PID 不同）。
- 杀进程：`Get-NetTCPConnection -LocalPort 8080` 拿 **OwningProcess（java 子进程 PID）** 后 `Stop-Process -Id <该PID> -Force`；只杀 bash 父进程会导致 java 子进程成孤儿继续占端口。若该 PowerShell 命令输出为空/不生效，改用 Git Bash：`netstat -ano | grep 8080 | grep LISTENING` 取 PID，再 `MSYS_NO_PATHCONV=1 taskkill /F /PID <pid>`（直接写 `//F //PID` 会被 MSYS 路径转换破坏，报"无效参数/选项"）。
- 启动：`cd .compile-tmp && bash run7.sh > app_restart_<tag>.log 2>&1`（后台，run7.sh 已带 `--server.port=8080` 与完整 classpath）；约 5~12s（实测有过 9.9s）后见 8080 LISTENING，且日志出现 `Started ArchManagerApplication` 即成功。用日志轮询判就绪，不要固定等 25s。

## 验证（务必登录态）
- 登录：POST `/ncyz/user/login` 表单 `userName=<USER_NAME>&password=654321`（注意 userName 是中文显示名，非 userCode；默认测试密码 654321）。
- 调用目标接口，断言返回体**不含** `Name for argument of type`；出现业务级失败（如 role 校验 `99999`、或正常 `00000`）即说明形参绑定已修复。
- 注：测试账号 NC_005(蔡依)/NC_008(学生甲) 密码非 654321，登录会失败；可用 NC_002(陈思远) 登录做"登录态 + 业务拒绝"式验证。

## 关联
- 同项目前端改动需同步 `src/main/resources/static ↔ target/classes/static` 并 node 校验（见 layui-dialog-content 技能）。
- 改库走 managed venv + pymysql 直连 `ARCH_MANAGER`(root/1234)。
