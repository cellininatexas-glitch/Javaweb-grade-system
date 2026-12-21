# REST API 说明

> 基础路径：`/api/v1`  
> 认证：除登录、健康检查与开发环境 Swagger 外，均需 `Authorization: Bearer <JWT>`。  
> 代码来源：`backend/src/main/java/com/gradesystem/grade/controller/` 与 `dto/`；开发环境可访问 `/swagger-ui.html` 查看 OpenAPI 文档，生产/docker profile 关闭。

## 1. 通用约定

### 1.1 统一响应

普通 JSON 接口返回：

```json
{
  "code": 0,
  "message": "操作成功",
  "data": {},
  "timestamp": "2026-12-21 17:46:00"
}
```

- `code == 0` 表示成功；非 0 为业务或系统错误，HTTP 状态码同时反映错误类别。
- 分页数据：`data = { "records": [], "total": 1428, "page": 1, "size": 10 }`。
- 未登录 401 与 Security 层 403 由 `SecurityConfig` 直接输出精简结构：`{"code":40100|40300,"message":"...","data":null}`。
- 文件导出接口直接返回二进制流，不使用 `ApiResponse`；文件名通过 `Content-Disposition: attachment; filename*=UTF-8''...` 返回。

### 1.2 认证与密码

- 登录成功 `data = { token, tokenType: "Bearer", expiresIn, user }`；后续请求携带 `Authorization: Bearer <token>`。
- 密码用 BCrypt(10) 存储；改密要求 `8–32` 位且同时包含字母与数字。
- JWT 默认有效期 120 分钟，由 `APP_JWT_EXPIRE_MINUTES` 配置；`POST /auth/logout` 仅记日志，**不维护服务端 token 黑名单**，前端需清除本地 token。
- 演示账号：`admin / Admin@123`、`teacher1 / Teacher@123`、`student1 / Student@123`。

### 1.3 错误码

| HTTP | code | 含义 |
|---:|---:|---|
| 400 | 40000 | 请求参数校验失败、JSON 格式错误、缺少必填参数或参数类型错误 |
| 400 | 40002 | 上传文件超过 5MB |
| 400 | 40010 | 原密码不正确 |
| 401 | 40100 | 未登录、token 无效/过期 |
| 403 | 40300 | 权限不足或数据范围不允许 |
| 404 | 40400 | 接口或资源不存在 |
| 405 | 40500 | HTTP 方法不支持 |
| 409 | 40900 | 唯一键冲突（账号、代码等重复） |
| 409 | 40901 | 外键/完整性约束冲突或数据存在引用 |
| 415 | 41500 | 不支持的 Content-Type |
| 500 | 50000 | 未预期的服务器内部错误（不向前端暴露堆栈） |

业务错误还会返回 `40001`（业务规则不满足，如窗口关闭、状态不可流转、成绩不完整等）；具体 HTTP 状态由 `BusinessException` 决定，常见为 400/403/404/409。

## 2. 认证与个人中心 `/api/v1/auth`

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/auth/login` | 匿名 | 登录；请求体 `{username,password}` |
| GET | `/auth/me` | 已登录 | 返回用户资料、权限码、菜单树及教师/学生档案 |
| PUT | `/auth/profile` | `profile:view` | 更新姓名、电话、邮箱；请求体 `{realName,phone,email}` |
| PUT | `/auth/password` | `profile:password` | 修改密码；请求体 `{oldPassword,newPassword}` |
| POST | `/auth/logout` | 已登录 | 写退出操作日志；JWT 本身保持无状态 |

登录示例：

```http
POST /api/v1/auth/login
Content-Type: application/json

{"username":"admin","password":"Admin@123"}
```

## 3. 基础数据 `/api/v1/base`

`GET /base/options`：所有已登录角色可用，返回学院、专业、班级、教师、课程、学期等下拉选项。

以下 7 类资源均提供 `GET` 分页、`POST` 新增、`PUT /{id}` 修改、`DELETE /{id}` 删除；删除被引用数据时由外键保护并返回 409。

| 资源 | GET 列表筛选参数（除 page/size 外） | 权限码（读/写） | 请求体主要字段 |
|---|---|---|---|
| `/base/colleges` | `keyword` | `base:college:list` / `base:college:manage` | `code, name, description` |
| `/base/majors` | `keyword, collegeId` | `base:major:list` / `base:major:manage` | `collegeId, code, name, duration(2–8)` |
| `/base/classes` | `keyword, majorId` | `base:class:list` / `base:class:manage` | `majorId, code, name, grade(2000–2100)` |
| `/base/students` | `keyword, classId` | `base:student:list` / `base:student:manage` | `studentNo, name, gender, classId, enrollmentYear, phone, email, status` |
| `/base/teachers` | `keyword, collegeId` | `base:teacher:list` / `base:teacher:manage` | `teacherNo, name, gender, collegeId, title, phone, email, status` |
| `/base/courses` | `keyword, collegeId` | `base:course:list` / `base:course:manage` | `code, name, collegeId, credit(0.5–20), hours(1–500), courseType, examType` |
| `/base/semesters` | `keyword` | `base:semester:list` / `base:semester:manage` | `academicYear, term, name, startDate, endDate, selectStart, selectEnd, entryStart, entryEnd, isCurrent` |

业务联动：

- 新建学生自动创建 `s+学号` 登录账号，初始密码 `Student@123`；新建教师自动创建 `t+工号` 账号，初始密码 `Teacher@123`。
- 删除学生/教师档案受教学班名单、成绩、操作日志等外键与业务规则保护；无用户删除接口。

## 4. 教学班与名单 `/api/v1/teaching-classes`

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/teaching-classes` | `teaching:class:list` | 分页筛选：`page,size,semesterId,status,keyword`；教师只返回本人教学班，管理员返回全部 |
| GET | `/teaching-classes/{id}` | `teaching:class:list` | 详情；教师仅本人教学班 |
| GET | `/teaching-classes/{id}/roster` | `teaching:class:list` | 名单明细；按角色限制范围 |
| POST | `/teaching-classes` | `teaching:class:manage` | 新建草稿；请求体 `code,courseId,teacherId,semesterId,capacity,usualRatio,midtermRatio,finalRatio,classIds` |
| PUT | `/teaching-classes/{id}` | `teaching:class:manage` | 修改草稿；教师仅本人教学班 |
| DELETE | `/teaching-classes/{id}` | `teaching:class:manage` | 仅 DRAFT、从未录成绩且满足关联规则时可删 |
| POST | `/teaching-classes/{id}/publish` | `teaching:class:manage` | 发布草稿，按关联行政班生成名单 |
| POST | `/teaching-classes/{id}/close` | `teaching:class:manage` | 关闭 PUBLISHED 教学班；存在 SUBMITTED 成绩则拒绝；关闭后冻结 |
| POST | `/teaching-classes/{id}/roster` | `teaching:class:manage` | 补选学生；请求体 `{studentId}`；须在选课窗口内 |
| DELETE | `/teaching-classes/{id}/roster/{studentId}` | `teaching:class:manage` | 退选；须在选课窗口内且受成绩/状态规则限制 |

教学班比例必须满足三项在 0–100 且合计 100；发布由后端事务生成名单，不允许前端直接伪造名单。

## 5. 成绩查询、录入、审核与导出 `/api/v1/scores`

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/scores` | `score:query` | 多条件分页：`page,size,semesterId,teachingClassId,keyword,status,mark,minTotal,maxTotal,sortBy,sortDir`；按角色数据范围过滤 |
| GET | `/scores/{id}` | `score:query` | 单条详情；管理员全局、教师本人教学班、学生仅本人 APPROVED |
| GET | `/scores/my` | `score:query` | 学生本人已通过成绩分页：`page,size,semesterId,keyword`；非学生 403 |
| GET | `/scores/my/summary` | `score:query` | 学生本人学分、加权平均、GPA 汇总；可选 `semesterId` |
| GET | `/scores/my/export` | `score:export` | 学生导出本人成绩单 `.xlsx`；可选 `semesterId`；非学生 403 |
| GET | `/scores/export` | `score:export` | 按查询条件导出成绩明细 `.xlsx`（与 `/scores` 相同筛选参数） |
| GET | `/scores/entry/{tcId}` | `score:entry` | 获取教师本人教学班的录入表（名单、已有成绩、缺项统计）；管理员不可调用 |
| PUT | `/scores/entry/{tcId}` | `score:save` | 批量保存草稿/修改；请求体 `{scores:[{studentId,usualScore,midtermScore,finalScore,mark,version}]}`，单次最多 200 条 |
| POST | `/scores/entry/{tcId}/submit` | `score:submit` | 完整性校验通过后整班提交审核；须处于录入窗口且无已关闭冻结 |
| GET | `/scores/review/pending` | `score:review` | 管理员分页查看待审核教学班：`page,size` |
| POST | `/scores/review/{tcId}/approve` | `score:review:action` | 管理员整班通过；可选请求体 `{comment}` |
| POST | `/scores/review/{tcId}/reject` | `score:review:action` | 管理员整班退回；请求体 `{reason}`，原因必填且 ≤500 字 |

保存/提交业务规则：

- 教师只能操作 `teacher_id` 对应本人教学班；管理员即使拥有查询权限也不能调用录入接口。
- `mark` 取 `NORMAL/ABSENT/DEFERRED/CHEAT`；`version` 用于乐观锁。
- 缺考/作弊总评为 0.00，缓考总评为 `NULL`；`NORMAL` 按比例公式计算，详见架构文档。
- 提交前必须覆盖名单内所有学生且状态/成绩满足完整性规则；`REJECTED` 成绩修改保存后重新回到可提交流程。

## 6. 成绩变更申请 `/api/v1`

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/change-requests` | `score:change:list` | 分页筛选：`page,size,status,keyword,semesterId,teachingClassId,studentId`；按角色范围过滤 |
| GET | `/change-requests/{id}` | `score:change:list` | 申请详情；教师/学生受数据范围限制 |
| POST | `/scores/{scoreId}/change-requests` | `score:change:apply` | 教师对本人教学班 APPROVED 成绩发起；`multipart/form-data`，字段 `newUsualScore,newMidtermScore,newFinalScore,newMark,reason,attachment` |
| GET | `/change-requests/{id}/attachment` | `score:change:list` | 下载附件（按角色范围校验） |
| POST | `/change-requests/{id}/approve` | `score:change:review` | 管理员通过；可选请求体 `{comment}`；事务内更新成绩并写审计 |
| POST | `/change-requests/{id}/reject` | `score:change:review` | 管理员驳回；请求体 `{reason}` |

附件规则：

- 只接受真实 PDF、PNG、JPEG/JPG（按文件头魔数，而非只看扩展名），最大 5MB；保存时 UUID 重命名，原文件名仅作展示。
- 同一成绩最多一个 `PENDING` 申请，由数据库生成列唯一索引约束；重复申请返回冲突/业务错误。
- 审批通过后的新总评由服务端重新计算，前端不得直接传 `newTotalScore`。

## 7. 统计分析与导出 `/api/v1/statistics`

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/statistics/overview` | `statistics:view` | 概览卡片数据，按角色范围聚合 |
| GET | `/statistics/analysis` | `statistics:view` | 分数段、均分、及格率、优秀率等分析；筛选参数 `semesterId,courseId,teacherId,classId,teachingClassId` |
| GET | `/statistics/ranking` | `statistics:view` | 排名列表；同上筛选 |
| GET | `/statistics/trend` | `statistics:view` | 学期趋势；同上筛选 |
| GET | `/statistics/export` | `statistics:export` | 导出统计排名报表 `.xlsx`；同上筛选 |

统计只取 `APPROVED` 成绩；缓考排除；缺考/作弊 0 分计入平均；及格/优秀只统计 `NORMAL`。管理范围为全局，教师为本人教学班，学生为本人。

## 8. 系统管理与日志 `/api/v1/system`、`/api/v1/logs`

### 8.1 用户、角色与权限

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/system/users` | `system:user:list` | 分页筛选：`page,size,keyword,userType,status` |
| POST | `/system/users` | `system:user:manage` | 新增用户；请求体 `username,realName,userType,phone,email,status`；初始密码 `Grade@123` |
| PUT | `/system/users/{id}` | `system:user:manage` | 修改用户资料；内置管理员受保护 |
| PUT | `/system/users/{id}/status` | `system:user:manage` | 启禁用账号；请求体 `{status:0|1}`；内置管理员/当前账号受保护 |
| PUT | `/system/users/{id}/reset-password` | `system:user:manage` | 重置密码并返回初始密码；内置管理员规则受保护 |
| GET | `/system/roles` | `system:role:list` | 角色列表 |
| GET | `/system/roles/{id}/permissions` | `system:role:list` | 某角色已有权限 id 列表 |
| PUT | `/system/roles/{id}/permissions` | `system:role:manage` | 更新角色权限；请求体 `{permissionIds:[...]}`；ADMIN 权限不可收窄 |
| GET | `/system/permissions/tree` | `system:role:list` | 权限树（菜单/按钮） |

**不存在用户删除接口**；账号只能修改或禁用。管理员角色、内置 `admin` 账号有专门保护规则。

### 8.2 日志

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/logs/operation` | `log:operation:list` | 操作日志分页；筛选 `page,size,keyword,module,result,startDate,endDate` |
| GET | `/logs/audit` | `log:audit:list` | 成绩审计日志分页；筛选 `page,size,keyword,action,startDate,endDate` |

日志接口仅管理员可访问；日志不返回或记录密码、JWT 等敏感值。

## 9. 健康检查与开发文档

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| GET | `/actuator/health` | 匿名 | 健康检查，Docker Compose 探针使用；默认仅暴露 status |
| GET | `/actuator/info` | 匿名 | 应用信息端点（当前无自定义 info 字段） |
| GET | `/v3/api-docs` | dev 匿名 | OpenAPI JSON；docker profile 关闭 |
| GET | `/swagger-ui.html` | dev 匿名 | Swagger UI；docker profile 关闭 |

## 10. 数据范围与越权约定

| 角色 | 成绩/统计/变更范围 | 教学班范围 |
|---|---|---|
| ADMIN | 全局；可审核、审批变更、查看日志；**不能录入/提交成绩** | 全部 |
| TEACHER | 仅 `teacher_id = 当前教师` 的教学班、名单、成绩、变更申请与统计 | 仅本人教学班；可维护/发布/关闭仅本人教学班 |
| STUDENT | 仅 `student_id = 当前学生` 且 `status = APPROVED` 的成绩、本人汇总、本人成绩单；变更列表仅本人相关 | 无权访问教学班列表/详情/名单 |

越权访问返回 403；访问不属于本人范围的资源按业务隐藏/拒绝处理。集成测试覆盖未登录 401、角色 403、教师跨教学班、学生跨成绩、管理员调用录入接口等场景。
