# 大学成绩管理系统

> 课程设计项目组 · 《Java Web 应用》课程设计  
> 负责人：课程设计项目组｜指导教师：课程指导教师  
> 2026—2027 学年第一学期

> 公开仓库：<https://github.com/cellininatexas-glitch/Javaweb-grade-system>

基于 **Spring Boot 4.2.1 + Vue 3.5 + MySQL 8.4** 的高校成绩管理课程设计。系统围绕管理员（教务）、教师、学生三类角色，实现从基础教务数据、教学班名单、成绩录入计算、提交审核、退回重提、已通过成绩变更审批，到统计分析与 Excel 导出的完整业务闭环。

> 说明：所有数据、账号与姓名均为课程演示用途的虚构数据；仓库与部署示例中的密码、JWT 密钥只能用于本地演示。

## 1. 功能完成度

| 模块 | 已实现 | 说明 |
|---|---|---|
| 认证与个人中心 | 已完成 | JWT 登录、`/auth/me` 权限菜单、联系方式维护、原密码校验改密、无状态退出；无自助注册，账号由管理员创建 |
| RBAC 与用户管理 | 已完成 | 用户分页筛选、新增、修改、启禁用、重置密码；角色 3 个、权限 37 项；角色权限树维护；**不提供用户删除接口或界面** |
| 基础教务数据 | 已完成 | 学院、专业、班级、学生、教师、课程、学期 7 类数据分页筛选与增删改查；引用保护；创建学生/教师时联动创建账号 |
| 教学班与名单 | 已完成 | 草稿新建/修改/删除；关联行政班后发布并生成名单；补选、退选；关闭教学班；教师仅能维护本人教学班；关闭后冻结名单与成绩 |
| 成绩录入 | 已完成 | 教师按本人教学班录入；服务端计算总评；正常/缺考/缓考/作弊标记；批量事务保存草稿；完整性校验后提交；乐观锁版本控制 |
| 成绩审核 | 已完成 | 管理员按教学班整体审核；通过或退回（原因必填）；退回后教师修改再提交；关闭教学班记录审计 |
| 成绩变更申请 | 已完成 | 教师对本人已通过成绩发起；原值/新值/理由；PDF/PNG/JPG 魔数校验、≤5MB、UUID 重命名；MySQL 生成列保证同一成绩至多一个待审批申请；管理员审批并写审计 |
| 成绩查询与统计 | 已完成 | 三角色数据范围隔离；多条件筛选、排序、分页；分数段/均分/及格率/优秀率/趋势/排名；学生加权平均分与 GPA；ECharts 图表 |
| Excel 导出 | 已完成 | 成绩明细、学生个人成绩单、统计报表；Apache POI `SXSSFWorkbook`；`filename*=UTF-8''` 中文文件名 |
| 日志审计 | 已完成 | 操作日志（登录、写操作、拦截器记录）与成绩审计日志；仅管理员可查 |
| Druid/批量导入/通知等 | 未实现 | P1 中学生/教师批量 Excel 导入未实现；通知公告、PDF 成绩单、补考重修、学院级管理员隔离、暗色主题未实现 |

## 2. 演示账号

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 管理员 | `admin` | `Admin@123` | 内置用户 id=1，不可改名/禁用，系统管理员角色不可收窄 |
| 教师 | `teacher1` | `Teacher@123` | 陈志远，工号 T2026001，用户 id=2 |
| 教师 | `teacher2` | `Teacher@123` | 周敏，工号 T2026002，用户 id=3 |
| 学生 | `student1` | `Student@123` | 褚俊杰，学号 2023010101，用户 id=20 |

管理员新建普通用户默认密码为 `Grade@123`；新建学生自动生成 `s+学号` 账号、初始密码 `Student@123`；新建教师自动生成 `t+工号` 账号、初始密码 `Teacher@123`。以上仅用于课程演示。

## 3. 技术栈与核验版本

| 层 | 技术 | 核验版本 |
|---|---|---|
| 后端框架 | Spring Boot（模块化 `spring-boot-starter-webmvc`） | 4.2.1 |
| Java | OpenJDK | 21.0.10 LTS |
| 构建 | Maven | 3.9.9 |
| 持久层 | MyBatis-Plus Boot 4 Starter + JSqlParser | 3.5.19；mybatis-spring 4.1.0 |
| 安全 | Spring Security + JJWT + BCrypt(10) | Security 7.2.1；jjwt 0.13.0 |
| 数据库 | MySQL Community | 8.4.10 |
| 连接池 | HikariCP | 7.1.0 |
| 导出 | Apache POI | 5.5.1 |
| API 文档 | springdoc-openapi | 3.3.0（仅 dev 开启） |
| 测试 | JUnit / Mockito / AssertJ / MockMvc | JUnit 6.1.3；Mockito 5.24.0 |
| 前端 | Vue 3 / TypeScript / Vite 7 | Vue 3.5.48；TS 5.9.3；Vite 7.3.8 |
| 前端组件 | Element Plus / Pinia / Vue Router / Axios / ECharts | 2.14.10 / 3.0.4 / 4.6.5 / 1.22.0 / 6.1.0 |
| 容器部署 | Docker Engine 29.10.2、Compose v5.8.1、Nginx 1.28.3、MySQL 镜像 8.4（容器运行 8.4.13） | 2026-12-22 实机验证通过：三服务 `healthy`，空卷 SQL 48/48 PASS，HTTP/API 冒烟 18/18 PASS |

Jackson 3.1.9 为 Boot 4 默认 JSON 实现；JJWT 运行时仍传递 Jackson 2.21.9，属已知依赖边界，不影响构建与测试。

本地开发与自动化测试使用便携 MySQL 8.4.10；Docker Compose 使用 `mysql:8.4` 镜像，2026-12-22 实机运行时容器内版本为 MySQL 8.4.13，二者均为 8.4 LTS。

## 4. 系统架构

```mermaid
flowchart LR
    U[浏览器] -->|HTTP / JWT| N[Vue 3 SPA<br/>Element Plus / Pinia / ECharts]
    N -->|/api/v1 JSON 与文件流| S[Spring Boot 4.2.1]
    subgraph 后端分层
      C[Controller<br/>@PreAuthorize + 参数校验]
      B[Service<br/>业务状态机/数据范围/事务]
      M[Mapper<br/>MyBatis-Plus + QuerySpec 参数绑定 SQL]
      C --> B --> M
    end
    S --> C
    M --> DB[(MySQL 8.4<br/>本地 8.4.10 / 容器 8.4.13<br/>19 张表 / InnoDB / utf8mb4)]
    B --> F[本地 uploads<br/>变更申请附件]
```

- **认证**：登录签发 HS256 JWT；`JwtAuthenticationFilter` 每次从数据库重查账号状态和权限，禁用账号立即失效。
- **授权**：接口层 `@PreAuthorize` 控制权限码，Service 层按 `TEACHER/STUDENT` 校验本人数据范围；管理员不能调用教师录入接口。
- **持久层**：通用 `DynamicSqlMapper` + `QuerySpec`/`SqlProvider` 做参数绑定动态查询；`CustomSqlMapper`/`StatsMapper` 承载成绩、名单、统计 SQL。
- **事务**：教学班发布/关闭、成绩批量保存/提交/审核、变更申请审批均使用 `@Transactional`。

## 5. 目录结构

```text
grade-system/
├── backend/                     Spring Boot 后端（Maven）
│   ├── src/main/java/com/gradesystem/grade/
│   │   ├── common/             统一响应、分页、业务异常、全局异常处理
│   │   ├── config/             Jackson、MyBatis-Plus、Web 配置
│   │   ├── controller/         8 个 REST 控制器
│   │   ├── dto/                Jakarta Validation 请求 DTO
│   │   ├── mapper/             DynamicSqlMapper、CustomSqlMapper、StatsMapper、QuerySpec
│   │   ├── security/           JWT、SecurityConfig、当前用户、操作日志拦截器
│   │   └── service/            认证、基础数据、教学班、成绩、变更、统计、导出、系统
│   ├── src/test/               109 条自动化测试（单元 + 真实 MySQL 集成）
│   ├── Dockerfile
│   └── pom.xml
├── frontend/                    Vue 3 + TypeScript + Vite
│   ├── src/api/http.ts         统一 /api/v1、Bearer、401 处理
│   ├── src/router/             路由与权限守卫
│   ├── src/stores/auth.ts      Pinia 登录态
│   ├── src/layout/             主布局与权限侧栏
│   ├── src/views/              登录、工作台、基础数据、教学班、录入、审核、查询、统计、变更、用户角色、日志、个人中心
│   ├── nginx.conf              SPA 回退与 /api 反向代理
│   ├── Dockerfile
│   └── package-lock.json
├── sql/
│   ├── 01_schema.sql           19 张表、索引、外键、CHECK
│   ├── 02_seed.sql             演示全量数据（约 0.97MB）
│   ├── 03_validate.sql         48 项数据库完整性校验
│   └── tools/gen_seed.py       种子数据生成器
├── docs/                       需求、架构、数据库、API、测试、部署、开发日志
├── docker-compose.yml          mysql + backend + frontend 三服务
├── .env.example
└── README.md
```

## 6. 快速开始

### 6.1 方式 A：Docker Compose（已于 2026-12-22 实机验证，推荐）

环境：Docker Desktop（含 Docker Compose），可联网拉取 `mysql:8.4`、`maven:3.9-eclipse-temurin-21`、`eclipse-temurin:21-jre`、`node:22-alpine`、`nginx:1.28-alpine`。本次实机验证环境为 Docker Engine 29.10.2、Docker Compose v5.8.1（Linux amd64 容器）。

```powershell
Copy-Item .env.example .env
# 编辑 .env，替换 MYSQL_ROOT_PASSWORD、MYSQL_PASSWORD、APP_JWT_SECRET（至少 32 字节）
docker compose up -d --build
docker compose ps
docker compose logs --tail=200 backend
```

访问 `http://localhost:8080`（可在 `.env` 修改 `APP_PORT`）。首次创建空数据卷时 MySQL 自动执行 `/docker-entrypoint-initdb.d` 下 `01_schema.sql`、`02_seed.sql`、`03_validate.sql`。

```powershell
docker compose stop
docker compose down          # 保留数据卷
docker compose down -v       # 清空数据库与上传卷，下一次 up 重新初始化
```

> 上述 Compose 启动已于 2026-12-22 在 Docker Engine 29.10.2 + Docker Compose v5.8.1 上实机验证：三服务 `healthy`，空卷初始化 `03_validate.sql` 为 **48/48 PASS**，扩展 HTTP/API 冒烟 **18/18 PASS**；`restart`、`down` 保留卷重建、唯一一次 `down -v` 后空卷初始化与最终 `up -d --build` 均通过，最终三服务日志 `ERROR/FATAL/Exception/Traceback` 均为 0。首次冒烟发现并修复了 `frontend/nginx.conf` 中安全响应头被 `add_header` 继承规则覆盖的缺陷（15/16 → 18/18）。详细步骤、结果与排障见 `docs/05-deployment.md` 第 4 节及 `docs/04-test-report.md` 第 9 节。后续真实浏览器同源登录暴露的 Docker CORS 白名单缺陷（`403 Invalid CORS request`）也已修复并定向回归 10/10 PASS，见 `docs/05-deployment.md` 4.5。

### 6.2 方式 B：本机开发启动（已实际使用）

要求：JDK 21、Maven 3.9+、Node 20.19+/22.12+（本机实际 Node 24.19.0 可构建）、MySQL 8.4。

1. 准备 MySQL（本机验证使用便携 MySQL 8.4.10，端口 3307）：

```sql
CREATE DATABASE grade_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE grade_system_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'grade_app'@'%' IDENTIFIED BY 'Grade@2026App';
GRANT ALL PRIVILEGES ON grade_system.* TO 'grade_app'@'%';
GRANT ALL PRIVILEGES ON grade_system_test.* TO 'grade_app'@'%';
```

```powershell
$mysql = 'C:\path\to\mysql.exe'
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=你的root密码 --default-character-set=utf8mb4 grade_system < sql/01_schema.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=你的root密码 --default-character-set=utf8mb4 grade_system < sql/02_seed.sql
```

2. 启动后端（默认数据库地址为 `127.0.0.1:3307/grade_system`，可通过环境变量覆盖）：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:Path = "$env:JAVA_HOME\bin;C:\spring_tools\apache-maven-3.9.9\bin;$env:Path"
mvn -f backend/pom.xml spring-boot:run
```

3. 启动前端：

```powershell
Set-Location frontend
npm ci
npm run dev
```

访问 `http://localhost:5173`。后端 dev 配置开启 Swagger UI：`http://localhost:8080/swagger-ui.html`，OpenAPI JSON：`http://localhost:8080/v3/api-docs`。

## 7. 环境变量

| 变量 | 默认/示例 | 说明 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` / Compose 中 `docker` | `docker` 关闭 Swagger |
| `SERVER_PORT` | `8080` | 后端端口 |
| `DB_URL` | 本机 `127.0.0.1:3307/grade_system` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `grade_app` / 演示密码 | 应用数据库账号 |
| `APP_JWT_SECRET` | 本地开发默认值 | 生产/演示部署必须替换，≥32 字节 |
| `APP_JWT_EXPIRE_MINUTES` | `120` | JWT 有效期（分钟） |
| `APP_CORS_ORIGINS` | 本地 dev `http://localhost:5173,http://127.0.0.1:5173`；Compose 默认 `http://localhost:8080,http://127.0.0.1:8080` | 允许的浏览器来源；浏览器同源 POST 也会携带 `Origin`，必须列入白名单；修改 `APP_PORT` 或使用域名时同步覆盖 |
| `APP_UPLOAD_DIR` | `./uploads` / 容器 `/app/uploads` | 变更附件目录 |
| `MYSQL_ROOT_PASSWORD` | `.env` 必填 | Compose MySQL root 密码 |
| `MYSQL_DATABASE` / `MYSQL_USER` / `MYSQL_PASSWORD` | `grade_system` / `grade_app` / 必填 | Compose 初始化数据库 |
| `APP_PORT` | `8080` | Compose 对外前端端口 |

`.env` 已在 `.gitignore` 中忽略；仅提交 `.env.example`。

## 8. 数据库与业务口径

- 19 张表、InnoDB、`utf8mb4_0900_ai_ci`；外键、唯一键、CHECK 与生成列共同保证完整性。
- 数据量：3 学院、6 专业、8 行政班、240 学生、18 教师、20 课程、3 学期、40 教学班、1440 名单、1428 成绩、5 变更申请、122 成绩审计、22 操作日志。
- 当前学期：`2026-2027学年第一学期`，选课窗口 `2026-08-24 08:00`—`2026-09-06 23:59`（已关闭），录入窗口 `2026-12-15 08:00`—`2026-12-31 23:59`（按 2026-12-21 开放）。
- 总评：`(平时×比例 + 期中×比例 + 期末×比例) / 100`，`HALF_UP` 保留 2 位；比例均在 0–100 且合计 100。
- 标记：`NORMAL` 必填平时、期末（期中比例 > 0 时必填期中）；`ABSENT`/`CHEAT` 总评固定 0.00；`DEFERRED` 总评 `NULL`，不参与统计与 GPA。
- 绩点阶梯：≥90→4.0，≥85→3.7，≥82→3.3，≥78→3.0，≥75→2.7，≥72→2.3，≥68→2.0，≥64→1.5，≥60→1.0，否则 0；GPA/加权平均按学分加权，`HALF_UP` 保留 2 位。
- 统计仅取 `APPROVED` 成绩；缓考排除；缺考/作弊 0 分计入平均；及格与优秀只统计 `NORMAL` 标记且总评 ≥60 / ≥90。
- 学生1已通过 10 门、32.5 学分，加权平均 78.57，GPA 2.79。

## 9. 测试与校验

- SQL 完整性检查：`sql/03_validate.sql`，当前真实输出 `docs/validation-output.txt` 为 **48/48 PASS**。
- 后端自动化：`mvn clean verify -f backend/pom.xml`，测试覆盖成绩计算单元测试及认证授权、基础数据、教学班、成绩工作流、变更申请、查询统计导出等真实 MySQL 集成测试。
- 前端构建：`npm ci && npm run build`（`vue-tsc -b && vite build`）。
- 最终一轮复测的精确命令、时间、统计与未执行项统一记录在 `docs/test-report.md` / `docs/04-test-report.md`。

已执行：Docker Compose 实机部署、三服务健康检查、空卷初始化 SQL 48/48 PASS 与 HTTP/API 冒烟 18/18 PASS（2026-12-22，详见 `docs/04-test-report.md` 第 9 节）；并修复 Nginx 安全头继承与 Docker 同源浏览器登录 CORS 403（CORS 定向回归 10/10 PASS）。

仍未执行：1 万条成绩性能专项、真实 Chrome/Edge 多分辨率人工走查与系统截图、Office/WPS 实际打开导出的 XLSX、WPS 实开报告与人工视觉验收、正式 PDF 导出。

## 10. 常见问题

1. **MySQL 初始化脚本未执行**：官方镜像只在数据目录为空的首次启动执行 `/docker-entrypoint-initdb.d`；需要重置时用 `docker compose down -v`。
2. **后端连不上 MySQL**：确认 `DB_URL` 主机名；Compose 内为 `mysql:3306`，本机开发为 `127.0.0.1:3307`。
3. **前端接口 502/404**：确认 Nginx `location /api/` 与 `proxy_pass http://backend:8080/api/;` 的尾斜杠，以及后端 `backend` 健康状态。
4. **Windows PowerShell 解析 MySQL `-h` 参数异常**：使用长参数 `--host=127.0.0.1 --port=3307`。
5. **上传附件失败**：只接受真实 PDF/PNG/JPG 内容，最大 5MB；确保 `APP_UPLOAD_DIR` 可写。
6. **JWT 配置错误**：`APP_JWT_SECRET` 至少 32 字节；退出接口为无状态语义，服务端不维护 token 黑名单。
7. **演示数据时间**：演示数据与录入窗口按 2026-12-21 基线构造，2026-12-22 Docker 实机验证时仍在窗口内；其他日期演示时录入窗口是否开放以数据库 `semester` 配置和当前系统时间为准。
8. **浏览器登录返回 403 / `Invalid CORS request`**：Docker 部署下浏览器以 `http://localhost:8080` 访问时，同源 POST 仍会携带 `Origin`，后端 `APP_CORS_ORIGINS` 必须包含该来源（Compose 默认已包含 `http://localhost:8080,http://127.0.0.1:8080`）；若修改 `APP_PORT` 或使用域名，请同步设置并执行 `docker compose up -d --build backend`。

## 11. 文档索引与 AI 使用

- `docs/01-requirements.md`：需求规格与权限矩阵
- `docs/02-architecture.md`：架构、模块、关键流程与依赖核验
- `docs/03-database.md`：E-R 与 19 张表说明
- `docs/api.md`：接口与错误码
- `docs/04-test-report.md`、`docs/test-report.md`：最终测试报告
- `docs/05-deployment.md`：本地与 Docker 部署
- `docs/dev-log.md`：阶段 0—11 真实开发记录
- `AI使用说明.md`：AI 工具、分工、核验与原始对话导出状态

> 设计报告已按负责人提供的学校原版 Word 模板《Java Web 课程设计报告模板 .docx》构建，正式交付文件为 `outputs/JavaWeb课程设计报告.docx`（1,991,093 字节，SHA-256 `67EDB2AD0CD38138A10BF7C9AE9545B2DB1255C8FA93CB2506E0E42D9B8DD425`）。唯一一次 Microsoft Word COM 已更新目录/域并保存为 42 页，但原始记录为 `partial`：保存后计算哈希时因文件占用报错，PDF 导出未尝试，按要求未重试；只读结构复核 40/40 PASS。WPS 未实开，人工视觉验收待负责人完成，当前没有正式 PDF。GitHub 远程推送已完成：公开仓库 <https://github.com/cellininatexas-glitch/Javaweb-grade-system>（经负责人添加的仓库 Deploy Key 以 SSH 推送，未使用 `gh`；最终隐私清理阶段已重写 `main` 历史并使用 `git push --force-with-lease origin main` 更新远端，源码与历史中的个人身份信息及学校名称、学院名称、学校英文缩写、学校邮箱域、Java 包名与 JWT 默认密钥中的学校标识均已完成脱敏，提交身份统一为 `Project Maintainer <maintainer@users.noreply.github.com>`；过程与清理边界见 `docs/dev-log.md` 阶段 9）。Docker Compose 实机验证已于 2026-12-22 完成：三服务 `healthy`、空卷 SQL 48/48 PASS、HTTP/API 冒烟 18/18 PASS，Nginx 安全响应头继承缺陷已修复并回归；详见 `docs/dev-log.md` 阶段 8。
