# 项目长期约定（arch-center）

★ = 用户明确确认/要求，勿擅自回退。详细过程见 `.workbuddy/memory/YYYY-MM-DD.md` 日志。

## 环境 / 登录 / 启动
- context-path `/ncyz`；WebMvcConfig excludePathPatterns 须登记「无前缀+带 /ncyz」两种。未登录 *.html→302 /home.html?redirect=，接口→401(A0001)。登录 `POST /user/login`(表单)→Session。
- 登录 `userName` 必须**中文姓名**(传编码 NC_00x 报 99999) + `password` MD5(32小写)。账号 `陈思远/654321`(r1领队)、`李雪/123456`(r2指导)、`蔡依/123456`(r3组长)、`学生甲/123456`(r4)；用前查 `user_info.USER_PASSWORD`(123456=e10adc…, 654321=c333677…)。NC_001=123456 勿用 654321。
- 前端当前用户：`nanchenCurrentUser`(姓名)/`nanchenCurrentUserCode`(USER_CODE，★勿误读成 `nanchenCurrentCode` 致恒空)/`nanchenCurrentRole`(角色数字)。
- **改 Java 必须重启**；改 .html/properties/lib 须同步 `src/main/resources ↔ arch-start/target/classes`(运行时读后者) + 硬刷新。

## 角色与权限（1领队/2指导/3组长/4学生）
- 依据 `user_info.ROLE`+`RoleEnum`；`MANAGER_CODE`=上级；判非领队 `!== '1'`，禁 `role==='2'` 表学生。日记权限 `getVisibleUserCodes()`(BFS 本人+下级，可见范围)，查询用 USER_CODE。
- ★★ 组长(role3) 权限口径（2026-11-14 全链路落实，勿回退）：
  - 组长**只能编辑/发起初审/终审/撤销「探方负责人(trench_info.LEADER_CODE)=本人」的探方与遗迹，绝不含组员数据**；可见范围(BFS 本人+下级)不变，组员数据只读。
  - 编辑：`canEdit` 给 role3 加「仅本人」分支(与学生同构)；**状态锁优先于归属**——`STATUS∈{1,3,4}` 仅领队可改(`assertTrenchEditableByStatus`/`assertRelicEditableByStatus`)，其余(含 8=已撤销)按归属；领队全状态可改、指导老师(2)全只读、学生(4)仅本人。
  - 审批：`submitInitial`/`submitFinal`/`withdraw` 三处经 `ApprovalManagerImpl.assertBizOwner()/resolveLeaderCode()` 校验 `LEADER_CODE==当前userCode`（**MP 查询必须 `.select(::getLeaderCode)` 限定列，否则全字段生成不存在的 `exca_process` 列报 BadSqlGrammarException**）；`withdraw()` 角色限制「组长或学生」。指导老师(2)仍全只读、领队全状态可编辑不变。
  - 遗迹 VO/DO/mapper XML/Assembles 须补 `leaderCode` 透传（探方 VO 本就有）；4 前端页按 `row.leaderCode`/`info.leaderCode` 判断，新增 `isDataOwner()`。
- ★(2026-11-11)「领队在遗迹所有状态都可编辑」是原意，勿改回 1/3 全角色锁定。
- 前端 relic-edit/square-edit：`status∈{1,3,4} && role!==1` 调 `applyApprovalLock`，`applyDetail` 开头 `clearApprovalLock()`；学生 1/3/4 态仅查看。

## 工程铁律
- 单向 arch-start→service→manager→dao→domain；PageResult 在 domain common。MySQL8.0 `ARCH_MANAGER` root/1234(managed venv python+pymysql 直连 DML)。
- 建表 InnoDB/utf8mb4_unicode_ci，大写蛇形+中文COMMENT，CREATE/UPDATE_TIME+DELETE_FLAG(过滤0)，主键 `DB_ID varchar(50)`。`relic_info.RELIC_NAME varchar(5)`、`uk_relic_code` 唯一。
- DO.createTime `@TableField(updateStrategy=NEVER)`；updateTime=new Date()。VO 对外、DO 仅 manager 落库。**DO→VO 手写逐字段拷贝**(`*ManagerAssembles.convertToXxxVO`)，漏 set 不报错但 VO 恒 null。
- **@RequestParam 必须带显式 value**(javac 未加 -parameters)。`GlobalExceptionHandler` 含 `IllegalArgumentException`→`Result.failed(CLIENT_ERROR,msg)`；业务校验直接 `throw new IllegalArgumentException("友好文案")`。
- 下载端点一律 `ResponseEntity<byte[]>`；大文件用隐藏 iframe 同步下载，禁 fetch→blob；空数据 frame.onload 读 innerText 起始 `{` 判定。

## 编译 / 重启 / 测试
- mvn 不可用；`javac 1.8` 单编改动的 .java，cp 取 `run_gl.sh` 的 classpath（用 Python 正则抽取写 `.compile-tmp/_cp.txt`，sed 抽取常失败 CP=0；依赖实际在 `E:\repository`，target 目录已恢复，可正常增量重编+重启）。arch-start 全编因 `setHttpOnly` 在 JDK1.8 失败，勿整模块重编。
- ★ profile 坑：`application.properties` 默认 `spring.profiles.active=prod`(远程 192.168.3.233)，但本机库是 `test`(localhost root/1234)。run7.sh 不带 profile→用 prod 报 `blocked because of many connection errors` 启动失败。**必须用 `.compile-tmp/run_gl.sh`(末尾带 `"--spring.profiles.active=test"`)**，勿改配置文件。
- 重启 `bash .compile-tmp/run_gl.sh > .compile-tmp/run_gl.log 2>&1 &`（后台）；就绪判据：`netstat :8080 LISTENING` + 日志 `Started ArchManagerApplication`。若发现多个 java 进程都跑 ArchManagerApplication 却不监听 8080，是互抢端口卡死，先 PowerShell `Stop-Process` 双杀再起。
- 接口测试：curl `--noproxy "*"`+127.0.0.1；`ZZTEST` 前缀隔离 + try/finally 全清(含 message/approval_log)。PageResult 平铺 `{code,...,list:[]}` 无 data 层。
- 无浏览器验前端：Node+假 DOM 桩 eval 内联 script，stub fetch 返真实接口 JSON；jsdom 在 `tmp-lib/node_modules`(`NODE_PATH` 指向)。`layui.use('layer',cb)` 须 stub 执行 cb；`w.eval` 内 `const/let` 不挂 window，须把脚本末尾 `loadDetail();loadApproval();loadApprovalFlow();` 换成 `window.__xxx` 暴露器再 eval。
- 避坑：虚构探方号测新增接口会因 `canEdit()` ownerUserCode==null 返 false，须取真实探方；清理由 `FIND_CODE LIKE 'ZZTEST%'` 精确删，**勿按 trenchCode 删**；regCode 可能 NULL 用固定 REMARK 标记按 REMARK 删(4 表各一次)。**pymysql 默认 REPEATABLE READ，核对前须 `conn.commit()`**。

## 数据口径 / 导出
- AREA_CODE：探方侧数值 1–4 精确；遗迹侧中文值，选项 value 须中文真实值(LEFT JOIN)。era 自由文本，前端 era=10 阻断。
- 登记「类型」列：DRAWING_TYPE(总平面图/四壁图/层下平面图)、PHOTO_TYPE(四壁照/层下照)，DB 可空但业务必填。★摄影登记「类型」已取消采集（显示/对话框/批量导入均无 PHOTO_TYPE），后端 `TrenchInfoServiceImpl.add/updatePhotographRegister` 的 photoType 必填校验已删，PHOTO_TYPE 改可选(`varchar(20) NULL`)。
- 日记 Word(DiaryInfoServiceImpl ↔ diary-management.html 常量一致)：文件名=归属人，SimSun10.5pt，篇间 &nbsp;。
- 遗迹附件 SUB_TYPE：照片(fileType=9)=发掘阶段 1~5；绘图(fileType=10)=1电子版/2扫描版。relic-edit 绘图两页签必带 subType，勿加「仅照片可带」硬校验。
- ★(2026-11-13) 报表 `trench-report.html` 竖线颜色**统一** `var(--c-border)`(#d8c4a2)，**仅以粗细 1/2/3px 区分层级**；增删列须同步 `td:nth-child(...)` 与 `deliverables/trench-report-header-preview.html`。
- DB 列长(2026-11-13)：`DRAWING_NAME`、`PHOTO_CONTENT` varchar(20)→**varchar(100)**；`fieldMaxLen` 与 `GenericImport.LENS` 同步。STRICT_TRANS_TABLES 超长直接报错，部署须带此 DDL。

## 登记项 / 前端约定
- 探方登记项(trench_register)按 `REG_TYPE` 分：1=陶片/2=石块/3=人骨/4=兽骨/5=土样/6=炭粒/7=植硅石；数据总览「探方登记模块占比」已按此 7 类 + 小件/绘图/摄影/RTK 拆分（后端 `OverviewStatsService.buildTrenchModuleProportion` + `TrenchInfoManager.getTrenchRegisterTypeCounts`）。
- 前端登记项批量导入（square-edit.html，纯前端配置驱动）：本地化 SheetJS 0.18.5；`IMPORT_CONFIGS`(小件/陶片石块 + 合并的其余 7 项) + `SEVEN_IMPORT_CONFIGS` 共用 `#small-import-modal`。解析核心 `SmallFindImport`/`PotteryImport`/`GenericImport`；7 项端点 `addRegister`/绘图/摄影/RTK。新增登记项只需加一份配置；改动须同步 src+target 两份 static + `离线部署与离线运行说明.md`。
- layui 弹窗 nc-modal-*；禁外网 CDN，静态本地化 static/lib/。学生(role4)隐藏「审批中心」、非领队隐藏「数据报表/人员管理」。
- 侧边栏未读徽标样式**单一来源** `static/lib/nav-badge.js`；GET /message/unreadCount?type=TODO，45s 轮询。
- **无后缀页面路由铁律**：`xxx-edit?a=b` 无 .html 跳转须在 `PageConstants.PAGES` 登记。
- 小件照排序：square-edit.html 按文件名「小件」后数字数值序（非字典序）。
- 新增遗迹弹窗「所属探方」下拉：relic-list.html `fillTrenchOptions` 按 `leaderCode===当前userCode` 过滤（组长不含组员探方），领队走全量。
- 数据总览 dashboard.html：原纯 localStorage mock，现 `updateOverview()` 先 mock 兜底再 `fetch('/overview/stats')` 覆盖（未登录静默回退）。
