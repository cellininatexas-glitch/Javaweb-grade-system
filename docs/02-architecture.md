# 系统架构设计

> 大学成绩管理系统 · 课程设计项目组 · 《Java Web 应用》课程设计  
> 负责人：课程设计项目组｜指导教师：课程指导教师｜2026—2027 学年第一学期  
> 本文与当前仓库代码、`backend/pom.xml`、`frontend/package-lock.json` 及 `work/dependency-tree.txt` 的实际解析结果一致。

## 1. 架构目标与约束

系统采用前后端分离的 B/S 架构：前端为 Vue 3 单页应用，后端为 Spring Boot 4 REST API，数据持久化到 MySQL 8.4。设计重点不是“能增删改查”，而是把成绩业务中的**窗口控制、名单来源、状态机、审批留痕、角色数据范围和并发控制**放在服务端闭环实现。

硬约束：

1. 后端必须使用 Spring Boot 4.x、Java 21；前端必须使用 Vue 3 + TypeScript + Vite。
2. 认证采用无状态 JWT，不依赖服务端 Session；密码只存 BCrypt 哈希。
3. 权限采用“菜单/按钮权限码 + Service 数据范围”双重校验，前端隐藏不能替代后端鉴权。
4. 成绩、变更申请和成绩审计日志禁止删除；关键写操作均有事务与日志。
5. Docker 配置必须可复现；2026-12-22 已在 Docker Engine 29.10.2 + Compose v5.8.1 上实机验证三服务部署、空卷初始化、HTTP/API 冒烟、重启/重建与日志检查。

## 2. 总体架构

```mermaid
flowchart LR
    U[浏览器<br/>Chrome / Edge] -->|HTTP / JSON / JWT| N[Vue 3 SPA<br/>Element Plus · Pinia · Router · ECharts]
    N -->|/api/v1 REST| S[Spring Boot 4.2.1<br/>Tomcat 11 · Spring MVC]
    subgraph B[后端分层]
      C[Controller 层<br/>路由 · 参数校验 · @PreAuthorize]
      A[Service 层<br/>业务状态机 · 数据范围 · 事务 · 计算]
      M[Mapper 层<br/>MyBatis-Plus / DynamicSqlMapper / StatsMapper]
      X[横切能力<br/>JWT Filter · 操作日志拦截器 · 全局异常 · 统一响应]
      C --> A --> M
      X -.-> C
    end
    S --> C
    M -->|JDBC / HikariCP| D[(MySQL 8.4<br/>grade_system / grade_system_test)]
    S -->|Apache POI 流式导出| F[.xlsx 文件]
    S -->|校验后 UUID 文件| P[(uploads 附件目录)]
    N -.->|开发环境 Vite 代理 / 部署 Nginx 反向代理| S
```

### 2.1 请求链路

1. 浏览器在 `Authorization: Bearer <token>` 中携带 JWT。
2. `JwtAuthenticationFilter` 解析签名、有效期与用户信息，检查账号当前启用状态，构造 `LoginUser` 并写入 Spring Security 上下文。
3. Controller 通过 `@PreAuthorize("hasAuthority('...')")` 做第一层权限校验，部分入口再调用 `SystemService.require` 做业务层显式校验。
4. Service 根据 `CurrentUser` 注入的用户 id、教师 id、学生 id 构造数据范围条件，避免只靠前端传参。
5. Mapper 使用参数绑定执行查询/更新；事务方法在 Service 上提交或回滚。
6. 响应统一封装为 `ApiResponse<T>`，分页封装为 `PageResult<T>`；异常由 `GlobalExceptionHandler` 映射为统一错误码。
7. Controller 之外的写操作与登录行为由 `OperationLogInterceptor` 记录操作日志；成绩状态流转另写 `score_audit_log`。

## 3. 后端分层与包结构

```text
backend/src/main/java/com/gradesystem/grade
├─ common/        ApiResponse、PageResult、BusinessException、GlobalExceptionHandler
├─ config/        Jackson、MyBatis-Plus、Web MVC 配置
├─ security/      JWT、SecurityConfig、CurrentUser、LoginUser、操作日志拦截器
├─ controller/    Auth/BaseData/TeachingClass/Score/ChangeRequest/Statistics/System/Log
├─ service/       Auth/BaseData/TeachingClass/Score/ChangeRequest/Statistics/System/ExcelExport + GradeCalculator
├─ mapper/        DynamicSqlMapper、CustomSqlMapper、StatsMapper、SqlProvider、QuerySpec
├─ dto/           AuthDtos、BaseDtos、TeachingDtos、ScoreDtos、ChangeDtos、SystemDtos
└─ GradeSystemApplication.java
```

| 层 | 主要职责 | 典型类 |
|---|---|---|
| Controller | 路由、Bean Validation、`@PreAuthorize`、响应封装、文件流响应头 | `ScoreController`、`TeachingClassController`、`ChangeRequestController` |
| Service | 权限数据范围、状态机、事务、公式计算、审计、导出 | `ScoreService`、`TeachingClassService`、`ChangeRequestService`、`GradeCalculator`、`ExcelExportService` |
| Mapper | 动态条件分页、统计聚合、字典选项与通用 CRUD | `DynamicSqlMapper`、`StatsMapper`、`CustomSqlMapper`、`SqlProvider` |
| 安全 | JWT 认证、BCrypt、401/403、CORS、无状态策略 | `SecurityConfig`、`JwtService`、`JwtAuthenticationFilter` |
| 横切 | 统一异常映射、日志记录、JSON 时间格式 | `GlobalExceptionHandler`、`OperationLogInterceptor`、`JacksonConfig` |

### 3.1 事务与一致性设计

- 教学班发布：在一个事务内校验草稿状态与行政班关联，批量生成 `teaching_class_student` 名单，更新状态为 `PUBLISHED`。
- 成绩批量保存：同一教学班的一次批量请求在同一事务内逐条校验名单归属、完整性、比例、乐观锁版本并保存，避免部分成功。
- 成绩提交：事务内检查整班成绩是否完整、是否处于开放录入窗口、是否存在可提交草稿/退回数据，批量改为 `SUBMITTED` 并写审计。
- 整体审核：管理员通过/退回整班 `SUBMITTED` 成绩，写 `reviewed_by/reviewed_at/reject_reason`，同时写 `score_audit_log`。
- 成绩变更审批：事务内锁定待审申请，生成新成绩、更新原表、把申请改为 `APPROVED/REJECTED`，并写变更审计；数据库生成的 `pending_score_id` 唯一索引保证同一成绩至多一个待审申请。
- 附件保存：先校验扩展名与真实文件头（PDF `%PDF-`、PNG、JPEG 魔数），大小 ≤5MB，再以 UUID 文件名写入 `APP_UPLOAD_DIR`；数据库仅保存原始名与随机名，下载时按角色范围校验。

### 3.2 并发与防重复

- `score.version` 作为乐观锁版本号，更新时校验旧版本，版本不一致返回业务错误，防止两名终端覆盖保存。
- `score_change_request.pending_score_id` 是 STORED 生成列：`status='PENDING'` 时等于 `score_id`，其他状态为 `NULL`；配合唯一索引只允许一条待审申请。
- `semester.current_flag` 同样使用生成列与唯一索引，从数据库层保证全库至多一个当前学期。
- 所有动态查询的排序字段使用白名单，关键字使用 `LIKE ?` 参数绑定，不拼接用户输入。

## 4. 核心状态机与业务规则

### 4.1 教学班状态

```mermaid
stateDiagram-v2
    [*] --> DRAFT: 新建教学班
    DRAFT --> DRAFT: 修改/关联行政班/删除(未录成绩)
    DRAFT --> PUBLISHED: 发布并生成名单
    PUBLISHED --> CLOSED: 关闭(无 SUBMITTED 成绩)
    PUBLISHED --> PUBLISHED: 选课窗口内补选/退选
    CLOSED --> CLOSED: 名单与成绩冻结
```

- 仅 `DRAFT` 可发布；发布由关联行政班生成名单，发布后不能删除。
- 仅 `PUBLISHED` 且不存在 `SUBMITTED` 成绩时可关闭；关闭后禁止名单变更、成绩修改/提交。
- 名单补选/退选只能在当前学期选课窗口内进行；管理员可按规则管理，教师仅能操作本人教学班。

### 4.2 成绩状态

```mermaid
stateDiagram-v2
    [*] --> DRAFT: 保存草稿/缺项待录
    DRAFT --> DRAFT: 修改保存
    DRAFT --> SUBMITTED: 整班完整性检查通过后提交
    SUBMITTED --> APPROVED: 管理员整班通过
    SUBMITTED --> REJECTED: 管理员整班退回(原因必填)
    REJECTED --> REJECTED: 教师修改后保存
    REJECTED --> SUBMITTED: 重新提交
    APPROVED --> APPROVED: 变更申请审批后更新
```

- 管理员没有 `score:entry`/`score:save`/`score:submit` 权限，不能代替教师录入。
- 教师仅能访问本人教学班；学生只能查询本人 `APPROVED` 成绩。
- 缓考总评为 `NULL` 且不计入统计/GPA；缺考、作弊总评固定为 `0.00`。

### 4.3 成绩变更申请状态

```mermaid
stateDiagram-v2
    [*] --> PENDING: 教师对本人 APPROVED 成绩发起
    PENDING --> APPROVED: 管理员通过，新成绩生效
    PENDING --> REJECTED: 管理员驳回(原因必填)
```

### 4.4 成绩计算口径

- 比例校验：`usual_ratio + midterm_ratio + final_ratio = 100`，三项均在 `[0,100]`。
- 总评：`total = (usual × usual_ratio + midterm × midterm_ratio + final × final_ratio) / 100`，使用 `BigDecimal`、`HALF_UP` 保留两位。
- 正常成绩要求平时、期末必填；期中比例大于 0 时期中必填；比例 0 时对应字段可为空。
- 绩点阶梯：≥90→4.0，≥85→3.7，≥82→3.3，≥78→3.0，≥75→2.7，≥72→2.3，≥68→2.0，≥64→1.5，≥60→1.0，否则 0。GPA/加权平均按学分加权并 `HALF_UP` 保留两位。
- 统计仅取 `APPROVED`；缓考排除；缺考/作弊 0 分计入平均；及格率/优秀率只统计 `NORMAL` 且总评 ≥60 / ≥90。

## 5. 前端架构

```text
frontend/src
├─ main.ts / App.vue
├─ api/http.ts                 Axios 实例、JWT 注入、401/403 统一处理
├─ router/index.ts             路由守卫、权限 meta、角色首页
├─ stores/auth.ts              token、用户资料、权限码、菜单树
├─ layout/                     MainLayout、SideNav（响应式折叠侧栏）
├─ views/
│  ├─ Login.vue / Profile.vue / Dashboard.vue
│  ├─ base/CrudView.vue        7 类基础数据配置化 CRUD
│  ├─ teaching/                TeachingClasses、ScoreEntry、ScoreReview
│  ├─ scores/                  Scores、ChangeRequests
│  ├─ stats/Statistics.vue     ECharts 图表与筛选
│  ├─ system/                  Users、Roles
│  └─ logs/                    OperationLogs、AuditLogs
├─ components/ChartBox.vue     ECharts 容器、resize、空态
└─ styles/main.css             全站视觉基线
```

- 路由守卫：未登录跳转 `/login`；已登录按 `/auth/me` 返回的权限码控制菜单与页面访问。
- `http.ts` 在请求拦截器附加 Bearer token；响应拦截器统一处理 `code != 0`、401 清空登录态并回到登录页、403 提示无权访问。
- 表格/表单使用 Element Plus，确认操作使用 `ElMessageBox`，导出使用 Blob 下载并读取 `Content-Disposition`。
- 图表使用 ECharts 6，`ChartBox` 监听尺寸变化并释放实例，避免切换页面后遗留监听。
- 该仓库**没有真实浏览器多分辨率手工走查截图**；现有界面由 `npm run build` 证明可编译，响应式效果仍需项目负责人在 Chrome/Edge 实机走查后确认。

## 6. 依赖兼容性核验记录

核验命令：`mvn -f backend/pom.xml dependency:tree`（输出保存于 `work/dependency-tree.txt`）与 `frontend/package-lock.json`。核验日期：2026-12-21。

### 6.1 后端依赖

| 组件 | 实际解析版本 | 说明与兼容性结论 |
|---|---|---|
| Spring Boot Parent | 4.2.1 | 使用 Boot 4 模块化 Starter：`spring-boot-starter-webmvc`、`spring-boot-starter-security`、`spring-boot-starter-validation`、`spring-boot-starter-actuator` |
| Spring Framework | 7.1.1 | 由 Boot 4.2.1 BOM 管理；Jakarta Servlet 6.1 / Tomcat 11 环境，无 Spring 5 遗留导入 |
| Tomcat Embed | 11.0.30 | Boot 4 默认容器，与 Spring Framework 7 对齐 |
| Spring Security | 7.2.1 | `@EnableMethodSecurity`、`@PreAuthorize`、SecurityFilterChain Lambda DSL 均采用新 API |
| Jackson | 3.1.9（Boot 默认） | Boot 4 使用 `tools.jackson.*` 新坐标；业务 DTO 与统一响应使用 Boot 自动配置 |
| JJWT | 0.13.0 | `jjwt-jackson` 传递引入 `com.fasterxml.jackson.core:jackson-databind:2.21.9`，与 Jackson 3 坐标不同、共存于运行时；集成测试覆盖签发/解析/篡改 token |
| MyBatis-Plus | 3.5.19（Boot 4 专用 Starter） | 使用 `mybatis-plus-spring-boot4-starter` + `mybatis-plus-jsqlparser`；配套 `mybatis-spring 4.1.0` |
| MySQL Connector/J | 26.10.0 | 由 Boot BOM 管理；连接 MySQL 8.4.10 实测成功 |
| HikariCP | 7.1.0 | Boot JDBC 默认连接池，`maximum-pool-size: 10`、`connection-timeout: 5000` |
| Apache POI | 5.5.1 | `SXSSFWorkbook` 流式导出 `.xlsx`；自动化测试断言可解析为工作簿 |
| springdoc-openapi | 3.3.0 | 仅 dev 开启 `/v3/api-docs`、`/swagger-ui.html`；docker profile 关闭 |
| Lombok | 1.18.48 | 仅编译期使用，Boot 插件打包时排除 |
| 测试栈 | JUnit 6.1.3 / Mockito 5.24.0 / AssertJ 3.27.7 / Hibernate Validator 9.1.6 | `spring-boot-starter-test` 在 Boot 4 拆分为 test + webmvc-test + security-test，项目已分别声明 |

**Boot 4 适配要点：**

1. `spring-boot-starter-web` 在 Boot 4 中已模块化，本项目使用 `spring-boot-starter-webmvc`；测试对应使用 `spring-boot-starter-webmvc-test`。
2. MyBatis-Plus 必须使用 Boot 4 专用 Starter，否则与 Boot 4 自动配置不兼容；分页还需要 `mybatis-plus-jsqlparser`。
3. Jackson 3 与 JJWT 传递的 Jackson 2 包名不同（`tools.jackson` 与 `com.fasterxml.jackson`），不能仅凭依赖树出现两个版本判定冲突；`mvn clean verify` 与真实 JWT 登录测试已验证可用。
4. Boot 4 测试 Starter 拆分后，分别引入 `spring-boot-starter-test`、`spring-boot-starter-webmvc-test`、`spring-boot-starter-security-test`。
5. `MockMvc` 集成测试直接连接 3307 的 `grade_system_test`，测试后保留基线脚本可重置；测试配置 `server.port: 0`，避免占用开发端口。

### 6.2 前端依赖

根据 `frontend/package-lock.json` 锁定并安装：Vue `3.5.48`、Element Plus `2.14.10`、Pinia `3.0.4`、Vue Router `4.6.5`、Axios `1.22.0`、ECharts `6.1.0`、TypeScript `5.9.3`、Vite `7.3.8`、vue-tsc `3.4.4`、`@vitejs/plugin-vue`（由 lock 解析）。本机 Node `24.19.0`、npm `11.17.0`；Vite 构建输出 2400 个模块并成功生成 `dist/`。

## 7. 部署架构

```mermaid
flowchart LR
    C[浏览器 :${APP_PORT:-8080}] --> F[frontend 容器<br/>Nginx 1.28]
    F -->|/api/ proxy_pass| B[backend 容器<br/>Temurin 21 JRE :8080]
    B -->|JDBC mysql:3306| M[(mysql 容器<br/>MySQL 8.4)]
    M --- V1[(mysql_data)]
    B --- V2[(uploads_data)]
    I[./sql/*.sql] -. 首次初始化 .-> M
```

- `docker-compose.yml` 定义 `mysql`、`backend`、`frontend` 三个服务与两个命名卷；MySQL 通过健康检查后启动 backend，backend 健康后启动 frontend。
- 后端使用 `docker` profile，关闭 Swagger，使用非 root 用户运行；前端 Nginx 配置 `/api/` 反向代理、SPA 回退、静态资源缓存、`/healthz` 与安全响应头（子级 `location` 中显式保留，避免 `add_header` 继承丢失）。
- 2026-12-22 实机验证：三服务 `healthy`，空卷初始化 SQL 48/48 PASS，HTTP/API 冒烟 18/18 PASS；`restart`、`down` 保留卷重建、唯一一次 `down -v` 空卷初始化与最终 `up -d --build` 均通过，最终三服务日志 `ERROR/FATAL/Exception/Traceback` 均为 0。Docker 验证与本地 Maven/Node/SQL 验证结果相互独立且均已留痕，详见 `docs/05-deployment.md` 第 4 节与 `docs/04-test-report.md` 第 9 节。

## 8. 设计取舍与已知边界

| 取舍 | 原因 | 影响 |
|---|---|---|
| 无状态 JWT，不做 token 黑名单 | 课程规模与服务端简化；退出仅清前端 token 并记日志 | 退出后旧 token 在有效期内仍可用，测试已明确记录该语义 |
| 管理员不能调用教师成绩录入接口 | 严格落实“教师录入、管理员审核”分离 | 管理员需观看/导出成绩时走查询接口，不代替教师提交 |
| 不提供用户删除接口 | 关联教职工/学生档案与审计，物理删除破坏历史 | 只能禁用账号；学生/教师档案删除受外键引用保护 |
| MySQL 生成列唯一索引 | 把“同一成绩至多一个待审申请”的并发约束交给数据库 | 不依赖应用层先查后写，需 MySQL 8.x（项目已锁定 8.4） |
| 变更附件仅收 PDF/PNG/JPG | 依据真实文件头校验，避免可执行文件与伪造扩展名 | 不支持 Office 文档附件；大小上限 5MB |
| 不实现批量 Excel 导入、通知、PDF 成绩单、补考重修 | 课程周期内优先完成主流程与质量 | 在 README、需求与报告中明确列为未实现 |
