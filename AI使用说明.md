# AI 使用说明

> 项目：大学成绩管理系统（课程设计项目组 · 《Java Web 应用》课程设计）  
> 负责人：课程设计项目组｜指导教师：课程指导教师  
> 学年学期：2026—2027 学年第一学期｜编写日期：2026-12-21；Docker 实机验证与文档回填：2026-12-22（Asia/Shanghai）  
> **重要声明**：本文如实说明 AI 在本项目中的参与范围、已真实验证的结果、人工核验清单与尚未完成事项。**本文不是 AI 对话原始记录**；截至本稿完成，完整原始对话导出尚未取得，详见第 4 节。

## 1. 使用的 AI 工具、入口与时间

| 项目 | 实际情况 |
|---|---|
| 项目总控提示词 | 项目负责人提供的《Java Web 应用》课程设计·项目开发总控提示词（文件 `javaweb-grade-system-prompt.md`，位于 DeepSeek Harness 目录）。它规定了需求范围、技术栈（Spring Boot 4 + Vue 3 + MySQL 8.4）、十一阶段流程与验收口径，是本次工作的总约束。该文件是任务说明，不代表其中指定的具体模型版本。 |
| 编码代理与工作方式 | OpenAI Codex 桌面编码代理及本项目的前序模型会话：在同一本地工作区中读取/写入项目文件、运行数据库与构建测试命令、编写开发文档和报告草稿，并保留命令输出与 Git 提交历史。 |
| 具体模型版本 | 会话界面与现有导出中未提供可核验的模型版本号，本文不填写未经核实的版本。如需精确版本，应以工具端原始导出为准。 |
| 使用时间范围 | 2026-12-21 至 2026-12-22（Asia/Shanghai）的项目推进会话。 |
| 人工分工 | 项目负责人提供总控提示词、“真实执行、不得编造、未执行必须声明”的红线、学校/课程信息与学校原版 Word 模板；项目负责人负责目标确认、提供模板、启用并重启 Docker Desktop、提供 GitHub 仓库与 Deploy Key、最终人工视觉验收及需要本人账号/环境的操作（WPS 实开、浏览器走查、Office/WPS 核验、原始对话导出等）；AI 负责代码、数据脚本、测试、文档、设计报告套版生成和调试，并在 Docker Desktop 可用后执行实机命令、缺陷定位、Nginx 配置修复与复测。 |
| 未使用或无权限的能力 | 开发阶段本机无 `gh` CLI 与 GitHub 凭据；后续由项目负责人添加仓库 Deploy Key 后，已通过 SSH 完成 GitHub 远程推送（未使用 `gh`，仓库中不保存任何凭据）。开发阶段本机起初无 Docker/WSL2，后由项目负责人启用并重启 Docker Desktop，已用 Docker Engine 29.10.2 + Compose v5.8.1 完成 Compose 实机验证；WPS 未实开；无完整原始 AI 对话导出；无 LibreOffice，未用其转换正式 PDF。 |

## 2. AI 参与的工作与对应文件

| 工作域 | AI 参与内容 | 代表文件 / 证据 | 当前状态 |
|---|---|---|---|
| 需求分析 | 按总控提示词整理角色、权限、业务规则、非功能约束与可交付边界 | `docs/01-requirements.md`、`README.md` 第 1 节 | 已完成文档 |
| 系统架构与接口 | 三层架构、模块划分、统一响应与错误码、JWT 与数据范围、接口清单 | `docs/02-architecture.md`、`docs/api.md` | 已完成文档，依赖版本经实际解析与测试核验 |
| 数据库设计与种子数据 | 19 张表 DDL、约束/索引/生成列、演示数据生成器、48 项完整性校验脚本 | `sql/01_schema.sql`、`sql/02_seed.sql`、`sql/03_validate.sql`、`sql/tools/gen_seed.py`、`docs/03-database.md`、`docs/validation-output.txt` | 已在便携 MySQL 8.4.10 实库执行并校验 48/48 PASS；Compose 容器 MySQL 8.4.13 空卷初始化同样 48/48 PASS |
| 后端实现 | Spring Boot 4.2.1 工程、8 个控制器、认证与 RBAC、基础数据、教学班、成绩计算/提交/审核、变更申请、统计、Excel 导出、日志审计 | `backend/src/main/java/com/gradesystem/grade/`（42 个主 Java 源文件）、`backend/pom.xml` | 可构建；`mvn clean verify` 109 个测试通过 |
| 后端自动化测试 | 成绩计算单元测试，以及基于真实 MySQL 测试库 `grade_system_test` 的 MockMvc 接口集成测试 | `backend/src/test/java/`（7 个测试/基类文件）、`docs/04-test-report.md` | 109 tests，0 failures / 0 errors / 0 skipped |
| 前端实现 | Vue 3.5 + TypeScript + Vite 7 + Element Plus + Pinia + ECharts；登录、主布局、基础数据、教学班、成绩录入/审核/查询、变更申请、统计、系统管理、日志、个人中心等页面 | `frontend/src/`（19 个 `.vue` 文件）、`frontend/package-lock.json`、`frontend/vite.config.ts` | `npm ci` 与 `npm run build` 成功；尚未做真实浏览器多分辨率人工走查 |
| 部署配置 | Dockerfile、Nginx 配置、三服务 `docker-compose.yml`、`.env.example`、部署与排障文档 | `docker-compose.yml`、`backend/Dockerfile`、`frontend/Dockerfile`、`frontend/nginx.conf`、`.env.example`、`docs/05-deployment.md` | **已实机验证（2026-12-22）**：三服务 `healthy`；空卷 SQL 48/48 PASS；HTTP/API 冒烟 18/18 PASS；Nginx 安全响应头继承缺陷已修复 |
| 开发日志与文档 | 按阶段记录真实命令、输出、问题、修复与未完成项；说明文档索引与运行步骤 | `docs/dev-log.md`、`README.md`、`docs/validation-output.txt` | 持续维护；最终状态见 `docs/dev-log.md` 阶段 11 |
| 报告套版与 Word 实开 | 依据真实代码、DDL 与实查数据生成 8 张图，并按负责人提供的学校原版 Word 模板套版；执行唯一一次 Microsoft Word 自动化实开，更新目录/域并保存 DOCX | `outputs/JavaWeb课程设计报告.docx` | DOCX 已保存为 42 页、1 个目录、69 个域、16 个表格、8 张内嵌图；COM 原始记录为 `partial`（保存后哈希因占用失败，PDF 导出未尝试）；只读复核 40/40 PASS；WPS 未实开、人工视觉验收待完成；无正式 PDF |

说明：报告中的图 3-1～图 3-5 为**依据代码与 DDL 绘制的示意图，不是真实系统截图**；图 4-1～图 4-3 为根据 `grade_system` 实查数据生成的**数据图表，非系统截图**。系统界面真实截图与浏览器走查尚未完成。

## 3. AI 完成内容与人工核验清单

### 3.1 已真实执行并留痕的结果（不得改写成“未执行”或“已执行但未验证”）

| 验证项 | 真实执行结果 | 证据位置 |
|---|---|---|
| 数据库初始化与完整性校验 | 在便携 MySQL 8.4.10（`127.0.0.1:3307`）上重新导入 `01_schema.sql`、`02_seed.sql` 后执行 `03_validate.sql`：**48 / 48 PASS，FAIL = 0** | `docs/validation-output.txt`；`docs/04-test-report.md` 第 3 节 |
| 后端构建与自动化测试 | JDK 21.0.10 + Maven 3.9.9 执行 `mvn clean verify -f backend/pom.xml`：**Tests run: 109, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS，总耗时 42.714 s** | `docs/04-test-report.md` 第 4 节；`backend/target/surefire-reports/`（解压复测时生成） |
| 前端安装与生产构建 | Node v24.19.0 + npm 11.17.0 执行 `npm ci`（147 packages，0 vulnerabilities）与 `npm run build`：vue-tsc 类型检查 + Vite 7.3.8 构建成功，2400 modules，约 10.89 s | `docs/04-test-report.md` 第 5 节 |
| 源码压缩包解压复测 | 首次源码 ZIP（362,793 字节）解压到全新目录后重导测试库并重跑：后端 **109 tests 全通过（32.403 s）**，前端 **2400 modules 构建成功（10.42 s）** | `docs/04-test-report.md` 第 8 节、`docs/dev-log.md` 阶段 11 |
| Docker Compose 实机部署 | Docker Engine 29.10.2 + Compose v5.8.1 执行 `docker compose up -d --build`：三服务 `healthy`；空卷初始化 SQL **48/48 PASS**；扩展 HTTP/API 冒烟 **18/18 PASS**；`restart`、`down` 保留卷重建、唯一一次 `down -v` 后空卷初始化、最终重建均通过；最终三服务日志 `ERROR/FATAL/Exception/Traceback` 均为 0 | `docs/04-test-report.md` 第 9 节、`docs/dev-log.md` 阶段 8、`docs/05-deployment.md` 第 4 节；原始记录在工作区 `work/docker-validation/`（不进入仓库与 ZIP） |
| Microsoft Word 自动化实开 | 在学校模板正式 DOCX 上仅尝试一次：成功打开、重分页、更新 1 个目录与 69 个域并保存；耗时 21.237 s，42 页，DOCX 1,991,093 字节。保存后计算 SHA-256 时因 Word 仍占用文件报错，外层未尝试 PDF 导出；按要求未重试 | `docs/dev-log.md` 阶段 10/11；原始记录 `work/word-com-result-final.json/.txt`；只读复核 `work/school-report-post-word-check.json/.txt` |
| 本地 Git 历史 | 文档回填前本地仓库为 **15 次提交、113 个已跟踪文件**；GitHub 状态回填提交后为 **16 次提交、113 个已跟踪文件**；Docker 实机验证与文档回填提交后为 17 次提交；随后 Docker 同源浏览器登录 CORS 403 修复提交后最终为 **18 次提交、113 个已跟踪文件**（SHA-256 推送副本 20 次提交）；仓库不含 `target/`、`node_modules/`、`dist/`、实际 `.env`、根目录运行日志或上传附件 | `git log --stat`、`git ls-files`、`docs/dev-log.md` 阶段 9/11 |
| GitHub 远程推送与隐私清理 | 项目负责人创建公开仓库并添加带写权限的 Deploy Key 后，以 SSH 将本地历史转换后的 SHA-256 仓库推送至远端 `main`；本轮 Docker 验证与文档回填提交也经同一 SHA-256 副本普通推送。最终隐私清理阶段重写 `main` 历史并用 `git push --force-with-lease origin main` 更新远端，移除源码与可达历史中的姓名、学号、教师姓名、班级、本机用户名/路径、个人邮箱与旧提交引用，并清除学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名及 JWT 默认密钥中的学校标识，作者/提交者统一为 `Project Maintainer <maintainer@users.noreply.github.com>`；仓库中不保存凭据 | <https://github.com/cellininatexas-glitch/Javaweb-grade-system>、`docs/dev-log.md` 阶段 9 |

注：上述“42.714 s”“10.89 s”是构建/测试执行耗时，**不是**万级性能压测结论；开发期完整命令日志保存在工作区 `work/`，不进入小于 2MB 的源码压缩包，仓库内以 `docs/04-test-report.md`、`docs/validation-output.txt` 与 Git 历史留痕。

### 3.2 本人检查、修改、验证清单（项目负责人应自行完成并在答辩时能解释）

| 编号 | 核验项 | 建议方法 / 命令 | 当前状态 |
|---|---|---|---|
| 1 | 读代码并理解核心实现 | 重点阅读 `GradeCalculator`、`ScoreService`、`ChangeRequestService`、`SecurityConfig`、`JwtAuthenticationFilter`、`DynamicSqlMapper`/`CustomSqlMapper`、`SqlProvider`、`frontend/src/router/index.ts`、`frontend/src/stores/auth.ts`；对照 `docs/02-architecture.md` 与 `docs/03-database.md` | 待负责人本人完成（AI 已做静态核对与自动化测试，不等同于本人掌握） |
| 2 | 复跑 SQL 完整性校验 | 准备 MySQL 8.4，重导 `sql/01_schema.sql`、`sql/02_seed.sql` 后执行 `sql/03_validate.sql`，核对仍为 48/48 PASS | 已在本次会话执行；负责人应在自己机器复现 |
| 3 | 复跑后端测试 | 设置 JDK 21 后执行 `mvn clean verify -f backend/pom.xml`；若曾运行集成测试，先重导 `grade_system_test` 的 `01_schema.sql` 与 `02_seed.sql` | 已在本次会话执行；负责人应复现并查看 Surefire 报告 |
| 4 | 复跑前端构建 | `cd frontend` → `npm ci` → `npm run build`；核对 `dist/` 生成且无类型错误 | 已在本次会话执行；负责人应复现 |
| 5 | 三角色权限与数据范围 | 用 `admin / Admin@123`、`teacher1 / Teacher@123`、`student1 / Student@123` 分别登录；验证管理员不可调用教师录入接口、教师只看到本人教学班/成绩/变更申请、学生只看到本人且状态为 `APPROVED` 的成绩；直接访问越权 URL/接口应返回 403 或统一错误 | 由自动化集成测试覆盖主要路径；**真实浏览器手工走查待负责人完成** |
| 6 | 业务规则与边界 | 修改测试库中某教学班比例（例如合计不等于 100）验证保存被拒；验证总评 `HALF_UP` 两位、`ABSENT`/`CHEAT` 总分 0、`DEFERRED` 总评为空；验证退回原因必填、关闭教学班后名单/成绩冻结、同一成绩至多一条 `PENDING` 变更申请、审批后原子更新成绩并写审计 | 由 109 项测试与 48 项 SQL 校验覆盖；负责人可现场演示并解释取舍 |
| 7 | 前端页面与响应式走查 | 在 Chrome/Edge 中分别以 1024/1366/1920 宽度检查登录、主布局、表格横向滚动、侧栏折叠、空态/错误态、ECharts 图表与明细联动；保留真实截图 | **未执行**（本轮未做真实浏览器走查与截图） |
| 8 | Excel 导出 | 在系统中导出成绩明细/个人成绩单/统计报表，用 Office 或 WPS 实际打开核对中文文件名、表头、列宽、冻结首行与数据一致性 | **未执行**（已验证导出文件为合法 XLSX ZIP 结构与字段，但未在 Office/WPS 实开） |
| 9 | Docker Compose 实机验证 | 按 `docs/05-deployment.md` 第 4 节执行 `docker compose up -d --build`、健康检查、接口冒烟、全新卷初始化、重启/重建与日志无 ERROR 检查 | **已完成（2026-12-22）**：Docker Engine 29.10.2 / Compose v5.8.1；三服务 `healthy`、空卷 SQL 48/48 PASS、HTTP/API 冒烟 18/18 PASS；实际命令与输出由 AI 执行并留痕于 `work/docker-validation/`，未声称人工截图；**后续修复（2026-12-22）**：真实浏览器同源登录暴露后端 CORS 白名单仅含 5173 导致 `403 Invalid CORS request`，已为 Docker 默认加入 `http://localhost:8080,http://127.0.0.1:8080`（`APP_CORS_ORIGINS` 可覆盖），仅重建 backend 后定向回归 10/10 PASS（证据 `44-cors-login-after-fix.txt/.json`） |
| 10 | GitHub 远程仓库 | 按 `docs/dev-log.md` 阶段 9 创建远程仓库并推送；确认无 `target/node_modules/dist/.env`、无真实密钥，并回填仓库 URL | **已完成**（公开仓库 <https://github.com/cellininatexas-glitch/Javaweb-grade-system>；经负责人添加的 Deploy Key 以 SSH 推送，未使用 `gh`） |
| 11 | 学校模板报告与人工复核 | 在 Word/WPS 中人工核对分页、图表清晰度、无乱码/空白页与图号/表号引用 | 已完成学校原版模板套版、唯一一次 Word 自动化保存（42 页，目录/域已更新）与只读结构复核 40/40 PASS；**WPS 未实开、人工视觉验收待负责人完成；PDF 导出未尝试** |
| 12 | AI 原始对话记录 | 从 DeepSeek Harness / Codex 等工具端导出完整原始对话并按时间顺序保存；如体积过大作为独立文件提交并说明位置 | **未提供**（见第 4 节） |

### 3.3 AI 未完成或不能替代人工的部分

- Docker Compose 实机启动已于 2026-12-22 完成（见 `docs/dev-log.md` 阶段 8），GitHub 远程推送已完成（见阶段 9），均不再列为未完成项。
- 仍需真实外部环境或人工完成的操作：WPS 实开与人工视觉验收、正式 PDF 导出、真实浏览器多分辨率走查与系统截图、Office/WPS 实开 XLSX、万级性能专项压测、完整 AI 原始对话导出。
- 需要本人掌握的内容：项目负责人应能解释核心代码、权限与数据范围、成绩公式/GPA、状态机与变更审批、事务与乐观锁、数据库约束与索引，并能现场修改业务规则；AI 的生成与测试不能替代本人理解。
- AI 生成内容存在遗漏或错误的风险：本项目以真实命令输出、测试报告、数据库校验与 Git 历史作为证据；未实际执行的事项均在文档与报告中明确标注为“未执行”或“遗留”，不作通过结论。

## 4. AI 对话记录状态（未提供完整原始导出）

截至 2026-12-22 本稿完成：

1. **没有**将本项目多工具、多轮会话导出为完整、按时间顺序的原始 Markdown 对话记录；因此本次交付**不包含“完整 AI 原始对话”**，也**没有**用“精选对话”“摘要对话”冒充完整记录。
2. 原因：本项目工作分布在 DeepSeek Harness 的总控提示词约束、OpenAI Codex 桌面编码代理及前序模型会话中，现有工具环境未提供可核验的完整原始导出文件；AI 不能伪造、改写或补写项目负责人的原始对话。
3. 当前可核验的替代证据（均**不是**对话原文）：
   - `docs/dev-log.md`：按阶段记录的真实执行命令、关键输出、遇到的问题与修复过程；
   - `docs/04-test-report.md` / `docs/test-report.md`、`docs/validation-output.txt`：数据库校验与测试结果；
   - `README.md`、`docs/01-requirements.md`～`docs/05-deployment.md`、`docs/api.md`：需求、架构、数据库与部署文档；
   - 本地 Git 提交历史：每次代码/测试/文档变更的提交记录与差异。
4. 负责人补入原始对话的建议步骤：
   - 在所用 AI 工具中导出原始对话（Markdown/JSON/文本），保持原始顺序与内容，不删改、不伪造；
   - 建议按时间顺序命名，例如 `AI对话记录-01-总控提示词会话.md`、`AI对话记录-02-Codex编码会话.md`，并附一份索引说明来源工具、时间范围与文件清单；若工具只能导出 JSON，可保留原始 JSON 并另附 Markdown 索引；
   - 原始记录体积较大时，作为独立提交文件提供，不放入严格小于 2,000,000 字节的源码压缩包，并在 `README.md` 与本文更新实际位置与原因；
   - 导出前仅对真实凭据、token、密码、个人隐私等做必要脱敏，保留技术事实与报错原文，不制作“精选对话”替代完整记录；
   - 补入后在本文第 4 节将“未提供”更新为实际文件名、大小与存放位置。
5. 在原始对话导出补入之前，任何“完整对话记录已提供”的说法都不成立；`AI使用说明.md` 本身也不能被视为对话记录。

## 5. AI 的局限与本项目真实问题

| 类别 | 真实问题与处理 |
|---|---|
| 框架版本适配 | Spring Boot 4 模块化 Starter 更名、Spring Security 7 配置、Jackson 3、MyBatis-Plus Boot 4 Starter 兼容性等，均需以实际解析依赖与测试结果为准；项目采用 Boot 4.2.1、MyBatis-Plus Boot 4 Starter 3.5.19，并经 `mvn clean verify` 验证。详见 `docs/02-architecture.md` 与 `docs/04-test-report.md` 第 6 节。 |
| 动态 SQL 与映射 | `SqlProvider` 动态条件 XML 转义、教师端变更申请字段映射等问题通过提交 对应历史提交、对应历史提交 修正，并由集成测试回归覆盖。 |
| 业务规则补齐 | 教学班关闭条件、关闭后名单/成绩冻结、草稿删除条件通过 对应历史提交 补齐；同一成绩至多一条待审变更申请由 `pending_score_id` 生成列 + 唯一索引保证（对应历史提交）。 |
| 本机数据库环境 | 3306 端口被系统进程占用，便携 MySQL 改用 3307；PowerShell 调用 `mysql.exe` 的 `-h` 参数解析异常，改用 `--host=127.0.0.1 --port=3307`；详见 `docs/dev-log.md` 阶段 0。 |
| 测试库污染 | 后端集成测试使用真实 MySQL 测试库 `grade_system_test` 并会改动数据，重跑前须重导 `01_schema.sql` 与 `02_seed.sql`；演示库 `grade_system` 与测试库分离。 |
| 缺失环境与凭据 | 开发阶段本机起初无 Docker/WSL2、无 `gh`、无 LibreOffice；后续由负责人启用并重启 Docker Desktop，已完成 Compose 实机验证；GitHub 仓库与 Deploy Key 由负责人提供后已完成远程推送；学校原版模板后由负责人提供并已用于正式报告，但 WPS 未实开、人工视觉验收与正式 PDF 导出未完成；相关事项已逐项标注“未执行/未提供”，未声称已完成。 |
| Docker 实机验证、Nginx 响应头与 CORS | 项目负责人启用并重启 Docker Desktop 后，首次 HTTP 冒烟 15/16，定位为 Nginx 子级 `location` 的 `add_header` 导致 `server` 级安全响应头不被继承；在静态资源与 `index.html` location 显式补全三项安全头并加 `always`，重建前端后扩展冒烟 18/18 PASS，后续重启/重建/空卷均通过。真实浏览器同源登录又暴露 `403 Invalid CORS request`：Docker 后端 CORS 白名单仅含开发端口 5173，而同源 POST 仍携带 `Origin`；已将 Docker 默认白名单改为 `http://localhost:8080,http://127.0.0.1:8080`（`APP_CORS_ORIGINS` 可覆盖），仅重建 backend 后定向回归 10/10 PASS。详见 `docs/dev-log.md` 阶段 8、`docs/04-test-report.md` 第 9 节、`frontend/nginx.conf`、`docker-compose.yml`、`backend/src/main/resources/application-docker.yml`。 |
| 图表与截图真实性 | 报告中的 8 张图均为示意图或真实数据图表，**没有冒充系统运行截图**；真实浏览器多分辨率走查与截图待负责人补做。 |
| 报告版式 | 正式报告已按学校原版模板套版，并经唯一一次 Microsoft Word 自动化实开更新 1 个目录与 69 个域后保存为 42 页；只读结构复核 40/40 PASS。原始 COM 记录为 `partial`：保存后哈希因文件占用报错，PDF 导出未尝试，按要求未重试。WPS 未实开、人工视觉验收待负责人完成。 |
| 性能结论边界 | 当前成绩 1428 条；整轮 Maven 测试与前端构建耗时不能作为万级性能压测结论，1 万条成绩专项压测尚未执行。 |
| AI 自身局限 | AI 可能产生看似合理但未经运行验证的代码或叙述；本项目坚持“真实执行并留痕、未执行如实声明”，但正式提交前仍应由项目负责人独立复核并承担最终责任。 |

## 6. 当前真实状态一览

| 项目 | 状态 | 说明 |
|---|---|---|
| 源代码、SQL 与 Git 仓库 | 已完成 | 本地仓库 113 个已跟踪文件（Docker 验证与文档回填提交后 17 次提交；CORS 修复提交后最终 18 次提交，SHA-256 推送副本 20 次提交）；已推送至 GitHub 公开仓库；最终源码 ZIP 由最终提交的 `git archive` 重建并校验，交付前实测严格小于 2,000,000 字节 |
| 数据库完整性校验 | 已完成 | 本地便携 MySQL 8.4.10 实库 **48/48 PASS**；Compose 容器 MySQL 8.4.13 空卷初始化 **48/48 PASS** |
| 后端自动化测试 | 已完成 | **109 tests，0 failures，0 errors，0 skipped，BUILD SUCCESS** |
| 前端生产构建 | 已完成 | `npm ci` 0 vulnerabilities；`npm run build` 成功 |
| 源码 ZIP 解压复测 | 已完成 | 首次源码包解压到全新目录：后端 109 tests 全通过（32.403 s），前端 2400 modules 构建成功（10.42 s）；详见 `docs/04-test-report.md` 第 8 节 |
| 设计报告（Word） | 学校原版模板正式 DOCX 已生成；只读复核 40/40 PASS | `outputs/JavaWeb课程设计报告.docx`，1,991,093 字节；Word COM 已保存为 42 页、1 个目录、69 个域、16 个表格、8 张内嵌图；COM 原始记录为 `partial`（保存后哈希因占用失败，PDF 未尝试），未重试；WPS 未实开、人工视觉验收待确认 |
| 设计报告正式 PDF | **未生成** | COM 记录 `pdf_status=not_attempted`、`pdf_exists=false`；按要求未重试，也未调用 LibreOffice |
| Docker Compose 实机部署 | **已完成（2026-12-22）** | Docker Engine 29.10.2 + Compose v5.8.1：三服务 `healthy`，空卷 SQL 48/48 PASS，HTTP/API 冒烟 18/18 PASS；`restart`、`down` 保留卷重建、唯一一次 `down -v` 空卷初始化、最终 `up -d --build` 均通过；最终日志 `ERROR/FATAL/Exception/Traceback` 均为 0；Nginx 安全头继承缺陷已修复并回归；Docker 同源浏览器登录 CORS 403 已修复（默认白名单含 `http://localhost:8080,http://127.0.0.1:8080`，定向回归 10/10 PASS） |
| GitHub 远程推送与隐私清理 | **已完成** | 公开仓库：<https://github.com/cellininatexas-glitch/Javaweb-grade-system>；经负责人添加的 Deploy Key 以 SSH 推送；本地历史已转换为远端要求的 SHA-256 对象格式并合并远端初始提交。最终隐私清理阶段已重写 `main` 历史并以 `git push --force-with-lease origin main` 更新远端，个人身份信息、旧提交引用及学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名和 JWT 默认密钥中的学校标识均已脱敏；GitHub 服务端对旧不可达对象的缓存/回收可能延迟，不能视为即时物理清除 |
| 完整 AI 原始对话导出 | **未提供** | 见第 4 节；不以精选对话冒充 |
| 真实浏览器多分辨率走查与系统截图 | **未执行 / 未提供** | 报告图均为示意图或数据图表 |
| Office/WPS 实开 XLSX | **未执行** | 仅验证导出文件为合法 XLSX 结构与字段 |
| 1 万条成绩性能专项压测 | **未执行** | 当前成绩数据 1428 条 |

---

> 本文与 `docs/dev-log.md`、`docs/04-test-report.md`、`README.md` 共同构成 AI 使用与真实验证的说明材料。Docker Compose 实机验证已于 2026-12-22 完成；若项目负责人后续补做真实浏览器走查、Office/WPS 实开、WPS 报告检查与人工视觉验收、正式 PDF 导出或原始对话导出，请同步更新本表与对应证据文件，避免文档与实际状态不一致。