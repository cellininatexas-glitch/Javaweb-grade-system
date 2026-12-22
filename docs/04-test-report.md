# 测试报告

> 项目：大学成绩管理系统（《Java Web 应用》课程设计）  
> 负责人：课程设计项目组｜指导教师：课程指导教师  
> 测试执行日期：2026-12-21；Docker Compose 实机验证：2026-12-22（Asia/Shanghai）  
> 对应文档：`docs/04-test-report.md` 与 `docs/test-report.md` 内容一致（同源副本）

## 1. 测试结论摘要

| 测试项 | 执行方式 | 最终结果 | 证据位置 |
|---|---|---|---|
| 数据库重导与 48 项完整性校验 | 便携 MySQL 8.4.10 实库执行 `sql/01_schema.sql` → `02_seed.sql` → `03_validate.sql` | **48 / 48 PASS，FAIL = 0** | `docs/validation-output.txt`、本文第 3 节 |
| 后端自动化测试（单元 + 真实 MySQL 接口集成） | `mvn clean verify -f backend/pom.xml`（JDK 21.0.10 / Maven 3.9.9） | **109 tests，0 failures，0 errors，0 skipped，BUILD SUCCESS，42.714 s** | 本文第 4 节、`backend/target/surefire-reports/` |
| 前端依赖安装与生产构建 | `npm ci` → `npm run build`（Node 24.19.0 / npm 11.17.0） | **0 vulnerabilities；vue-tsc + vite 构建成功，2400 modules，10.89 s** | 本文第 5 节、`frontend/dist/` |
| 源码压缩包解压复测 | 首次源码 ZIP 解压到全新目录后重导测试库并重跑后端测试与前端构建 | **后端 109 tests 全通过（32.403 s），前端 2400 modules 构建成功（10.42 s）**；最终包校验见第 8 节 | 本文第 8 节、`docs/dev-log.md` 阶段 11 |
| Docker Compose 实机部署与容器冒烟 | Docker Engine 29.10.2 / Compose v5.8.1；`mysql:8.4`（运行 8.4.13）、backend、frontend 三服务 | **三服务 `healthy`；空卷初始化 48/48 PASS；HTTP/API 冒烟 18/18 PASS；`restart`、`down` 保留卷重建、唯一一次 `down -v` 空卷初始化与最终重建均通过；最终日志 `ERROR/FATAL/Exception/Traceback` 为 0** | 本文第 9 节、`docs/dev-log.md` 阶段 8、`docs/05-deployment.md` 第 4 节 |

**未执行项（不得视为通过）**：1 万条成绩性能专项压测、真实 Chrome/Edge 在 1024/1366/1920 宽度的人工走查、Office/WPS 实际打开导出的 XLSX、WPS 实开报告与人工视觉验收、正式 PDF 导出。详见第 7 节。Docker Compose 实机部署已于 2026-12-22 完成并通过，见第 9 节。

## 2. 测试环境

| 项 | 实际值 |
|---|---|
| 操作系统 | Windows 11 家庭版中文版（Microsoft Windows NT 10.0.26200.0） |
| 时区 | Asia/Shanghai（+08:00） |
| JDK | OpenJDK 21.0.10 LTS（`C:\Program Files\Java\jdk-21.0.10`；系统 PATH 默认的 JDK 8 不用于本项目） |
| Maven | Apache Maven 3.9.9 |
| Node.js / npm | Node v24.19.0 / npm 11.17.0 |
| MySQL | MySQL Community Server 8.4.10 便携版，`127.0.0.1:3307`，字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`，时区 +08:00 |
| 数据库 | 演示库 `grade_system`；自动化测试库 `grade_system_test`（相互独立） |
| 应用账号 | `grade_app`（仅授予上述两库权限；真实密码见本地环境，不入库） |
| 后端 | Spring Boot 4.2.1，Maven 构建，JUnit 6.1.3 / Mockito 5.24.0 / AssertJ 3.27.7 / MockMvc |
| 前端 | Vue 3.5.48、TypeScript 5.9.3、Vite 7.3.8、vue-tsc 3.4.4、Element Plus 2.14.10 |
| 浏览器 | 未做真实浏览器人工走查（无自动化浏览器证据，不计入通过项） |
| Docker | 实机验证：Docker Engine 29.10.2 / Docker Compose v5.8.1（Linux amd64 容器）；Nginx 1.28.3；容器 MySQL 8.4.13 |

## 3. 数据库初始化与完整性校验

### 3.1 执行命令

```powershell
$mysql = '<workspace>\work\tools\mysql\mysql-8.4.10-winx64\bin\mysql.exe'
# 正式库与测试库均从头重导：01_schema.sql → 02_seed.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root --default-character-set=utf8mb4 grade_system < sql/01_schema.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root --default-character-set=utf8mb4 grade_system < sql/02_seed.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root --default-character-set=utf8mb4 grade_system_test < sql/01_schema.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root --default-character-set=utf8mb4 grade_system_test < sql/02_seed.sql
# 只读校验，输出保存到 docs/validation-output.txt
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root --default-character-set=utf8mb4 --table grade_system < sql/03_validate.sql
```

> `mysql.exe` 会向标准错误打印 `[Warning] Using a password on the command line interface can be insecure.`，属命令行传密码的提示，不是校验失败；正式输出文件已去除该提示行。演示用密码仅存在于本地环境。

### 3.2 校验结果

`sql/03_validate.sql` 共 48 项只读检查（C01–C48）加 1 行汇总，最终真实输出：

```text
| SUMMARY  | 共 48 项检查，通过 48 项，失败 0 项               | FAIL = 0 | 0      | PASS   |
```

全部 48 行完整表格见 `docs/validation-output.txt`。检查覆盖：数据规模（C01–C15）、角色与权限数量（C16–C19）、枚举类型齐全（C20–C22）、唯一性（C23–C30）、关联一致性（C31–C35）、业务约束（C36–C44）、学生 1 统计口径（C45–C48）。

### 3.3 实测数据规模（`grade_system`，seed 后基线）

| 表/指标 | 行数 | 表/指标 | 行数 |
|---|---|---|---|
| 表总数 | 19 | 学院 / 专业 / 行政班 | 3 / 6 / 8 |
| 用户 `sys_user` | 259 | 学生 / 教师 | 240 / 18 |
| 角色 / 权限 / 用户角色 / 角色权限 | 3 / 37 / 259 / 55 | 课程 / 学期 | 20 / 3 |
| 教学班 | 40 | 教学班-行政班关联 | 48 |
| 教学班名单 | 1440 | 成绩 | 1428 |
| 成绩状态：APPROVED / DRAFT / REJECTED / SUBMITTED | 1260 / 78 / 30 / 60 | 成绩标记：NORMAL / CHEAT / ABSENT / DEFERRED | 1360 / 20 / 25 / 23 |
| 成绩变更申请（APPROVED 2 / PENDING 2 / REJECTED 1） | 5 | 成绩审计日志 / 系统操作日志 | 122 / 22 |

> 后端集成测试运行时会修改测试库 `grade_system_test`；正式库 `grade_system` 保持本次重导后的干净基线。重跑测试前应重新导入测试库的 schema 与 seed。

## 4. 后端自动化测试

### 4.1 执行命令与总体结果

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
C:\spring_tools\apache-maven-3.9.9\bin\mvn.cmd clean verify -f backend\pom.xml
```

真实输出关键行（完整日志见工作区 `work/final-mvn-verify.log`）：

```text
[INFO] Compiling 42 source files with javac [debug parameters release 21] to target\classes
[INFO] Tests run: 109, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  42.714 s
[INFO] Finished at: 2026-12-21T17:46:26+08:00
```

`clean verify` 同时完成编译、全部测试、`spring-boot:repackage` 生成可执行 `backend/target/grade-system.jar`。最终结果：**109 个测试执行，0 失败，0 错误，0 跳过**。

### 4.2 分类明细（来自 `backend/target/surefire-reports/`）

| 测试类 | 类型 | 用例执行数 | 失败/错误/跳过 | 耗时 | 覆盖重点 |
|---|---|---:|---|---:|---|
| `service.GradeCalculatorTest` | 单元测试（JUnit 6，含参数化） | 44 | 0 / 0 / 0 | 0.101 s | 总评加权与 HALF_UP、分项必填、比例校验、缺考/作弊/缓考、绩点阶梯、GPA 加权与边界 |
| `api.AuthApiIntegrationTest` | 接口集成（`@SpringBootTest` + MockMvc + 真实 MySQL） | 15 | 0 / 0 / 0 | 2.147 s | 登录成功/失败、401/403、三角色范围、禁用即时失效、改密、无状态退出、日志脱敏 |
| `api.AdminAndTeachingApiIntegrationTest` | 接口集成 | 14 | 0 / 0 / 0 | 12.98 s | 用户/角色/权限、基础数据 CRUD 与引用保护、教学班比例校验、发布/关闭/删除/名单冻结、选课窗口 |
| `api.ScoreWorkflowApiIntegrationTest` | 接口集成 | 13 | 0 / 0 / 0 | 1.309 s | 录入名单校验、总评计算、乐观锁 409、完整性提交校验、退回重提、审核通过与退回、角色越权 |
| `api.ChangeRequestApiIntegrationTest` | 接口集成 | 9 | 0 / 0 / 0 | 1.989 s | 申请数据隔离、附件魔数/类型校验、唯一待审约束、审批更新成绩、驳回原因、重复处理 409 |
| `api.QueryStatisticsApiIntegrationTest` | 接口集成 | 14 | 0 / 0 / 0 | 3.643 s | 三角色查询范围、SQL 注入式输入、分页排序兜底、概览与统计分析、排名、趋势、GPA、XLSX 导出、统一错误响应 |
| **合计** | — | **109** | **0 / 0 / 0** | — | — |

说明：

- 单元测试 `GradeCalculatorTest` 有 19 个 `@DisplayName` 用例组，其中多组为参数化测试，展开后共 44 次执行。
- 集成测试连接真实 MySQL 8.4 测试库 `grade_system_test`（`backend/src/test/resources/application-test.yml`），不使用 H2，避免方言差异；测试账号与演示库隔离。
- 控制台日志因 Windows 控制台代码页对中文测试显示名出现乱码，但 Surefire XML/TXT 报告中的类名、计数与结果完整可读，不影响测试结果。

### 4.3 测试用例记录表（真实执行，节选 54 条）

> 说明：以下用例 ID 与测试源码中的 `@DisplayName` 编号一一对应；“实际结果”来自测试断言与最终 Surefire 报告（全部通过）。执行时间为 2026-12-21 17:45:43–17:46:26（`mvn clean verify` 一次运行）。完整 84 个用例组索引见 4.4 节。

| 用例 ID | 模块 | 前置条件与步骤（摘要） | 预期结果 | 实际结果 | 结果 | 证据 |
|---|---|---|---|---|---|---|
| UT-01 | 成绩计算 | 按教学班 20/30/50 比例输入三项成绩计算总评 | 加权求和并 HALF_UP 保留 2 位 | 断言值与期望一致 | PASS | `GradeCalculatorTest` |
| UT-03 | 成绩计算 | 标记 ABSENT，各分项为空 | 总评固定 0.00，不要求分项 | 断言通过 | PASS | 同上 |
| UT-05 | 成绩计算 | 标记 DEFERRED | 总评为 NULL，不参与统计/GPA | 断言通过 | PASS | 同上 |
| UT-08 | 成绩计算 | 比例合法且期中比例 > 0，期中成绩为空 | 校验失败并提示必填 | 抛出校验错误 | PASS | 同上 |
| UT-11 | 比例校验 | 三项比例之和为 99/101 等 | 拒绝并报比例之和必须为 100 | 抛出校验错误 | PASS | 同上 |
| UT-15 | 绩点 | 遍历 90/85/82/78/75/72/68/64/60 等临界值 | 按阶梯映射 4.0/3.7/3.3/3.0/2.7/2.3/2.0/1.5/1.0，低于 60 为 0 | 参数化断言全部通过 | PASS | 同上 |
| UT-17 | GPA | 多门课程不同学分，含总评为 NULL 的缓考课程 | 按学分加权并排除总评为空课程 | 断言通过 | PASS | 同上 |
| IT-AUTH-01 | 认证 | POST `/api/v1/auth/login`，admin / Admin@123 | 200，返回 JWT 与用户信息 | 断言通过 | PASS | `AuthApiIntegrationTest` |
| IT-AUTH-02 | 认证 | 错误密码登录；对不存在账号同样登录 | 401，提示不泄露账号是否存在 | 断言通过 | PASS | 同上 |
| IT-AUTH-03 | 认证 | 不携带令牌访问受保护接口 | 401 统一错误响应 | 断言通过 | PASS | 同上 |
| IT-AUTH-04 | 认证 | 携带伪造/签名错误令牌访问受保护接口 | 401 | 断言通过 | PASS | 同上 |
| IT-AUTH-05 | 认证 | 三角色分别 `GET /api/v1/auth/me` | 返回各自数据范围（ADMIN/TEACHER/STUDENT）与权限集合 | 断言通过 | PASS | 同上 |
| IT-AUTH-06 | 认证 | 管理员禁用某账号后该账号登录；再用其旧令牌访问 | 登录被拒；旧令牌立即失效返回 401 | 断言通过 | PASS | 同上 |
| IT-AUTH-07 | 权限 | 教师、学生访问 `/api/v1/system/**` 管理接口 | 403 | 断言通过 | PASS | 同上 |
| IT-AUTH-08 | 数据范围 | 教师读取其他教师教学班；学生访问教学班接口 | 均 403 | 断言通过 | PASS | 同上 |
| IT-AUTH-10 | 改密 | 原密码错误时调用改密接口 | 返回业务码 40010，密码不变 | 断言通过 | PASS | 同上 |
| IT-AUTH-13 | 退出 | 调用退出接口后查看日志，再用旧令牌访问 | 记录退出操作日志；JWT 在过期前仍无状态可用（已文档化语义） | 断言通过 | PASS | 同上 |
| IT-ADMIN-01 | 用户管理 | 管理员查询用户列表并筛选学生/教师/启用 | 总数 259，学生 240，教师 18，启用 259 | 断言通过 | PASS | `AdminAndTeachingApiIntegrationTest` |
| IT-ADMIN-02 | 用户管理 | 新增用户；重复账号；非法账号 | 返回初始密码 Grade@123 且可登录；重复 409；非法 400 | 断言通过 | PASS | 同上 |
| IT-ADMIN-03 | 用户管理 | 尝试改名/禁用内置管理员、禁用当前账号、由其他管理员禁用内置管理员 | 均被拒绝 | 断言通过 | PASS | 同上 |
| IT-ADMIN-05 | 角色权限 | 读角色与权限树；尝试收窄系统管理员角色；查询未知角色 | 可读；系统管理员权限不可收窄；未知角色 404 | 断言通过 | PASS | 同上 |
| IT-ADMIN-07 | 基础数据 | 任意登录用户读下拉选项；学生尝试维护基础数据 | 选项可读；学生维护被拒（403） | 断言通过 | PASS | 同上 |
| IT-ADMIN-08 | 基础数据 | 新增学院→查询→删除；重复代码；删除被引用的学院 | 新增可查可删；重复 409；被引用不可删 | 断言通过 | PASS | 同上 |
| IT-ADMIN-10 | 学期 | 新增学期；重复学年学期；结束日期早于开始；学年倒置 | 成功；409；400 | 断言通过 | PASS | 同上 |
| IT-ADMIN-11 | 教学班 | 学生查列表；teacher1 查列表与详情；跨教师查详情 | 学生 403；教师仅见本人 4 个教学班；跨教师详情 403 | 断言通过 | PASS | 同上 |
| IT-ADMIN-12 | 教学班 | 新建教学班时构造比例之和错误、关联班级数量/重复/不存在、重复代码 | 返回对应校验错误，不写入脏数据 | 断言通过 | PASS | 同上 |
| IT-ADMIN-13 | 教学班 | 发布生成名单→关闭→查看名单冻结→验证删除规则 | 仅草稿且从未录成绩可删；仅 PUBLISHED 且无 SUBMITTED 成绩可关闭；关闭后冻结 | 断言通过 | PASS | 同上 |
| IT-ADMIN-14 | 名单 | 当前学期选课窗口已关闭时手工加选/退选 | 均返回 409 | 断言通过 | PASS | 同上 |
| IT-SCORE-01 | 成绩录入 | 教师打开 TC29 录入页 | 返回 60 人名单、48 人已录、12 人缺失 | 断言通过 | PASS | `ScoreWorkflowApiIntegrationTest` |
| IT-SCORE-03 | 成绩录入 | 保存已有草稿，比例 20/30/50 | 服务端计算总评并递增版本号 | 断言通过 | PASS | 同上 |
| IT-SCORE-04 | 乐观锁 | 以过期 version 保存成绩 | 409，数据库值未被覆盖 | 断言通过 | PASS | 同上 |
| IT-SCORE-05 | 越权 | 教师为不在本教学班名单的学生录入 | 403 | 断言通过 | PASS | 同上 |
| IT-SCORE-06 | 提交校验 | 名单缺 12 人时提交审核 | 400，提示成绩不完整 | 断言通过 | PASS | 同上 |
| IT-SCORE-07 | 退回重提 | 已退回教学班保存草稿后重新提交 | 状态自动重开为 DRAFT 并允许提交 | 断言通过 | PASS | 同上 |
| IT-SCORE-09 | 越权 | 非任课教师、管理员调用教师录入接口 | 均被拒绝 | 断言通过 | PASS | 同上 |
| IT-SCORE-11 | 审核 | 管理员通过 TC33；再次审核同一教学班 | 首次通过；重复审核 409 | 断言通过 | PASS | 同上 |
| IT-SCORE-12 | 审核 | 管理员退回 TC33，未填原因/填写原因 | 原因必填；退回后成绩为 REJECTED | 断言通过 | PASS | 同上 |
| IT-CHANGE-01 | 变更申请 | 其他教师访问申请详情；申请人/任课教师访问 | 跨教师 403；有权者可见 | 断言通过 | PASS | `ChangeRequestApiIntegrationTest` |
| IT-CHANGE-03 | 变更审批 | 管理员审批申请 2；重复审批 | 成绩 1219 更新为 75.56；重复审批 409 | 断言通过 | PASS | 同上 |
| IT-CHANGE-04 | 变更审批 | 驳回不填原因；填写原因驳回后再处理 | 无原因被拒；驳回后成绩不生效且不可重复处理 | 断言通过 | PASS | 同上 |
| IT-CHANGE-05 | 变更申请 | 教师上传合法 PDF 为成绩 1 发起申请；管理员下载附件 | 申请创建成功（总评 76.45），管理员可下载原附件 | 断言通过 | PASS | 同上 |
| IT-CHANGE-06 | 附件校验 | 伪造文件头、提交不支持类型附件 | 被拒绝且不生成申请 | 断言通过 | PASS | 同上 |
| IT-CHANGE-07 | 唯一待审 | 已有待审申请；新成绩与原值相同；成绩未通过 | 均不能发起新申请 | 断言通过 | PASS | 同上 |
| IT-CHANGE-08 | 越权 | 学生、管理员、非任课教师发起申请 | 均被拒绝（403/业务码） | 断言通过 | PASS | 同上 |
| IT-QUERY-01 | 成绩查询 | teacher1 查询成绩列表；student1 查询成绩列表 | 教师仅本人 4 个教学班共 168 条；学生仅本人 10 条已通过 | 断言通过 | PASS | `QueryStatisticsApiIntegrationTest` |
| IT-QUERY-02 | 成绩详情 | 学生、无关教师、任课教师、管理员分别查同一成绩详情 | 前两者 403，后两者可读 | 断言通过 | PASS | 同上 |
| IT-QUERY-03 | 安全 | 关键字传入 SQL 注入式字符串查询成绩 | 参数绑定，仅按字面匹配，不泄露全表 | 断言通过 | PASS | 同上 |
| IT-QUERY-04 | 分页排序 | page 越界；sortBy 传未知字段 | 页码夹紧；排序安全回退为成绩主键升序 | 断言通过 | PASS | 同上 |
| IT-QUERY-06 | 统计 | 管理员查询全局成绩分析 | 1260 条已通过，缓考 20 条排除后 1240 条计入统计 | 断言通过 | PASS | 同上 |
| IT-QUERY-08 | 统计 | student1 查询本人成绩分析 | 仅包含本人 10 条已通过成绩 | 断言通过 | PASS | 同上 |
| IT-QUERY-11 | GPA | student1 查询本人 GPA 汇总 | 10 门、32.5 学分、加权平均 78.57、GPA 2.79 | 断言通过 | PASS | 同上 |
| IT-QUERY-12 | 导出 | 导出成绩明细、个人成绩单、统计报表；非学生导出个人成绩单 | 三种导出均为合法 XLSX；非学生导出个人成绩单被拒 | 断言通过 | PASS | 同上 |
| IT-QUERY-13 | 错误响应 | 发送非法 JSON、未知路径、错误方法、错误媒体类型 | 分别返回 400/404/405/415 统一错误码 | 断言通过 | PASS | 同上 |
| IT-QUERY-14 | 认证错误 | 未登录访问受保护接口 | 401 精简 JSON，仅含 code/message/data，无 timestamp | 断言通过 | PASS | 同上 |

### 4.4 全部自动化用例组索引（84 组 / 109 次执行）

- **GradeCalculatorTest（19 组，参数化展开为 44 次）**：UT-01 平时/期中/期末按比例加权并 HALF_UP 保留两位；UT-02 期中比例为 0 时允许不填期中成绩；UT-03 缺考按 0.00 归档即使各分项为空；UT-04 作弊按 0.00 归档；UT-05 缓考总评为空且不参与统计；UT-06 正常成绩缺平时成绩报错；UT-07 正常成绩缺期末成绩报错；UT-08 期中占比大于 0 必须填期中；UT-09 不支持的成绩标记被拒绝；UT-10 分项成绩必须在 0–100；UT-11 比例之和不是 100 拒绝；UT-12 任一比例为负拒绝；UT-13 任一比例超过 100 拒绝；UT-14 任一比例为 null 拒绝；UT-15 阶梯绩点覆盖全部临界值；UT-16 总评为空时绩点为空；UT-17 GPA 按学分加权并排除总评为空课程；UT-18 无有效课程或全零学分 GPA 安全返回 0；UT-19 加权绩点 HALF_UP 保留两位。
- **AuthApiIntegrationTest（15）**：IT-AUTH-01～15，覆盖登录成功/失败、未登录 401、伪造令牌 401、三角色 `/auth/me`、禁用账号与旧令牌失效、教师/学生越权 403、个人资料更新、原密码错误 40010、新密码格式校验、改密后新密码登录、退出日志与无状态语义、日志不含密码/令牌、角色与权限树读取。
- **AdminAndTeachingApiIntegrationTest（14）**：IT-ADMIN-01～14，覆盖用户分页筛选与统计数、新增用户默认密码/重复 409/非法 400、内置管理员保护、重置密码、角色权限树与系统管理员保护、教师角色权限调整恢复、下拉选项权限、学院/课程/学期 CRUD 与引用保护、教学班按角色隔离、比例与关联班级校验、发布/关闭/删除/名单冻结、选课窗口关闭 409。
- **ScoreWorkflowApiIntegrationTest（13）**：IT-SCORE-01～13，覆盖录入页名单与缺失统计、保存缺失学生、总评计算与版本递增、乐观锁冲突 409、非名单学生 403、缺人提交 400、退回重提自动重开、空列表与非法标记 400、非任课教师与管理员不可录入、历史学期窗口关闭 409、审核通过及重复审核 409、退回原因必填与状态 REJECTED、教师不可审核与待审核列表范围。
- **ChangeRequestApiIntegrationTest（9）**：IT-CHANGE-01～09，覆盖详情隔离、列表角色范围、审批更新成绩与重复审批 409、驳回原因与不可重复处理、PDF 上传与下载、伪造文件头/不支持类型拒绝、唯一待审/成绩无变化/未通过不可发起、学生管理员非任课教师越权拒绝、附件缺失 404 与下载权限。
- **QueryStatisticsApiIntegrationTest（14）**：IT-QUERY-01～14，覆盖三角色成绩列表范围（教师 168 条、学生 10 条）、成绩详情隔离、SQL 注入式输入、分页夹紧与排序回退、三角色首页概览、全局/教师/学生成绩分析口径（1260/1240/20 等）、教学班排名、三学期趋势、学生 GPA 78.57/2.79、三类 XLSX 导出与个人成绩单权限、400/404/405/415 统一错误码、未登录 401 精简响应。

## 5. 前端依赖安装与构建验证

### 5.1 执行命令

```powershell
Set-Location frontend
npm ci
npm run build
```

### 5.2 真实输出摘要

```text
=== npm ci ===
added 147 packages, and audited 148 packages in 36s
found 0 vulnerabilities
npm warn allow-scripts 1 package has install scripts not yet covered by allowScripts:
npm warn allow-scripts   esbuild@0.28.2 (postinstall: node install.js)

=== npm run build ===
> grade-system-frontend@1.0.0 build
> vue-tsc -b && vite build

vite v7.3.8 building client environment for production...
✓ 2400 modules transformed.
...
✓ built in 10.89s
```

- `vue-tsc -b` 类型检查通过，`vite build` 成功产出 `dist/`（`index.html` 与按路由拆分的 JS/CSS 资源，主包 `index-*.js` 约 263.58 kB、ECharts 图表块 `ChartBox-*.js` 约 563.76 kB，gzip 后 193.06 kB）。
- `npm ci` 仅出现 npm 11 对 `esbuild@0.28.2` install script 的 `allow-scripts` 提示；构建实际成功，未影响产物。
- 构建成功不等同于真实浏览器视觉验收：多分辨率人工走查未执行，见第 7 节。

## 6. 遗留问题修复记录（真实问题与最终状态）

| 序号 | 问题 | 根因与修复 | 最终状态 |
|---|---|---|---|
| 1 | 本机默认 JDK 为 1.8，无法构建 Spring Boot 4 | 显式使用 JDK 21.0.10 并设置 `JAVA_HOME`；Maven 3.9.9 独立路径 | 已解决：`mvn clean verify` 成功 |
| 2 | Boot 4 模块化 Starter 更名、Security 7 API 与 Jackson 3 变化 | 使用 `spring-boot-starter-webmvc`；按 Security 7 写配置；业务代码不直接依赖 Jackson 2 databind；JJWT 0.13.0 传递 Jackson 2.21.9 作为已知边界记录 | 已解决并写入 `docs/02-architecture.md` 依赖核验记录 |
| 3 | MyBatis-Plus 与 Boot 4 兼容性 | 选用 Boot 4 Starter 3.5.19（mybatis-spring 4.1.0），执行 `mvn dependency:tree` 核验 | 已解决：109 项测试通过 |
| 4 | 动态条件 SQL 中 XML 转义问题 | 修正 `SqlProvider` 动态条件拼接中的转义（见对应历史提交记录） | 已修复并由查询集成测试覆盖 |
| 5 | 选项接口权限分页截断 | 修正 `BaseDataService`/`SystemService` 选项查询的权限与分页参数（见对应历史提交记录） | 已修复，IT-ADMIN-07 等覆盖 |
| 6 | 变更申请列表教师端数据映射错误 | 修正 `ChangeRequestService` 查询结果映射（见对应历史提交记录） | 已修复，IT-CHANGE-01/02 覆盖 |
| 7 | 教学班关闭与名单冻结规则缺失 | 补齐关闭条件（仅 PUBLISHED 且无 SUBMITTED 成绩）、关闭后冻结名单与成绩、草稿删除条件（见对应历史提交记录） | 已修复，IT-ADMIN-13/14 覆盖 |
| 8 | 同一成绩可能产生多条待审变更申请 | 数据库生成列 `pending_score_id` + 唯一索引，在并发下由 MySQL 保证至多一条待审（见对应历史提交记录） | 已修复，C30 校验与 IT-CHANGE-07 覆盖 |
| 9 | 根目录日志忽略规则过宽/不精确 | 精确化 `.gitignore` 并纳入前端日志页面（见对应历史提交记录） | 已修复 |
| 10 | 便携 MySQL 首次在 3306 启动失败 | 3306 被本机受保护进程占用，error.log 显示端口冲突；改用 3307 并保留 `my.ini` | 已解决 |
| 11 | PowerShell 调用 mysql 的 `-h127.0.0.1` 写法异常 | 改用长参数 `--host=127.0.0.1 --port=3307` | 已解决 |
| 12 | 正式库/测试库被测试数据污染 | 最终重导 `grade_system` 与 `grade_system_test`，校验 48/48；约定重跑测试前重导测试库 | 已解决，见第 3 节 |
| 13 | 开发阶段本机缺少 Docker/WSL2，Compose 未能实机验证 | 项目负责人后续启用并重启 Docker Desktop；2026-12-22 在 Docker Engine 29.10.2 + Compose v5.8.1 上完成实机验证，修复第 16 条 Nginx 问题后三服务 `healthy`、空卷 SQL 48/48 PASS、HTTP/API 冒烟 18/18 PASS，`restart`/`down` 保留卷/`down -v` 空卷/最终重建均通过 | **已解决（2026-12-22 实机验证通过）** |
| 14 | 学校原版 Word 模板提供较晚 | 阶段 0 未检索到模板；后续负责人提供《Java Web 课程设计报告模板 .docx》，已按原版模板构建正式 DOCX 并完成只读结构复核（40/40 PASS）；Word 自动化实开结果见第 8 节 | **套版已解决；WPS 实开、人工视觉验收与正式 PDF 导出仍待完成** |
| 15 | 无完整原始 AI 对话导出 | 多工具/多轮会话记录未以原始 Markdown 形式保存；`AI使用说明.md` 如实说明，不伪造对话 | **遗留（需从对应工具导出后补入）** |
| 16 | Nginx 在 `/` 与静态资源上缺少安全响应头（首次 HTTP 冒烟 15/16） | 根因：子级 `location` 中声明 `add_header` 后不会继承 `server` 级 `add_header`。修复：在静态资源与 `location = /index.html` 中显式重复 `X-Content-Type-Options`、`X-Frame-Options`、`Referrer-Policy`，并为 `Cache-Control` 与三项安全头加 `always`；重建前端容器后扩展冒烟 18/18 PASS | **已修复并回归通过** |
| 17 | Docker 部署后真实浏览器登录返回 `403 Invalid CORS request` | 根因：浏览器以 `http://localhost:8080` 访问时，同源 `POST /api/v1/auth/login` 仍携带 `Origin: http://localhost:8080`，而后端 CORS 白名单仅含开发端口 `5173`，被 Spring Security 在进入认证逻辑前拒绝（脚本化冒烟未携带 `Origin`，因此 18/18 未覆盖）。修复：`backend/src/main/resources/application-docker.yml` 与 `docker-compose.yml` 将 Docker 默认白名单设为 `http://localhost:8080,http://127.0.0.1:8080`（支持 `APP_CORS_ORIGINS` 覆盖），`.env.example` 补充说明；仅重建 `backend` 后回归 | **已修复并定向回归 10/10 PASS**（`work/docker-validation/44-cors-login-after-fix.txt/.json`、`45-cors-backend-rebuild.log`） |

## 7. 未执行项与限制声明

| 项目 | 状态 | 原因与后续动作 |
|---|---|---|
| 1 万条成绩性能专项压测 | **未执行** | 当前数据量 1428 条成绩；仅有接口集成测试耗时（整轮 42.714 s），不足以作为万级性能结论；后续可用压测脚本扩充测试库后测量列表/统计/导出耗时 |
| 真实 Chrome/Edge 1024/1366/1920 宽度人工走查 | **未执行** | 本会话无可用浏览器自动化/人工走查证据；已做前端类型检查与生产构建，界面结果需人工复核 |
| Office/WPS 实际打开导出的 XLSX | **未执行** | 已验证导出为合法 XLSX ZIP 结构及内容字段；未在 Office/WPS 中实开 |
| 截图（系统界面） | **未提供** | 未获得真实浏览器截图；报告中的统计图为 MySQL 真实数据生成的“数据图表，非系统截图”，不冒充界面截图 |
| Word/WPS 报告实开、人工视觉验收与正式 PDF | **部分完成** | 正式 DOCX 已完成学校原版模板套版、唯一一次 Microsoft Word 自动化打开、更新目录/域并保存（42 页；原始记录 `partial`：保存后哈希因文件占用失败，PDF 导出未尝试，未重试）；只读结构复核 40/40 PASS；WPS 未实开，人工视觉验收待负责人完成，当前无正式 PDF |
| P1 功能（学生/教师批量 Excel 导入、通知公告、PDF 成绩单、补考重修、学院级管理员隔离、暗色主题） | **未实现** | 需求与 README 已列为未实现范围，不属于本轮测试通过项 |

> **已完成项说明（不计入未执行项）**：Docker Compose 实机部署与验证已于 2026-12-22 完成（三服务 `healthy`、空卷 SQL 48/48 PASS、HTTP/API 冒烟 18/18 PASS，最终三服务日志 `ERROR/FATAL/Exception/Traceback` 均为 0），详见本文第 9 节。GitHub 远程推送已在交付前完成，公开仓库为 <https://github.com/cellininatexas-glitch/Javaweb-grade-system>；由项目负责人添加带写权限的仓库 Deploy Key 后，经 SSH 将本地历史转换后的 SHA-256 仓库推送至远端 `main`，本轮 Docker 验证与文档回填提交也经同一 SHA-256 副本普通推送（未使用 `gh`）。最终隐私清理阶段已重写 `main` 历史，并使用 `git push --force-with-lease origin main` 更新远端；远端 `main` 不再指向旧历史，源码与可达历史中的个人身份信息及学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名与 JWT 默认密钥中的学校标识均已脱敏，提交作者/提交者统一为 `Project Maintainer <maintainer@users.noreply.github.com>`。GitHub 后端对旧不可达对象的缓存/回收可能存在延迟。详见 `docs/dev-log.md` 阶段 9。

## 8. 源码压缩包解压复测与最终 Word 实开核验

在最终文档回填前，对当时仓库 HEAD 使用 `git archive --format=zip --prefix=grade-system/ -o ... HEAD` 生成首次完整源码包：**362,793 字节**，解压后为 112 个实际文件（ZIP 条目 155 个，含目录条目）。包内包含 `sql/01_schema.sql`、`sql/02_seed.sql`、`sql/03_validate.sql`；不含 `.git/`、`target/`、`node_modules/`、`dist/`、实际 `.env`、根目录运行日志或上传附件。最终文档提交后再次归档并复核字节数、关键成员与禁止路径。

首次源码包解压到全新目录 `work\verify-zip-20261221\grade-system\` 后的实测结果如下：

1. 使用便携 MySQL 8.4.10（`127.0.0.1:3307`）从解压包内 SQL 重新导入 `grade_system_test`：`01_schema.sql`、`02_seed.sql` 均成功，19 张表、240 名学生、1428 条成绩。
2. 在解压目录执行 `mvn clean verify -f backend/pom.xml`（JDK 21.0.10 / Maven 3.9.9）：**Tests run: 109, Failures: 0, Errors: 0, Skipped: 0；BUILD SUCCESS；Maven 统计总耗时 32.403 s，可执行 jar 打包成功**。
3. 在解压目录 `frontend` 执行 `npm ci`：147 packages，0 vulnerabilities；执行 `npm run build`：**2400 modules transformed，vue-tsc + vite build 成功，Vite 报告 10.42 s**。

本次命令输出保存在工作区 `work\verify-zip-20261221-mvn.log`、`work\verify-zip-20261221-npm-ci.log`、`work\verify-zip-20261221-npm-build.log`（不进入源码 ZIP）。最终源码包由最终提交的 `git archive` 生成，并在交付前复核大小严格小于 2,000,000 字节、关键成员完整且无构建产物/密钥。

正式报告 DOCX 已按学校原版模板《Java Web 课程设计报告模板 .docx》套版，并只在 Microsoft Word COM 自动化中尝试一次：成功打开、重分页、更新 1 个目录与 69 个域并保存 DOCX。原始记录 `work/word-com-result-final.json/.txt` 为 `status=partial`、`docx_saved=true`，耗时 **21.237 s**，`page_count=42`，`toc_count=1`，`field_count=69`（模板 ADDIN 1 + TOC 1 + PAGEREF 67），`table_count=16`，`inline_shapes=8`，`word_version=16.0`；保存后正式 DOCX 为 **1,991,093 字节**，SHA-256 `67EDB2AD0CD38138A10BF7C9AE9545B2DB1255C8FA93CB2506E0E42D9B8DD425`。保存成功后脚本在 Word 仍占用文件时计算哈希，触发文件占用异常，外层捕获后未执行 PDF 导出：`pdf_status=not_attempted`、`pdf_exists=false`。按要求未重试，也未调用 LibreOffice。另对 DOCX 执行只读结构复核，`work/school-report-post-word-check.json/.txt` 为 **40/40 PASS**，确认目录缓存正文页码 1–36、67 个标题/目录项/书签/PAGEREF、16 个表格、8 张内嵌图与对应图注、无占位符等；WPS 未实开，人工视觉验收仍待负责人完成，当前没有正式 PDF。

## 9. Docker Compose 实机部署验证（2026-12-22）

项目负责人启用并重启 Docker Desktop 后，编码代理于 2026-12-22 在项目根目录 `outputs/grade-system` 执行了真实 Compose 部署与验证。原始命令输出保存在工作区 `work/docker-validation/`，冒烟脚本为 `work/docker-smoke-test.py`；这些证据不复制进仓库与源码 ZIP。本节只记录实际执行结果。

### 9.1 实机环境与部署形态

| 项 | 实际值 |
|---|---|
| Docker Engine | client `29.10.2`、server `29.10.2`，API `1.57`，容器平台 Linux amd64 |
| Docker Compose | `v5.8.1` |
| 服务与状态 | `grade-system-mysql`、`grade-system-backend`、`grade-system-frontend`，最终均为 `healthy` |
| 镜像 | `mysql:8.4`（容器运行 MySQL `8.4.13`）；`grade-system-backend:latest` 约 697MB；`grade-system-frontend:latest` 约 94.9MB；`mysql:8.4` 约 1.09GB |
| Nginx | 容器内 `nginx/1.28.3` |
| 网络与卷 | 自定义 bridge 网络 `grade-system-net`；命名卷 `grade-system-mysql-data`、`grade-system-uploads` |
| 端口 | 仅 `0.0.0.0:8080 -> 80/tcp`（含 IPv6 映射）；MySQL `3306/tcp` 未映射到宿主机 |
| 环境变量 | 项目根 `.env` 已存在且被 `.gitignore` 忽略，含随机真实密钥；本文档、仓库与 ZIP 均不记录其值 |

### 9.2 真实验证序列

| 序号 | 实际执行 | 真实结果 | 主要证据（工作区 `work/docker-validation/`） |
|---:|---|---|---|
| 1 | 首次 `docker compose up -d --build` | 构建与启动成功；`mysql → backend → frontend` 按 `depends_on: condition: service_healthy` 顺序就绪，三服务 `healthy` | `01-compose-ps.txt`、`07-mysql-init.log`、`08-backend-startup.log`、`09-frontend-startup.log` |
| 2 | 空卷首次初始化 | MySQL 官方入口依次执行 `01_schema.sql`、`02_seed.sql`、`03_validate.sql`；校验 `SUMMARY` 为 **48/48 PASS，FAIL = 0**；19 表、259 用户、240 学生、1428 成绩、31 条操作日志 | `07-mysql-init.log`、`12-db-counts.txt` |
| 3 | 首次 HTTP 冒烟 | **15/16 PASS**；唯一失败为 `/` 与静态资源缺少 `X-Content-Type-Options`、`X-Frame-Options`、`Referrer-Policy`。定位为 Nginx 子级 `location` 声明 `add_header` 后不继承 `server` 级 `add_header`；修复 `frontend/nginx.conf` 并在静态资源与 `index.html` location 显式重复三项安全头、加 `always`，重建前端后复测 | `10-http-smoke-before-fix.txt/.json`、`11-frontend-rebuild.log`、`10-http-smoke.txt/.json` |
| 4 | 修复后扩展 HTTP/API 冒烟 | **18/18 PASS**，覆盖 SPA HTML、静态 JS 与压缩缓存、三项安全头、`/healthz`、`/login` history 回退、未登录 API 401、三角色登录与 `/auth/me` 权限数 37/12/6、管理员统计概览、teacher1 教学班范围 4 条、student1 本人成绩 10 条 | `10-http-smoke.txt/.json`、`work/docker-smoke-test.py` |
| 5 | 容器内健康检查 | 后端容器 `/actuator/health` 为 `UP`；前端容器访问 `http://backend:8080/actuator/health` 亦为 `UP` | `13-backend-actuator-health.json`、`14-internal-backend-health.json` |
| 6 | `docker compose restart` | 三服务重启后 `healthy`；数据保留（19 表、240 学生、1428 成绩、122 成绩审计、31 条操作日志）；冒烟 **18/18 PASS** | `15-restart.log`、`16-post-restart-health.txt`、`19-post-restart-db-counts.txt`、`20-post-restart-http-smoke.txt/.json` |
| 7 | `docker compose down`（保留卷）后 `docker compose up -d` | 容器与网络重建、命名卷保留；19 表、259 用户、240 学生、1428 成绩保留，操作日志 34 条；冒烟 **18/18 PASS** | `21-down-keep-volumes.log`、`24-up-after-down.log`、`27-post-down-up-db-counts.txt`、`28-post-down-up-http-smoke.txt/.json` |
| 8 | 唯一一次 `docker compose down -v` 后空卷重建 | `grade-system-mysql-data`、`grade-system-uploads` 与网络被删除；再次 `up` 自动重跑初始化，SQL **48/48 PASS**；恢复种子基线 19 表、259 用户、240 学生、1428 成绩、22 条操作日志；冒烟 **18/18 PASS** | `29-down-v.log`、`31-up-fresh-volume.log`、`34-post-fresh-mysql.log`、`35-post-fresh-db-counts.txt`、`36-post-fresh-http-smoke.txt/.json` |
| 9 | 最终 `docker compose up -d --build` 与收尾检查 | 三服务 `healthy`；最终数据库 19 表、240 学生、1428 成绩、122 成绩审计、28 条操作日志（22 条初始 + 冒烟登录等写操作日志）；最终冒烟 **18/18 PASS**；最终三服务日志 `ERROR`/`FATAL`/`Exception`/`Traceback` 均为 **0**，`[Warning]` 共 5 行（MySQL 空密码初始化提示 1、自签 CA 2、pid-file 权限 2，均非应用运行错误） | `37-final-up-build.log`、`38-final-compose-ps.txt`、`40-final-db-counts.txt`、`41-final-http-smoke.txt/.json`、`42-final-all-services.log`、`43-final-environment.txt` |
| 10 | 真实浏览器登录 403 的 CORS 定向修复回归（2026-12-22） | 仅重建 `backend` 使 Docker 默认 `APP_CORS_ORIGINS` 生效；带 `Origin: http://localhost:8080` 的 `admin`/`teacher1`/`student1` 登录均返回 200，`/auth/me` 权限数 37/12/6；OPTIONS 预检 200，非法来源仍 403，无 `Origin` 客户端正常；**10/10 PASS** | `45-cors-backend-rebuild.log`、`44-cors-login-after-fix.txt/.json` |

### 9.3 18 项扩展 HTTP/API 冒烟覆盖

下表按 `work/docker-validation/41-final-http-smoke.txt` 的真实检查顺序记录，18 项全部 PASS：

| 序号 | 检查项 | 实测结果 |
|---:|---|---|
| 1 | `frontend root 200` | `/` 返回 200，10.1 ms，507 字节，标题“大学成绩管理系统” |
| 2 | `root returns Vite SPA HTML` | 返回 Vite 构建的 SPA HTML，引用 `/assets/index-D8Ci5gJ_.js` |
| 3 | `frontend security headers` | `x-content-type-options: nosniff`、`x-frame-options: SAMEORIGIN`、`referrer-policy: strict-origin-when-cross-origin` |
| 4 | `built static asset 200` | `/assets/index-D8Ci5gJ_.js` 返回 200，263,575 字节，`application/javascript; charset=utf-8` |
| 5 | `static asset security and cache headers` | 静态 JS 同时带三项安全头与 `cache-control: max-age=604800, public, max-age=604800, immutable` |
| 6 | `nginx healthz` | `/healthz` 返回 200，body `ok`，`server: nginx/1.28.3` |
| 7 | `healthz security headers` | `/healthz` 响应带三项安全头 |
| 8 | `SPA history fallback /login` | `/login` 返回 200，`text/html; charset=utf-8` |
| 9 | `unauthenticated API rejected via nginx` | 未登录访问 `/api/v1/statistics/overview` 经 Nginx 返回 401，统一错误体 `code=40100` |
| 10 | `login admin` | `admin / Admin@123` 登录返回 200、`code=0`，用户 id=1 |
| 11 | `auth/me admin` | 返回 200，权限 37 项，菜单 37 项 |
| 12 | `login teacher1` | `teacher1 / Teacher@123` 登录返回 200、`code=0`，用户 id=2 |
| 13 | `auth/me teacher1` | 返回 200，权限 12 项，菜单 12 项 |
| 14 | `login student1` | `student1 / Student@123` 登录返回 200、`code=0`，用户 id=20 |
| 15 | `auth/me student1` | 返回 200，权限 6 项，菜单 6 项 |
| 16 | `admin statistics overview via nginx` | 管理员统计概览返回 200，含 `approvedScoreCount`、`classCount`、`courseCount`、`currentSemesterCount`、`pendingChangeCount`、`pendingReviewCount`、`role`、`studentCount`、`teacherCount`、`teachingClassCount` |
| 17 | `teacher1 teaching-class scope` | teacher1 教学班范围返回 200，`records=4`、`total=4` |
| 18 | `student1 own scores` | student1 本人成绩返回 200，`records=10`、`total=10` |

> 说明：18 项为脚本化 HTTP/API 与响应头检查，不等同于真实浏览器人工视觉走查，也不替代系统界面截图。真实 Chrome/Edge 在 1024/1366/1920 宽度的人工走查仍未执行。此外，18 项脚本登录请求未携带浏览器 `Origin` 头；真实浏览器同源 POST 暴露的 `403 Invalid CORS request` 已在修复后以 9.2 第 10 行的 10 项定向回归覆盖。

### 9.4 结论与边界

- Docker Compose 三服务部署已在实机通过：`up -d --build`、三服务 `healthy`、空卷初始化 48/48 PASS、HTTP/API 冒烟 18/18 PASS、`restart`、`down` 保留卷重建、唯一一次 `down -v` 空卷初始化、最终 `up -d --build` 均成功。
- 首次冒烟发现的 Nginx 安全响应头继承缺陷已真实定位、修复并回归（15/16 → 18/18），修复内容已包含在交付的 `frontend/nginx.conf` 中。
- 最终三服务日志未发现 `ERROR`/`FATAL`/`Exception`/`Traceback`；5 行 `[Warning]` 均为 MySQL 初始化/自签 CA/pid-file 提示，不是应用运行错误。
- 真实浏览器登录暴露的 Docker 同源 CORS 缺陷已真实定位、修复并回归（10/10 PASS）：Docker 默认 `APP_CORS_ORIGINS=http://localhost:8080,http://127.0.0.1:8080`（可覆盖），非法来源仍被拒绝；18/18 脚本冒烟未覆盖带 `Origin` 的浏览器请求，因此不能以 18/18 代替浏览器登录验证。
- 本节结果不改变第 7 节其余未执行边界：真实浏览器多分辨率人工走查与系统截图、WPS 实开与人工视觉验收、正式 PDF、Office/WPS 实开 XLSX、1 万条成绩性能专项压测、完整原始 AI 对话导出仍未完成。

## 10. 结论

- 数据库脚本在本地便携 MySQL 8.4.10 上从零重导成功，48 项完整性校验全部通过（48/48 PASS，FAIL = 0）；Docker Compose 容器 MySQL 8.4.13 的空卷初始化同样为 48/48 PASS。
- 后端 `mvn clean verify` 在本机完成一次干净构建：109 个测试全部通过（0 失败、0 错误、0 跳过），可执行 jar 打包成功。
- 前端 `npm ci` 与 `npm run build` 成功（0 vulnerabilities，2400 modules，10.89 s）。
- 首次源码 ZIP 解压到全新目录后的复测通过：后端 109 tests 全通过（Maven 32.403 s），前端 2400 modules 构建成功（Vite 10.42 s）。
- Docker Compose 实机部署通过：Docker Engine 29.10.2 / Docker Compose v5.8.1 下三服务 `healthy`，空卷初始化 SQL 48/48 PASS，扩展 HTTP/API 冒烟 18/18 PASS；`restart`、`down` 保留卷重建、唯一一次 `down -v` 空卷初始化、最终 `up -d --build` 均通过，最终三服务日志 `ERROR`/`FATAL`/`Exception`/`Traceback` 均为 0。首次冒烟发现并修复 Nginx 安全响应头继承缺陷（15/16 → 18/18）；真实浏览器同源登录暴露的后端 CORS 白名单未含 `8080` 来源导致的 `403 Invalid CORS request` 也已修复（Docker 默认允许 `http://localhost:8080,http://127.0.0.1:8080`），仅重建 `backend` 后定向回归 10/10 PASS。
- 正式报告已按学校原版模板套版并生成 Word 文件：唯一一次 Microsoft Word 自动化实开成功更新 1 个目录与 69 个域并保存为 42 页，只读结构复核 40/40 PASS；原始 COM 记录为 `partial`（保存后哈希因文件占用失败，PDF 导出未尝试），按要求未重试；WPS 未实开，人工视觉验收待负责人完成，当前没有正式 PDF。
- GitHub 远程推送与隐私清理已完成：公开仓库 <https://github.com/cellininatexas-glitch/Javaweb-grade-system>，经负责人添加的仓库 Deploy Key 以 SSH 推送（未使用 `gh`）；最终隐私清理阶段已重写 `main` 历史并以 `git push --force-with-lease origin main` 更新远端，远端 `main` 不再指向旧历史；源码与可达历史中的个人身份信息及学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名与 JWT 默认密钥中的学校标识均已脱敏。该事项为代码托管状态，不构成本报告的自动化测试结论，详见 `docs/dev-log.md` 阶段 9。
- 以上为真实执行的自动化与部署验证证据；未执行的万级压测、真实浏览器走查、Office/WPS 实开、WPS 实开报告与人工视觉验收、正式 PDF 导出已逐项声明，不构成本报告的通过结论。
