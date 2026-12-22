# 开发日志（dev-log）

> 项目：大学成绩管理系统（《Java Web 应用》课程设计）  
> 负责人：课程设计项目组｜指导教师：课程指导教师  
> 学年学期：2026—2027 学年第一学期｜记录日期：2026-12-21；Docker 实机验证与文档回填：2026-12-22（Asia/Shanghai）  
> 说明：本日志只记录**实际执行过**的命令、真实输出与真实问题；未执行事项明确标注“未执行”。所有演示数据、账号与姓名均为课程演示用途的虚构数据。

## 阶段 0：环境准备（2026-12-21）

### 0.1 工作目录确认

```powershell
Get-Location
# Path
# ----
# <workspace>
```

初始目录仅含空的 `outputs/` 与 `work/`，无既有项目代码，无需覆盖复用。项目根目录定为 `outputs/grade-system/`（交付源码），MySQL 数据与工具链放置于 `work/`（不入库、不入压缩包）。

### 0.2 环境检测真实输出

| 项 | 检测命令 | 实际结果 | 结论 |
|---|---|---|---|
| JDK（PATH 默认） | `java -version` | `java version "1.8.0_141"`（Oracle JDK 8，位于 `<local-jdk8>`） | 不满足 Boot 4，**不使用** |
| JDK 21 | `& "C:\Program Files\Java\jdk-21.0.10\bin\java.exe" -version` | `java version "21.0.10" 2026-01-20 LTS`；环境变量 `JAVA_HOME=C:\Program Files\Java\jdk-21.0.10` 已指向该 JDK | **采用 JDK 21.0.10**，Maven 运行时实际使用它 |
| Maven | `Get-Command mvn` → 缺失；`C:\spring_tools\apache-maven-3.9.9\bin\mvn.cmd -v` | `Apache Maven 3.9.9`，`Java version: 21.0.10 ... Default locale: zh_CN, platform encoding: UTF-8` | 可用（独立路径，未写入系统 PATH） |
| Node | `node -v` | `v24.19.0` | 满足 Vite 7 要求（≥20.19 或 ≥22.12） |
| npm | `npm -v` | `11.17.0` | 可用，前端包管理器选 npm，保留 `package-lock.json` |
| pnpm | `pnpm -v` | `12.5.1` | 可用但本项目不使用，避免双包管理器锁文件混用 |
| Git | `git --version` | `git version 2.55.0.windows.3` | 可用 |
| Git 身份 | `git config --global user.name/email` | 未配置（全局 config 不可读） | 仓库内使用**本地**配置（Project Maintainer / maintainer@users.noreply.github.com），不写全局配置 |
| Docker | `Get-Command docker` → 缺失；`wsl --status` | 开发阶段当时 Docker 未安装；WSL 未安装（提示需 `wsl --install`，需管理员并重启） | 开发阶段当时无法实测 Docker；阶段 8 先生成部署文件与操作步骤并如实标注“未执行”。后续由项目负责人启用并重启 Docker Desktop，2026-12-22 已补齐实机验证（见阶段 8） |
| gh CLI | `Get-Command gh` → 缺失 | 无 | 开发阶段本机无 `gh`；阶段 9 先完成本地 Git 历史，后续由负责人添加仓库 Deploy Key 后改用 SSH 完成远程推送（未使用 `gh`） |
| MySQL | `Get-Command mysql` → 缺失 | 系统未安装 MySQL 客户端/服务端；3306 端口已被系统受保护进程占用 | 在工作区自行部署 **MySQL 8.4.10 便携版**（见 0.3） |
| Python | `python --version` | `3.10.5`，已装 `python-docx 1.2.0`、`openpyxl 3.1.5`、`matplotlib 3.10.9`、`pillow 12.3.0`、`lxml 6.1.3`、`requests 2.34.2` | 用于种子数据生成、报告草稿与辅助校验 |
| 操作系统 | `[Environment]::OSVersion.VersionString` | Windows 11 家庭版中文版，`Microsoft Windows NT 10.0.26200.0` | — |
| 网络 | `Invoke-WebRequest -Method Head` | Maven Central 200、npm registry 200 | 可下载依赖 |
| 资源 | `Win32_OperatingSystem.FreePhysicalMemory` / C 盘剩余 | 内存空闲约 4.38 GB，C 盘剩余约 39.12 GB | 满足 Maven + Vite + 便携 MySQL 并行需要 |

**缺失项与处理方式**

1. **Docker Desktop / WSL2**（历史记录，后续已完成）：开发阶段需要管理员权限安装并重启，交由项目负责人执行：
   ```powershell
   # 以管理员身份打开 PowerShell
   wsl --install
   # 重启后安装 Docker Desktop（https://www.docker.com/products/docker-desktop/），启用 WSL2 引擎
   docker version
   docker compose version
   docker run --rm hello-world
   ```
   后续进展（2026-12-22）：项目负责人已启用并重启 Docker Desktop；编码代理随后执行了阶段 8 的 `docker compose up -d --build` 等实机验证，结果见阶段 8。开发阶段在此之前未声称 Docker 已验证。
2. **GitHub 凭据 / gh**：开发阶段本机无 `gh` 与 GitHub 凭据；后续由项目负责人创建仓库并添加带写权限的 Deploy Key，再以 SSH 完成远程推送，过程见本日志阶段 9 与 `docs/05-deployment.md` 第 5 节。
3. **学校报告模板《Java Web 课程设计报告模板 .docx》**：阶段 0 在 `Documents`、`Desktop`、`Downloads` 中暂未检索到；后续负责人补充提供 `D:/cxdownload/Java Web课程设计报告模板 .docx`，阶段 10 已按该原版模板完成正式 DOCX 套版、目录/域更新与只读结构复核。WPS 未实开，人工视觉验收与正式 PDF 导出仍待负责人完成。

### 0.3 便携式 MySQL 8.4.10 实际部署（替代缺失的本机 MySQL）

本机没有 Docker 与 MySQL，但课程要求 SQL 必须在真实 MySQL 8.4 上执行，因此下载官方 Windows ZIP 并以普通用户进程方式运行（不写系统目录、不注册服务、不需要管理员）：

```powershell
curl.exe -L -o work\tools\mysql-8.4.10-winx64.zip https://cdn.mysql.com/archives/mysql-8.4/mysql-8.4.10-winx64.zip
# 实际下载 280,672,277 字节
tar.exe -xf work\tools\mysql-8.4.10-winx64.zip -C work\tools\mysql
& work\tools\mysql\mysql-8.4.10-winx64\bin\mysqld.exe --initialize-insecure --basedir=... --datadir=work\mysql-data
# 首次尝试端口 3306：error.log 报 "Do you already have another mysqld server running on port: 3306 ?" → 改用 3307（不重复重试 3306）
# 第二次启动（work\my.ini: port=3307, utf8mb4, default-time-zone=+08:00, innodb_buffer_pool_size=128M, performance_schema=OFF）
& work\tools\mysql\mysql-8.4.10-winx64\bin\mysqladmin.exe --host=127.0.0.1 --port=3307 --user=root ping
# 输出：mysqld is alive
```

随后创建库与账号（仅本地开发用，真实 `.env` 不入库）：

```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY '（本地演示密码，不入库）';
CREATE DATABASE grade_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE grade_system_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'grade_app'@'%' IDENTIFIED BY '（本地演示密码，不入库）';
GRANT ALL PRIVILEGES ON grade_system.* TO 'grade_app'@'%';
GRANT ALL PRIVILEGES ON grade_system_test.* TO 'grade_app'@'%';
```

`SELECT VERSION()` 实测为 `8.4.10`；应用账号 `grade_app` 只能访问上述两个库。演示环境密码仅用于本地课程演示，`README.md` 与 `.env.example` 中均为示例值，真实本地 `.env` 不进入 Git。

## 阶段 1：需求分析（完成）

产出 `docs/01-requirements.md`（约 18 KB），覆盖：

- 产品定位、三类角色（管理员/教师/学生）职责与数据范围，以及 RBAC 权限基线（3 个角色、37 项权限，实际分配为 ADMIN 37 / TEACHER 12 / STUDENT 6）。
- 九大业务域需求：认证与个人中心、用户与角色权限、七类基础教务数据、教学班与名单、成绩录入与计算、提交审核、已通过成绩变更申请、查询统计与 GPA、导出与日志审计。
- 三条核心状态机：教学班 `DRAFT → PUBLISHED → CLOSED`；成绩 `DRAFT / SUBMITTED / APPROVED / REJECTED`；变更申请 `PENDING → APPROVED / REJECTED`。
- 成绩口径：总评 `(平时×比例 + 期中×比例 + 期末×比例) / 100`，`BigDecimal`、`HALF_UP` 保留两位；缺考/作弊总评 0.00；缓考总评为 NULL 且不参与统计与 GPA；绩点阶梯与学分加权 GPA。
- 非功能指标（性能、安全、可用性、完整性、兼容性、可维护性、可移植性）、系统边界与 P1/P2 未实现项、验收基线。

门禁自查：P0 范围与第 3 节一致；教师“仅本人教学班”、学生“仅本人已通过成绩”的数据范围明确；状态机与退回重提、变更审批规则完整；无范围矛盾。**通过，可进入阶段 2。**

## 阶段 2：系统总体架构设计（完成）

产出 `docs/02-architecture.md`、`docs/api.md`，并实际执行依赖解析核对版本（Maven `dependency:tree`，日志 `work/dependency-tree.txt`）：

| 层 | 最终核验版本 |
|---|---|
| Spring Boot / Java / Maven | 4.2.1（模块化 `spring-boot-starter-webmvc`）/ OpenJDK 21.0.10 / 3.9.9 |
| Spring Security / JJWT / BCrypt | 7.2.1 / 0.13.0 / BCrypt(10) |
| MyBatis-Plus / mybatis-spring | 3.5.19（Boot 4 Starter）/ 4.1.0 |
| Jackson / Tomcat / HikariCP | Jackson 3.1.9（JJWT 传递 Jackson 2.21.9 为已知边界）/ 11.0.30 / 7.1.0 |
| MySQL Connector/J / Apache POI / springdoc | 26.10.0 / 5.5.1 / 3.3.0（仅 dev 开启） |
| JUnit / Mockito / AssertJ | 6.1.3 / 5.24.0 / 3.27.7 |
| Vue / TypeScript / Vite / vue-tsc | 3.5.48 / 5.9.3 / 7.3.8 / 3.4.4 |
| Element Plus / Pinia / Router / Axios / ECharts | 2.14.10 / 3.0.4 / 4.6.5 / 1.22.0 / 6.1.0 |

设计结论：

- 前后端分离：浏览器 → Vue 3 SPA → `/api/v1` REST → Controller（`@PreAuthorize` + 参数校验）→ Service（状态机、数据范围、事务、计算）→ Mapper（MyBatis-Plus + `QuerySpec/SqlProvider` 参数绑定）→ MySQL 8.4。
- 认证采用无状态 JWT；`JwtAuthenticationFilter` 每次从数据库重查账号状态与权限，禁用账号立即失效；退出仅写日志、不吊销无状态 token，语义已写入文档。
- 统一响应 `ApiResponse<T>`、分页 `PageResult<T>`、业务异常 `BusinessException`、全局异常处理；错误码与 401/403 约定见 `docs/api.md`。
- 事务边界：教学班发布/关闭、成绩批量保存/提交/整班审核、变更申请审批；并发控制：成绩 `version` 乐观锁；数据库生成列唯一索引保证“同一成绩至多一条待审申请”“全库至多一个当前学期”。
- `docs/api.md` 按 8 个控制器列出全部接口、权限码、数据范围与请求参数，作为前后端联调与集成测试的共同依据。

门禁自查：Boot 4 依赖经实际解析与后续 109 项测试验证；API 格式统一；目录结构清晰。**通过，可进入阶段 3。**

## 阶段 3：数据库设计（完成）

产出 `sql/01_schema.sql`、`sql/02_seed.sql`（1,012,586 字节）、`sql/03_validate.sql`、`sql/tools/gen_seed.py`、`docs/03-database.md`。

- 共 **19 张表**：权限域 6（`sys_user`、`sys_role`、`sys_permission`、`sys_user_role`、`sys_role_permission`、`sys_operation_log`）、教务基础域 7（`college`、`major`、`class_info`、`student`、`teacher`、`course`、`semester`）、教学业务域 3（`teaching_class`、`teaching_class_clazz`、`teaching_class_student`）、成绩与审计域 3（`score`、`score_change_request`、`score_audit_log`）；InnoDB、`utf8mb4_0900_ai_ci`、外键/唯一键/CHECK/生成列唯一索引共同兜底。
- 种子数据真实规模（`grade_system` 重导后实查）：用户 259、角色 3、权限 37、用户角色 259、角色权限 55、学院 3、专业 6、行政班 8、学生 240、教师 18、课程 20、学期 3、教学班 40、教学班-行政班 48、名单 1440、成绩 1428、变更申请 5、成绩审计 122、操作日志 22。
- 成绩分布：`APPROVED 1260 / DRAFT 78 / REJECTED 30 / SUBMITTED 60`；标记 `NORMAL 1360 / CHEAT 20 / ABSENT 25 / DEFERRED 23`；变更申请 `APPROVED 2 / PENDING 2 / REJECTED 1`；覆盖多学院、多专业、多班级、多课程、三学期与各业务流程场景。
- 关键约束问题与修复：`score_change_request.pending_score_id` 改为 STORED 生成列 + 唯一索引，由 MySQL 保证同一成绩至多一条待审申请（见对应历史提交记录）；`semester.current_flag` 同样用生成列唯一索引保证至多一个当前学期；成绩 `(teaching_class_id, student_id)` 唯一；`score.version` 作为乐观锁版本；审计日志只增不删。
- 最终在便携 MySQL 8.4.10 的 `grade_system` 上重新导入 `01_schema.sql → 02_seed.sql`，并执行只读 `03_validate.sql`：**48 / 48 PASS，FAIL = 0**（完整输出 `docs/validation-output.txt`；该文件已去除 `mysql.exe` 的密码命令行提示行，该提示不是校验失败）。

门禁自查：SQL 在 MySQL 8.4 实际执行；约束、索引与生成列有效；48 项校验全部通过；演示账号 BCrypt 哈希可用（后续登录集成测试验证）。**通过，可进入阶段 4。**

## 阶段 4：前后端项目初始化（完成）

- 后端：`backend/pom.xml` 使用 Spring Boot 4.2.1、Java 21，分包 `common/config/controller/dto/mapper/security/service`；`GradeSystemApplication` 启动，配置 `application.yml`、`application-dev.yml`、`application-docker.yml` 与测试专用 `application-test.yml`。
- 前端：`frontend/` 使用 Vue 3.5.48 + TypeScript 5.9.3 + Vite 7.3.8 + Element Plus 2.14.10 + Pinia + Vue Router + Axios + ECharts，保留 `package-lock.json`，配置 Vite `/api` 代理与 `vue-tsc` 类型检查。
- Git：在项目根目录 `git init`，仅设置仓库本地 `user.name/user.email`；`.gitignore` 排除 `backend/target/`、`frontend/node_modules/`、`frontend/dist/`、日志、`.env`、上传目录、IDE 文件与压缩包。
- 首次提交：`chore: 初始化课程设计工程、数据库脚本与后端核心模块`，仓库无构建产物。
- 本机启动验证：便携 MySQL 8.4.10 + 后端 + 前端本地联调，接口冒烟脚本（`work/api_smoke.py`）执行登录、权限菜单、基础数据、教学班、成绩、统计、导出等 35 项检查，结果文件 `work/api_smoke_result.json` 记录 **35/35 ok**（该文件为开发期历史记录，位于工作区，不进入源码包与正式测试报告通过项）。

门禁自查：项目骨架可编译启动；前端生产构建通过；首次提交干净。**通过，可进入阶段 5。**

## 阶段 5：核心业务模块开发（完成）

后端最终包含 8 个 REST 控制器、9 个 Service、3 个 Mapper 接口（另有 QuerySpec、SqlProvider 辅助类）与 6 个 DTO 文件，核心闭环逐项落地：

| 模块 | 实现要点 | 主要类 / 接口 |
|---|---|---|
| 登录认证与个人中心 | JWT 登录、`/auth/me` 返回资料/权限/菜单、联系方式维护、原密码校验改密、无状态退出记日志；无自助注册；禁用账号旧 token 立即失效 | `AuthController`、`AuthService`、`JwtService`、`JwtAuthenticationFilter`、`SecurityConfig` |
| RBAC 与系统管理 | 用户分页/新增/修改/启禁用/重置密码，角色权限树维护；内置管理员与 ADMIN 权限保护；不提供用户删除 | `SystemController`、`SystemService` |
| 基础教务数据 | 学院、专业、班级、学生、教师、课程、学期 7 类数据的分页筛选与 CRUD；引用保护；创建学生/教师联动创建账号；当前学期唯一；选课/录入窗口 | `BaseDataController`、`BaseDataService` |
| 教学班与名单 | 草稿新建/修改/删除；关联行政班发布生成名单；选课窗口内补选/退选；关闭教学班；教师仅本人教学班，管理员全局 | `TeachingClassController`、`TeachingClassService` |
| 成绩录入与计算 | 教师按本人教学班读取录入表；服务端 `GradeCalculator` 计算总评；正常/缺考/缓考/作弊标记；批量事务保存草稿；`version` 乐观锁；整班完整性校验后提交；管理员无录入权限 | `ScoreController`、`ScoreService`、`GradeCalculator` |
| 提交与审核 | 管理员分页查看待审核教学班；整班通过或退回（原因必填 ≤500 字）；退回后教师修改再提交；审核写成绩审计日志 | `ScoreService`、`ScoreController` |
| 成绩变更申请 | 教师对本人教学班已通过成绩发起；原值/新值/理由与附件（PDF/PNG/JPG 魔数校验、≤5MB、UUID 重命名）；数据库唯一待审；管理员审批后更新成绩并写审计；驳回原因必填 | `ChangeRequestController`、`ChangeRequestService` |
| 查询、统计与导出 | 三角色数据范围隔离；多条件分页/排序；分数段、均分、及格率、优秀率、排名、学期趋势、学生 GPA；Apache POI `SXSSFWorkbook` 三类 XLSX 导出，中文文件名 `filename*=UTF-8''` | `ScoreService`、`StatisticsController`、`StatisticsService`、`ExcelExportService` |
| 日志审计 | 操作日志由拦截器记录登录与写操作（不记录密码/token）；成绩审计日志记录提交/审核/变更/名单事件；仅管理员查询 | `OperationLogInterceptor`、`LogController` |

真实问题与修复（均有对应提交）：

1. 对应历史提交 修复变更申请列表教师端字段映射错误，避免教师看不到本人申请。
2. 对应历史提交 增加 `pending_score_id` 生成列唯一索引与数据库约束，根治同一成绩并发产生多条待审申请。
3. 对应历史提交 修复 `SqlProvider` 动态条件 XML 转义问题，以及选项接口权限/分页截断问题。
4. 对应历史提交 补齐教学班关闭条件（仅 PUBLISHED 且无 SUBMITTED 成绩）、关闭后名单与成绩冻结、草稿删除条件。
5. 对应历史提交 精确化 `.gitignore` 的日志规则并把前端日志页面纳入版本管理。

门禁自查：各模块编译通过；接口冒烟与后续集成测试覆盖权限、状态机、事务与越权场景；关键业务均走真实 MySQL。**通过，可进入阶段 6。**

## 阶段 6：前后端联调（完成）

前端最终包含 19 个 `.vue` 文件（其中 `views/` 下 15 个页面），全部页面接真实 `/api/v1` 接口，无静态假数据：

- 认证与布局：`Login.vue`、`MainLayout.vue`、`SideNav.vue`、`stores/auth.ts`、`router/index.ts`；路由守卫与权限菜单由后端 `/auth/me` 下发，401 清登录态跳转登录页，403 显示错误页。
- 业务页面：`Dashboard.vue`、`CrudView.vue`（学院/专业/班级/学生/教师/课程/学期基础数据）、`TeachingClasses.vue`、`ScoreEntry.vue`、`ScoreReview.vue`、`Scores.vue`、`ChangeRequests.vue`、`Statistics.vue`、`Users.vue`、`Roles.vue`、`OperationLogs.vue`、`AuditLogs.vue`、`Profile.vue`、`ErrorMessage.vue`。
- 交互规范：加载态、空态、错误提示、确认弹窗、表单校验与后端校验一致；ECharts 图表数据来自 `/statistics/*` 真实统计；侧栏随权限变化，按钮权限与后端 `@PreAuthorize` 对应；响应式样式包含 1024 宽度侧栏折叠与表格横向滚动。
- 构建验证（最终一次，日志 `work/final-npm-build.log`）：
  ```text
  npm ci         → added 147 packages, audited 148 packages, found 0 vulnerabilities（有 npm 对 esbuild install script 的 allow-scripts 提示）
  npm run build  → vue-tsc -b && vite build 成功，vite v7.3.8，2400 modules transformed，built in 10.89s
  ```
- 说明：未做真实 Chrome/Edge 在 1024/1366/1920 宽度的人工走查，也未取得系统界面截图；构建成功不等同于视觉验收，已在测试报告第 7 节如实列为未执行项。

门禁自查：全部页面与按钮均有真实接口；三角色主流程由接口集成测试走通；401/403 处理与前端构建通过。**通过，可进入阶段 7。**

## 阶段 7：测试数据生成和功能测试（完成）

产出 `docs/04-test-report.md`（与 `docs/test-report.md` 同源一致）、`docs/validation-output.txt`、`backend/src/test/` 7 个测试文件（6 个测试类 + 1 个集成测试基类）。

1. **数据库完整性测试**：最终重导 `grade_system` 后执行 `sql/03_validate.sql`，48 项检查全部通过（48/48 PASS，FAIL = 0），覆盖表行数、外键/唯一/CHECK 约束、状态分布、名单与成绩一致性、总评重算、GPA 与审计记录。
2. **后端自动化测试**：最终执行一次
   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
   C:\spring_tools\apache-maven-3.9.9\bin\mvn.cmd clean verify -f backend\pom.xml
   ```
   结果：**Tests run: 109, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS，Total time: 42.714 s**，完成于 2026-12-21T17:46:26+08:00；同时生成可执行 jar。完整日志 `work/final-mvn-verify.log`，分类统计来自 `backend/target/surefire-reports/`：
   - `GradeCalculatorTest`：44 次（19 个 `@DisplayName` 用例组，含参数化），覆盖加权计算、HALF_UP、分项必填、比例校验、缺考/作弊/缓考、绩点阶梯、GPA。
   - `AuthApiIntegrationTest`：15 次；`AdminAndTeachingApiIntegrationTest`：14 次；`ScoreWorkflowApiIntegrationTest`：13 次；`ChangeRequestApiIntegrationTest`：9 次；`QueryStatisticsApiIntegrationTest`：14 次。
   - 集成测试使用 `@SpringBootTest + MockMvc + 真实 MySQL 8.4 测试库 grade_system_test`，不使用 H2；测试执行后测试库会被改动，演示库 `grade_system` 保持干净基线。
3. **前端构建验证**：`npm ci` 0 vulnerabilities；`npm run build` 成功（vue-tsc 类型检查 + Vite 生产构建，2400 modules，10.89 s）。
4. **测试用例记录**：测试报告第 4.3 节列出 54 条真实执行用例，第 4.4 节给出 84 个用例组 / 109 次执行完整索引；全部结果来自 Surefire 报告与测试断言，无跳过、无模拟数据库。
5. **真实问题与修复记录**：本阶段测试报告第 6 节当时记录 15 条，包括 JDK 8 默认路径、Boot 4 模块化 Starter/Security 7/Jackson 3 适配、MyBatis-Plus Boot 4 兼容、动态 SQL 转义、老师端变更申请映射、教学班冻结、唯一待审生成列、3306 端口冲突、PowerShell 参数写法、测试库污染等；阶段 8 实机验证又发现 Nginx 安全响应头继承缺陷并修复，作为第 16 条补入测试报告第 6 节。开发阶段被列为遗留的 Docker 环境限制已随负责人启用 Docker Desktop 而解决；学校模板已补齐；原始 AI 对话导出仍为遗留。

门禁自查：自动化用例远超 25 条且全部通过；失败项已修复并回归；测试数据覆盖全部场景；未执行项已明确声明。**通过，可进入阶段 8。**

## 阶段 8：Docker Compose 实机部署验证（2026-12-22 完成）

### 8.1 交付配置

- `backend/Dockerfile`：多阶段构建（`maven:3.9-eclipse-temurin-21` 构建 → `eclipse-temurin:21-jre` 运行），非 root 运行用户、健康检查。
- `frontend/Dockerfile`：`node:22-alpine` 构建 → `nginx:1.28-alpine` 提供 SPA 静态资源；`frontend/nginx.conf` 配置 SPA 回退、`/api` 反向代理、静态资源缓存与安全响应头。
- `docker-compose.yml`：`mysql`（`mysql:8.4`，初始化脚本只读挂载 `sql/01_schema.sql`、`02_seed.sql`、`03_validate.sql` 到 `/docker-entrypoint-initdb.d`，数据卷持久化，健康检查）、`backend`（依赖 mysql 健康，读取 `.env` 的 DB/JWT/CORS 变量（Docker 默认 `APP_CORS_ORIGINS=http://localhost:8080,http://127.0.0.1:8080`，可由 `.env` 覆盖），健康检查 `/actuator/health`）、`frontend`（依赖 backend 健康，映射 `APP_PORT` 默认 8080）。
- `.env.example`：全部变量示例与必填说明（`MYSQL_ROOT_PASSWORD`、`MYSQL_PASSWORD`、`APP_JWT_SECRET` ≥32 字节等）。
- `docs/05-deployment.md`：验证状态声明、本机开发启动、Compose 启动/验证/运维/重置、故障排查、GitHub 托管与推送记录、演示账号与路径。

### 8.2 实机环境

- 项目负责人启用并重启 Docker Desktop 后，编码代理于 2026-12-22 在 `outputs/grade-system` 执行实机验证。原始命令、输出与日志保存在工作区 `work/docker-validation/`，冒烟脚本为 `work/docker-smoke-test.py`；这些证据不进入仓库与源码 ZIP。
- Docker client/server `29.10.2`，API `1.57`，容器平台 Linux amd64；Docker Compose `v5.8.1`；容器内 Nginx `1.28.3`；`mysql:8.4` 镜像实际运行 MySQL `8.4.13`。
- 服务：`grade-system-mysql`、`grade-system-backend`、`grade-system-frontend`，最终均为 `healthy`；自定义 bridge 网络 `grade-system-net`；命名卷 `grade-system-mysql-data`、`grade-system-uploads`；仅对外暴露 `0.0.0.0:8080 -> 80/tcp`（含 IPv6 映射），MySQL `3306/tcp` 未映射宿主机。
- 镜像：`grade-system-backend:latest` 约 697MB、`grade-system-frontend:latest` 约 94.9MB、`mysql:8.4` 约 1.09GB。
- 项目根 `.env` 已存在且被 `.gitignore` 忽略，含随机真实密钥；仓库、文档与源码包均不记录其值。

### 8.3 真实验证序列与结果

1. 首次 `docker compose up -d --build` 成功；`mysql → backend → frontend` 按 `depends_on: condition: service_healthy` 顺序就绪，三服务 `healthy`。
2. 空卷首次初始化由 MySQL 官方入口依次执行 `sql/01_schema.sql`、`02_seed.sql`、`03_validate.sql`，校验输出 **48/48 PASS，FAIL = 0**；数据库为 19 表、259 用户、240 学生、1428 成绩、31 条操作日志。
3. 首次 HTTP 冒烟 **15/16 PASS**，唯一失败为 `/` 与静态资源缺少 `X-Content-Type-Options`、`X-Frame-Options`、`Referrer-Policy`。定位根因：Nginx 子级 `location` 中出现 `add_header` 后不会继承 `server` 级 `add_header`。修复 `frontend/nginx.conf`：在静态资源 location 与 `location = /index.html` 中显式重复三项安全头，并为 `Cache-Control` 与安全头统一加 `always`；重建前端容器后复测。
4. 修复后扩展 HTTP/API 冒烟 **18/18 PASS**：`/` 返回 Vite SPA HTML（标题“大学成绩管理系统”）；静态 JS 200，gzip 与长缓存正确；`/`、静态资源、`/healthz` 均带三项安全头；`/healthz` 返回 `200 ok`；`/login` SPA history 回退 200；未登录访问 `/api/v1/statistics/overview` 经 Nginx 返回 401；`admin / Admin@123`、`teacher1 / Teacher@123`、`student1 / Student@123` 登录成功，`/auth/me` 权限数分别为 37/12/6；管理员统计概览 200；teacher1 教学班范围 4 条；student1 本人成绩 10 条。
5. 后端容器内 `/actuator/health` 为 `UP`；前端容器访问 `http://backend:8080/actuator/health` 也为 `UP`。
6. `docker compose restart` 后三服务 `healthy`，数据保留（19 表、240 学生、1428 成绩、122 成绩审计、31 条操作日志）；冒烟 **18/18 PASS**。
7. `docker compose down`（不删卷）再 `docker compose up -d` 后容器与网络重建、命名卷保留：19 表、259 用户、240 学生、1428 成绩保留，操作日志 34 条；冒烟 **18/18 PASS**。
8. 唯一一次 `docker compose down -v` 后从空卷重建：初始化脚本自动重跑，SQL **48/48 PASS**；恢复种子基线 19 表、259 用户、240 学生、1428 成绩、22 条操作日志；冒烟 **18/18 PASS**。
9. 最终 `docker compose up -d --build` 成功，三服务 `healthy`；最终数据库检查 19 表、240 学生、1428 成绩、122 成绩审计、28 条操作日志（22 条初始 + 冒烟登录等写操作日志）；最终冒烟 **18/18 PASS**。
10. 最终三服务日志 `work/docker-validation/42-final-all-services.log` 扫描结果：`ERROR`、`FATAL`、`Exception`、`Traceback` 均为 **0**；`[Warning]` 共 **5 行**（MySQL 空密码初始化提示 1 条、自签 CA 2 条、pid-file 权限 2 条），均非应用运行错误。
11. 真实浏览器从 `http://localhost:8080/login` 登录时返回 `403 Invalid CORS request`。定位：浏览器同源 `POST /api/v1/auth/login` 仍携带 `Origin: http://localhost:8080`，而 Spring Security 的 CORS 白名单仅含开发端口 `5173`，请求在进入认证逻辑前被拒绝；原 18 项脚本冒烟未携带 `Origin` 头，故未覆盖。修复：`backend/src/main/resources/application-docker.yml` 与 `docker-compose.yml` 为 Docker 默认加入 `http://localhost:8080,http://127.0.0.1:8080`（可用 `APP_CORS_ORIGINS` 覆盖），`.env.example` 补充说明；仅执行 `docker compose up -d --build backend` 重建后端后，带 `Origin` 定向回归 **10/10 PASS**（三角色登录与 `/auth/me` 权限 37/12/6、预检 200、非法来源仍 403、无 `Origin` 客户端正常）。

### 8.4 证据与边界

- 关键证据：`10-http-smoke-before-fix.txt/.json`（修复前 15/16）、`10-http-smoke.txt/.json` 与各轮 `20/28/36/41-*-http-smoke.txt/.json`（均 18/18）、`12/19/27/35/40-*-db-counts.txt`、`37-final-up-build.log`、`38-final-compose-ps.txt`、`42-final-all-services.log`、`43-final-environment.txt`、`44-cors-login-after-fix.txt/.json`（CORS 定向回归 10/10 PASS）、`45-cors-backend-rebuild.log`；均位于工作区 `work/docker-validation/`，不复制进仓库或源码 ZIP。
- 真实浏览器人工走查与系统界面截图仍未执行；本轮 HTTP/API 冒烟为脚本化接口与响应头验证，不等同于人工视觉验收。WPS 实开、正式 PDF、Office/WPS 实开 XLSX、1 万条成绩性能专项压测与完整原始 AI 对话导出仍未完成。

## 阶段 9：GitHub 代码管理（远程推送已完成）

- 开发阶段本机无 `gh` CLI，亦无 GitHub 凭据，最初仅完成本地 Git 历史与推送步骤，未创建远程仓库、未执行 `git push`。
- 本地仓库提交历史按阶段推进，最初为 12 个代码/配置/测试/文档提交（各阶段提交），提交信息使用 `feat/fix/test/chore/docs` 前缀；本日志与配套文档提交后历史进一步增加。
- 已核对 `git ls-files`：无 `target/`、`node_modules/`、`dist/`、`.env`、日志、上传附件或压缩包；`.env.example` 仅含示例值。
- **后续实际推送（最终状态）**：项目负责人在 GitHub 创建公开仓库 <https://github.com/cellininatexas-glitch/Javaweb-grade-system> 并添加带写权限的仓库 Deploy Key；随后使用该 Deploy Key 以 SSH 完成推送（未使用 `gh` CLI；私钥仅保存在本机 `~/.ssh`，不进入仓库，仓库中不保存任何凭据）。
- 远端仓库为 **SHA-256 对象格式**（初始提交 `已匿名化的历史初始提交`，仅含 README），本地原仓库为 SHA-1，直接 fetch 报 `fatal: mismatched algorithms: client sha1; server sha256`。未重复尝试直接操作该远端，改为在独立目录 `work/github-push-sha256` 以 `git init --object-format=sha256` 初始化 SHA-256 仓库，用 `git fast-export` → `git fast-import` 转换本地历史，再以 `git merge --allow-unrelated-histories -s ours origin/main` 合并远端初始提交。
- 初次推送命令为普通 `git push origin main`，当时远端初始提交与本地完整历史均保留：首次推送后远端 `main` 为 `已匿名化的历史合并提交`（转换后的 15 条本地提交 + 远端初始提交 + 合并提交，共 17 条）；GitHub 状态回填提交推送后为 18 条；本轮 Docker 实机验证与文档回填提交经同一 SHA-256 副本 `work/github-push-sha256` 普通推送后为 19 条；随后 Docker 同源浏览器登录 CORS 403 修复提交继续以普通 `git push origin main` 推送后为 **20 条**。
- **最终隐私清理（强制更新）**：为移除公开仓库源码与历史中的个人身份信息与学校标识，重写 `main` 的全部 20 条可达提交，替换姓名、学号、教师姓名、班级、本机用户名/路径、个人邮箱与旧提交引用，并清除学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名及 JWT 默认密钥中的学校标识，将所有提交作者/提交者统一为 `Project Maintainer <maintainer@users.noreply.github.com>`；随后使用 `git push --force-with-lease origin main` 更新远端。强制推送后远端 `main` 不再指向旧历史，但 GitHub 服务端对旧不可达对象的缓存/回收可能存在延迟，因此不能宣称 GitHub 后台已即时物理删除旧对象。
- 本机 `outputs/grade-system` 为 SHA-1 格式仓库（未配置 remote），`work/github-push-sha256` 为 SHA-256 转换与推送副本；两者均已完成个人与学校信息历史脱敏及文档状态同步。
- 开发阶段交付给负责人的推送步骤（历史记录，已由上述实际推送完成）：

  ```powershell
  # 1) 在 GitHub 网页新建空仓库（不要勾选 README/.gitignore/License），例如 grade-system
  # 2) 在项目根目录执行（替换为你的用户名与仓库名）
  git remote add origin https://github.com/<你的用户名>/grade-system.git
  git branch -M main
  git push -u origin main
  ```

门禁状态：本地提交历史与忽略规则已满足；**远程仓库可公开访问、SSH 推送成功、`main` 最终历史已脱敏并完成强制更新**，本阶段最终状态为完成。

## 阶段 10：设计报告套版与 Word 更新（正式 DOCX 已生成，COM 记录为 partial）

报告生成与核验的真实结果：

- 依据真实代码、DDL 与 MySQL 实查数据生成 8 张图（图 3-1～图 3-5 为结构/布局示意图，图 4-1～图 4-3 为真实数据图表，均不冒充系统截图）。
- 修正报告生成器中的状态机图函数调用、十六进制颜色兼容、图中缺字字符、架构图标签间距、功能模块图遮挡、E-R 图空白与图例布局，并统一正文引用：状态机为图 3-3，数据库 E-R 为图 3-4。
- 负责人后续提供学校原版模板 `D:/cxdownload/Java Web课程设计报告模板 .docx`（SHA-256 `04B67A05F8BBFBC0A30BEF80246D25B88CCE3078290D740663356DF584CBC61C`）；正式报告据此保留封面、页眉、目录与章节框架并替换为项目内容，取消旧版草稿标识。
- 在正式 DOCX `outputs/JavaWeb课程设计报告.docx` 上仅执行一次 Microsoft Word COM 自动化实开尝试（未重试）：`Documents.Open` → `Repaginate` → 更新目录/域 → `Save`。原始记录 `work/word-com-result-final.json/.txt` 为 `status=partial`、`docx_saved=true`，耗时 21.237 s，页数 42，`toc_count=1`，`field_count=69`，`table_count=16`，`inline_shapes=8`，`word_version=16.0`；保存后 DOCX 为 1,991,093 字节，SHA-256 `67EDB2AD0CD38138A10BF7C9AE9545B2DB1255C8FA93CB2506E0E42D9B8DD425`。
- COM 脚本在 `Save()` 后因 Word 仍占用文件而在计算哈希时报错，外层捕获异常，导致 PDF 导出从未尝试：`pdf_status=not_attempted`、`pdf_exists=false`。按要求未重试，也未调用 LibreOffice；当前没有正式 PDF。
- 对 Word 保存后的正式 DOCX 执行只读结构复核（不启动 Word/LibreOffice）：`work/school-report-post-word-check.json/.txt` 为 **40/40 PASS**；确认 ZIP 完整、学校模板未变、67 个标题/目录项/书签/PAGEREF、目录缓存正文页码 1–36、69 个域、16 个表格、8 张内嵌图及图注、无占位符等。
- WPS 未实开，人工视觉验收仍待负责人完成。

## 阶段 11：最终项目检查与提交材料整理（完成，剩余限制如实保留）

最终归档与交付检查的真实结果：

- 最终状态：前一阶段文档回填后本地仓库共 **15 次提交、113 个已跟踪文件**，含根目录 `AI使用说明.md`；GitHub 状态回填提交后本地 SHA-1 仓库为 **16 次提交、113 个已跟踪文件**；Docker 实机验证与文档回填提交后本地 SHA-1 仓库为 17 次提交、SHA-256 推送副本为 19 次提交（均 113 个已跟踪文件）；随后 Docker 同源浏览器登录 CORS 403 修复提交推送后，本地 SHA-1 仓库为 **18 次提交、113 个已跟踪文件**，SHA-256 推送副本为 **20 次提交、113 个已跟踪文件**。最终隐私清理阶段重写两者 `main` 历史并修订最后一条提交，提交数不变；所有提交作者/提交者均统一为 `Project Maintainer <maintainer@users.noreply.github.com>`，远端 `main` 经 `git push --force-with-lease origin main` 更新后不再指向旧历史；学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名及 JWT 默认密钥中的学校标识也已从当前源码与全部可达历史中清除。GitHub 服务端对旧不可达对象的缓存/回收可能延迟。原 SHA-1 仓库未配置 remote，远程推送通过 SHA-256 转换副本 `work/github-push-sha256` 完成，公开仓库：<https://github.com/cellininatexas-glitch/Javaweb-grade-system>。
- 首次基于仓库 HEAD 的 `git archive` 源码包为 **362,793 字节**、155 个 ZIP 条目（解压后 112 个实际文件），严格小于 2,000,000 字节；包含 `sql/01_schema.sql`、`sql/02_seed.sql`、`sql/03_validate.sql`，不含 `.git/`、`target/`、`node_modules/`、`dist/`、实际 `.env`、根目录运行日志或上传附件。
- 首次源码包解压到 `work/verify-zip-20261221/grade-system/` 后完成真实复测：便携 MySQL 8.4.10 重导 `grade_system_test` 成功（19 表、240 名学生、1428 条成绩）；`mvn clean verify -f backend/pom.xml` 得到 **109 tests，0 failures，0 errors，0 skipped，BUILD SUCCESS，32.403 s**，生成可执行 jar；`npm ci` 得到 147 packages、0 vulnerabilities，`npm run build` 转换 **2400 modules** 并成功（Vite 10.42 s）。
- 最终提交（含 Docker 验证文档回填、CORS 修复与计数更新）后按最终 HEAD 再次执行 `git archive` 生成交付源码 ZIP；交付前实测其严格小于 2,000,000 字节，成员集合与 `git ls-files` 一一对应，关键成员（含更新后的 Docker 验证文档、`frontend/nginx.conf`、`docker-compose.yml`、`backend/src/main/resources/application-docker.yml`）与 HEAD 一致，三份 SQL 存在，且无禁止的构建目录、真实 `.env`、运行日志或上传附件。ZIP 的大小与 SHA-256 记录在工作区外部证据 `work/final-delivery-check.txt`，不写入仓库，避免自引用变化。
- 正式报告 DOCX 为 `outputs/JavaWeb课程设计报告.docx`（1,991,093 字节，SHA-256 `67EDB2AD0CD38138A10BF7C9AE9545B2DB1255C8FA93CB2506E0E42D9B8DD425`），已按学校原版模板套版并完成只读结构复核 40/40 PASS。唯一一次 Word COM 成功更新目录/域并保存为 42 页，但原始记录为 `partial`：保存后哈希因文件占用报错，PDF 导出未尝试，按要求未重试。旧版草稿 DOCX/PDF 已仅作为历史证据归档至工作区 `work/`，不列入交付目录。
- 交付材料另含工作区 `outputs/AI使用说明.md` 与仓库内同源副本 `AI使用说明.md`；两者保持完全同步，如实说明 AI 参与范围、真实测试结果、无完整原始 AI 对话导出与全部未执行限制。
- 仍未执行/未完成边界：完整 AI 原始对话导出、WPS 实开与人工视觉验收、正式 PDF 导出、真实浏览器多分辨率走查及系统截图、Office/WPS 实开 XLSX、1 万条成绩性能专项压测。Docker Compose 实机验证已于阶段 8 完成，GitHub 远程推送已在阶段 9 完成，均不再列为未完成项。

## 最终状态汇总

| 阶段 | 状态 | 说明 |
|---|---|---|
| 0 环境准备 | 完成（受限项已记录） | JDK 21、Maven 3.9.9、Node 24、MySQL 8.4.10 便携版；开发阶段 Docker/WSL、gh 缺失，后续由负责人启用 Docker Desktop 并添加 Deploy Key；学校模板后由负责人补充提供 |
| 1 需求分析 | 完成 | `docs/01-requirements.md` |
| 2 架构设计 | 完成 | `docs/02-architecture.md`、`docs/api.md`，依赖实际解析 |
| 3 数据库设计 | 完成 | 19 表、seed 全量数据、48/48 PASS |
| 4 项目初始化 | 完成 | 前后端骨架、首次提交、本地启动与冒烟 35/35 |
| 5 核心业务模块 | 完成 | 认证、RBAC、基础数据、教学班、成绩、审核、变更、统计、导出、日志 |
| 6 前后端联调 | 完成（未做真实浏览器走查） | 全部页面接真实接口；`npm run build` 成功 |
| 7 测试 | 完成 | 109 tests 全通过；54 条用例记录 + 84 组索引；未执行项已声明 |
| 8 Docker | **已完成（2026-12-22 实机验证）** | Docker Engine 29.10.2 / Compose v5.8.1：三服务 `healthy`，空卷 SQL 48/48 PASS，HTTP/API 冒烟 18/18 PASS；`restart`/`down` 保留卷/`down -v` 空卷/最终重建均通过，最终日志 0 ERROR；Nginx 安全头继承缺陷已修复；真实浏览器同源登录暴露的后端 CORS 白名单未含 8080 来源导致的 `403 Invalid CORS request` 已修复（Docker 默认 `APP_CORS_ORIGINS=http://localhost:8080,http://127.0.0.1:8080`，可覆盖），仅重建 backend 后定向回归 10/10 PASS |
| 9 GitHub | **已完成（公开仓库已推送；最终隐私清理已完成）** | 开发阶段无 gh/凭据，仅完成本地历史；后经负责人添加 Deploy Key，以 SSH 推送 SHA-256 转换历史；Docker 验证文档提交后 SHA-256 副本 19 次提交，CORS 修复提交后最终 20 次提交；最终隐私清理阶段重写 `main` 历史并以 `git push --force-with-lease origin main` 更新远端，个人身份信息、旧提交引用及学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名和 JWT 默认密钥中的学校标识均已脱敏，提交身份统一为 `Project Maintainer`，旧不可达对象的 GitHub 服务端缓存/回收可能延迟 |
| 10 设计报告 | 学校原版模板正式 DOCX；Word COM 记录 partial | 已套版并经唯一一次 Word COM 更新目录/域、保存为 42 页（1 个目录、69 个域、16 个表格、8 张内嵌图），只读复核 40/40 PASS；保存后哈希因占用失败，PDF 导出未尝试且未重试；WPS 未实开、人工视觉验收待完成 |
| 11 最终整理 | 完成（剩余限制另列） | 首次 ZIP 解压复测通过；最终源码 ZIP 按最终 HEAD 重建并校验，AI 说明与正式 DOCX 已落盘并复核；Docker 实机验证已完成；当前没有正式 PDF |

### 仍未执行 / 未取得的事项（不得误写为完成）

> Docker Compose 三服务实机验证已于 2026-12-22 完成并通过（见阶段 8），不在本清单内。

1. WPS 实开、报告人工视觉验收与正式 PDF 导出；正式 DOCX 已按学校原版模板套版并经唯一一次 Word COM 更新目录/域后保存（42 页），但保存后哈希因文件占用失败，PDF 导出未尝试且按要求未重试。
2. 完整原始 AI 对话 Markdown 导出（多工具/多轮记录未保存为原始可导出文件，`AI使用说明.md` 如实说明，不伪造）。
3. 真实 Chrome/Edge 多分辨率人工走查与系统界面截图。
4. Office/WPS 实际打开导出的 XLSX 文件。
5. 1 万条成绩性能专项压测（当前成绩数据 1428 条；整轮 Maven 测试 42.714 s 不等于性能压测结论）。
6. P1/P2 未实现功能（学生/教师批量 Excel 导入、通知公告、PDF 成绩单、补考重修、学院级管理员隔离、暗色主题等），详见 `README.md` 与 `docs/01-requirements.md`。