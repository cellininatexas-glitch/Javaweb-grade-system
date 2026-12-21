# 数据库设计说明

> 大学成绩管理系统 · MySQL 8.4.10 · 数据库 `grade_system` / 测试库 `grade_system_test`  
> 本文以 `sql/01_schema.sql` 为唯一结构来源，以 `sql/02_seed.sql` 与 `sql/03_validate.sql` 为数据与完整性依据。

## 1. 设计原则

1. **领域清晰**：权限域 6 张表、教务基础域 7 张表、教学业务域 4 张表、成绩与审计域 3 张表，共 19 张表。
2. **主键统一**：业务表均采用 `BIGINT AUTO_INCREMENT` 主键；关联表使用复合主键或唯一键防止重复关系。
3. **完整性前置**：外键、唯一键、CHECK 约束、生成列唯一索引共同兜底，不完全依赖 Java 校验。
4. **历史可追溯**：已通过成绩不物理删除；变更申请保留旧值/新值与审批人；成绩审计日志只增不删。
5. **面向查询设计**：按角色与常用筛选建立 `(teaching_class_id,status)`、`(student_id)`、`(semester_id,status)`、`(created_at)` 等索引。
6. **字符集与时区**：`InnoDB`、`utf8mb4_0900_ai_ci`、`DATETIME`，MySQL 服务与应用统一 `Asia/Shanghai`（`+08:00`）。

## 2. E-R 图

```mermaid
erDiagram
    SYS_USER ||--o{ SYS_USER_ROLE : has
    SYS_ROLE ||--o{ SYS_USER_ROLE : assigned
    SYS_ROLE ||--o{ SYS_ROLE_PERMISSION : contains
    SYS_PERMISSION ||--o{ SYS_ROLE_PERMISSION : granted
    SYS_PERMISSION ||--o{ SYS_PERMISSION : parent_of
    SYS_USER ||--o{ SYS_OPERATION_LOG : operates
    SYS_USER ||--|| STUDENT : profile
    SYS_USER ||--|| TEACHER : profile
    COLLEGE ||--o{ MAJOR : contains
    COLLEGE ||--o{ TEACHER : employs
    COLLEGE ||--o{ COURSE : offers
    MAJOR ||--o{ CLASS_INFO : contains
    CLASS_INFO ||--o{ STUDENT : enrolls
    COURSE ||--o{ TEACHING_CLASS : opens
    TEACHER ||--o{ TEACHING_CLASS : teaches
    SEMESTER ||--o{ TEACHING_CLASS : schedules
    TEACHING_CLASS ||--o{ TEACHING_CLASS_CLAZZ : sources
    CLASS_INFO ||--o{ TEACHING_CLASS_CLAZZ : supplies
    TEACHING_CLASS ||--o{ TEACHING_CLASS_STUDENT : roster
    STUDENT ||--o{ TEACHING_CLASS_STUDENT : enrolled
    TEACHING_CLASS ||--o{ SCORE : contains
    STUDENT ||--o{ SCORE : receives
    SCORE ||--o{ SCORE_CHANGE_REQUEST : changes
    TEACHING_CLASS ||--o{ SCORE_CHANGE_REQUEST : applies_to
    STUDENT ||--o{ SCORE_CHANGE_REQUEST : concerns
    SCORE ||--o{ SCORE_AUDIT_LOG : audited
    TEACHING_CLASS ||--o{ SCORE_AUDIT_LOG : records
    STUDENT ||--o{ SCORE_AUDIT_LOG : records
```

关系说明：

- `student.user_id`、`teacher.user_id` 一对一关联 `sys_user`；删除用户被外键阻止，账号只能禁用。
- 一个教学班可关联多个行政班（`teaching_class_clazz`），发布时把行政班学生写入教学班名单（`teaching_class_student`）。
- `score` 唯一键 `(teaching_class_id, student_id)` 保证同一学生在同一教学班只有一条成绩。
- `score_change_request` 通过 `score_id` 指向原成绩，`pending_score_id` 生成列唯一索引保证同一成绩至多一个 `PENDING` 申请。
- 审计日志的 `score_id/teaching_class_id/student_id` 为可空快照引用，删除业务数据时不会破坏日志；业务数据本身也禁止删除。

## 3. 表清单与数据规模

实查时间：2026-12-21；执行 `sql/01_schema.sql`、`sql/02_seed.sql` 后，`grade_system` 共 19 张表。

| 域 | 表名 | 用途 | 实际行数 |
|---|---|---|---:|
| 权限 | `sys_user` | 登录账号、类型、状态、最近登录 | 259 |
| 权限 | `sys_role` | ADMIN/TEACHER/STUDENT 角色 | 3 |
| 权限 | `sys_permission` | 37 项菜单/按钮权限 | 37 |
| 权限 | `sys_user_role` | 用户角色关系 | 259 |
| 权限 | `sys_role_permission` | 角色权限关系 | 55 |
| 权限 | `sys_operation_log` | 通用操作日志（不存密码/token） | 22 |
| 基础 | `college` | 学院 | 3 |
| 基础 | `major` | 专业（隶属学院） | 6 |
| 基础 | `class_info` | 行政班（隶属专业） | 8 |
| 基础 | `student` | 学生档案（关联用户账号） | 240 |
| 基础 | `teacher` | 教师档案（关联用户账号） | 18 |
| 基础 | `course` | 课程（学分/学时/性质/考核方式） | 20 |
| 基础 | `semester` | 学期及选课/录入业务窗口 | 3 |
| 教学 | `teaching_class` | 教学班、成绩比例、状态 | 40 |
| 教学 | `teaching_class_clazz` | 教学班—行政班关联 | 48 |
| 教学 | `teaching_class_student` | 教学班名单 | 1440 |
| 成绩 | `score` | 成绩、标记、状态、版本、审核信息 | 1428 |
| 成绩 | `score_change_request` | 已通过成绩变更申请与审批 | 5 |
| 成绩 | `score_audit_log` | 提交/审核/变更/名单审计 | 122 |

补充分布：成绩状态 `APPROVED 1260 / DRAFT 78 / REJECTED 30 / SUBMITTED 60`；标记 `NORMAL 1360 / CHEAT 20 / ABSENT 25 / DEFERRED 23`；变更申请 `APPROVED 2 / PENDING 2 / REJECTED 1`；角色权限 `ADMIN 37 / TEACHER 12 / STUDENT 6`。

## 4. 权限域表结构

### 4.1 `sys_user` 系统用户（完整字段）

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | 用户 ID |
| `username` | VARCHAR(50) | NOT NULL, UNIQUE | 登录账号 |
| `password` | VARCHAR(100) | NOT NULL | BCrypt(10) 哈希，禁止明文 |
| `real_name` | VARCHAR(50) | NOT NULL | 姓名/显示名 |
| `user_type` | VARCHAR(20) | NOT NULL, CHECK | `ADMIN` / `TEACHER` / `STUDENT` |
| `phone` | VARCHAR(20) | NULL | 联系电话 |
| `email` | VARCHAR(100) | NULL | 邮箱 |
| `status` | TINYINT | NOT NULL DEFAULT 1, CHECK(0,1) | 1 启用，0 禁用 |
| `last_login_at` | DATETIME | NULL | 最近登录时间 |
| `created_at` | DATETIME | NOT NULL DEFAULT NOW | 创建时间 |
| `updated_at` | DATETIME | NOT NULL ON UPDATE NOW | 更新时间 |

索引/约束：`uk_user_username(username)`、`idx_user_type_status(user_type,status)`、`chk_user_type`、`chk_user_status`。

### 4.2 其余权限表

| 表 | 关键字段 | 约束与说明 |
|---|---|---|
| `sys_role` | `id, code, name, description, created_at, updated_at` | `code` 唯一；固定三种角色 |
| `sys_permission` | `id, code, name, type, parent_id, path, icon, sort_no` | `code` 唯一；`type ∈ MENU/BUTTON`；`parent_id` 构成菜单树 |
| `sys_user_role` | `user_id, role_id` | 复合主键；两外键 `ON DELETE CASCADE` |
| `sys_role_permission` | `role_id, permission_id` | 复合主键；两外键 `ON DELETE CASCADE` |
| `sys_operation_log` | `id, user_id, username, module, action, method, path, result, detail, ip, duration_ms, created_at` | 无敏感字段；对 `created_at/user_id/(module,action)` 建索引；不设置外键以便匿名失败也留痕 |

## 5. 教务基础表结构

| 表 | 字段（摘要） | 关键约束 |
|---|---|---|
| `college` | `id, code, name, description, created_at, updated_at` | `code`、`name` 唯一 |
| `major` | `id, college_id, code, name, duration, created_at, updated_at` | `code` 唯一；`college_id→college`；`duration` 2–8 |
| `class_info` | `id, major_id, code, name, grade, created_at, updated_at` | `code` 唯一；`major_id→major`；`grade` 2000–2100 |
| `student` | `id, user_id, student_no, name, gender, class_id, enrollment_year, phone, email, status, created_at, updated_at` | `student_no`、`user_id` 唯一；`user_id→sys_user`、`class_id→class_info`；性别/状态 CHECK |
| `teacher` | `id, user_id, teacher_no, name, gender, college_id, title, phone, email, status, created_at, updated_at` | `teacher_no`、`user_id` 唯一；`user_id→sys_user`、`college_id→college`；性别/状态 CHECK |
| `course` | `id, code, name, college_id, credit, hours, course_type, exam_type, created_at, updated_at` | `code` 唯一；`college_id→college`；`credit` 0–20、`hours>0`；`course_type ∈ REQUIRED/ELECTIVE` |
| `semester` | `id, academic_year, term, name, start_date, end_date, select_start, select_end, entry_start, entry_end, is_current, current_flag, created_at, updated_at` | `(academic_year,term)` 唯一；`current_flag` STORED 生成列+唯一索引保证至多一个当前学期；日期/窗口先后 CHECK |

`semester.current_flag` 定义：

```sql
current_flag TINYINT GENERATED ALWAYS AS (
  CASE WHEN is_current = 1 THEN 1 ELSE NULL END
) STORED
```

## 6. 教学业务表结构

### 6.1 `teaching_class` 教学班（完整字段）

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | 教学班 ID |
| `code` | VARCHAR(40) | NOT NULL, UNIQUE | 教学班代码 |
| `course_id` | BIGINT | NOT NULL, FK→course | 课程 |
| `teacher_id` | BIGINT | NOT NULL, FK→teacher | 任课教师 |
| `semester_id` | BIGINT | NOT NULL, FK→semester | 学期 |
| `capacity` | INT | NOT NULL DEFAULT 60, CHECK>0 | 容量 |
| `usual_ratio` | DECIMAL(4,1) | NOT NULL, CHECK | 平时比例（%） |
| `midterm_ratio` | DECIMAL(4,1) | NOT NULL, CHECK | 期中比例（%），可为 0 |
| `final_ratio` | DECIMAL(4,1) | NOT NULL, CHECK | 期末比例（%） |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'DRAFT', CHECK | `DRAFT/PUBLISHED/CLOSED` |
| `created_by` | BIGINT | NULL | 创建人用户 ID |
| `created_at` / `updated_at` | DATETIME | NOT NULL | 创建/更新时间 |

约束：`chk_tc_ratio_sum` 保证三项比例合计 100，`chk_tc_ratio_range` 保证每项 0–100；外键全部 `ON DELETE RESTRICT`，避免删除被引用的课程/教师/学期。

### 6.2 `teaching_class_clazz` 与 `teaching_class_student`

- `teaching_class_clazz`：`id` PK，`teaching_class_id`、`class_id`，唯一键 `(teaching_class_id,class_id)`；关联删除随教学班 `CASCADE`，行政班 `RESTRICT`。
- `teaching_class_student`：`id` PK，`teaching_class_id`、`student_id`、`source`（`NORMAL` 按班生成 / `ADD` 补选）、`created_at`；唯一键 `(teaching_class_id,student_id)`；删除学生 `RESTRICT`，教学班删除 `CASCADE`。

## 7. 成绩与审计表结构

### 7.1 `score` 成绩（完整字段）

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | 成绩 ID |
| `teaching_class_id` | BIGINT | NOT NULL, FK→teaching_class | 教学班 |
| `student_id` | BIGINT | NOT NULL, FK→student | 学生 |
| `usual_score` | DECIMAL(5,2) | NULL, CHECK 0–100 | 平时成绩 |
| `midterm_score` | DECIMAL(5,2) | NULL, CHECK 0–100 | 期中成绩 |
| `final_score` | DECIMAL(5,2) | NULL, CHECK 0–100 | 期末成绩 |
| `total_score` | DECIMAL(5,2) | NULL, CHECK 0–100 | 总评（服务端计算，缓考为空） |
| `mark` | VARCHAR(20) | NOT NULL DEFAULT 'NORMAL', CHECK | `NORMAL/ABSENT/DEFERRED/CHEAT` |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'DRAFT', CHECK | `DRAFT/SUBMITTED/APPROVED/REJECTED` |
| `reject_reason` | VARCHAR(500) | NULL | 最近一次退回原因 |
| `version` | INT | NOT NULL DEFAULT 0, CHECK≥0 | 乐观锁版本号 |
| `submitted_at` | DATETIME | NULL | 最近提交时间 |
| `reviewed_at` | DATETIME | NULL | 最近审核时间 |
| `reviewed_by` | BIGINT | NULL | 审核人用户 ID |
| `created_by` / `updated_by` | BIGINT | NULL | 创建/更新人用户 ID |
| `created_at` / `updated_at` | DATETIME | NOT NULL | 创建/更新时间 |

索引：`uk_score_tc_student(teaching_class_id,student_id)`、`idx_score_student(student_id)`、`idx_score_tc_status(teaching_class_id,status)`、`idx_score_status(status)`。成绩无删除接口，服务层亦不提供删除方法。

### 7.2 `score_change_request` 成绩变更申请（完整字段）

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | 申请 ID |
| `score_id` | BIGINT | NOT NULL, FK→score | 原成绩 |
| `teaching_class_id` | BIGINT | NOT NULL, FK→teaching_class | 教学班（冗余便于范围查询） |
| `student_id` | BIGINT | NOT NULL, FK→student | 学生 |
| `applicant_id` | BIGINT | NOT NULL | 发起教师用户 ID |
| `applicant_name` | VARCHAR(50) | NOT NULL | 发起人姓名快照 |
| `old_usual_score` / `old_midterm_score` / `old_final_score` / `old_total_score` | DECIMAL(5,2) | NULL | 原四项成绩 |
| `old_mark` | VARCHAR(20) | NOT NULL, CHECK | 原标记 |
| `new_usual_score` / `new_midterm_score` / `new_final_score` / `new_total_score` | DECIMAL(5,2) | NULL | 新四项成绩（总评服务端计算） |
| `new_mark` | VARCHAR(20) | NOT NULL, CHECK | 新标记 |
| `reason` | VARCHAR(500) | NOT NULL | 变更理由 |
| `attachment_name` | VARCHAR(255) | NULL | 原始附件名 |
| `attachment_path` | VARCHAR(255) | NULL | 服务器随机存储名 |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'PENDING', CHECK | `PENDING/APPROVED/REJECTED` |
| `review_comment` | VARCHAR(500) | NULL | 审批意见/驳回原因 |
| `reviewer_id` | BIGINT | NULL | 审批人用户 ID |
| `reviewer_name` | VARCHAR(50) | NULL | 审批人姓名快照 |
| `reviewed_at` | DATETIME | NULL | 审批时间 |
| `created_at` / `updated_at` | DATETIME | NOT NULL | 创建/更新时间 |
| `pending_score_id` | BIGINT | GENERATED STORED, UNIQUE | `status='PENDING'` 时为 `score_id`，否则 NULL |

关键定义：

```sql
pending_score_id BIGINT GENERATED ALWAYS AS (
  CASE WHEN status = 'PENDING' THEN score_id ELSE NULL END
) STORED,
UNIQUE KEY uk_change_pending_score (pending_score_id)
```

`uk_change_pending_score` 允许多个 `NULL`，因此同一成绩可以有多条历史已审批/驳回记录，但最多只能有一条 `PENDING` 记录。

### 7.3 `score_audit_log` 成绩审计日志

字段：`id, score_id, teaching_class_id, student_id, action, before_value, after_value, reason, operator_id, operator_name, created_at`。  
`action` 记录 `SUBMIT / APPROVE / REJECT / CHANGE_APPLY / CHANGE_APPROVE / CHANGE_REJECT / ROSTER_*` 等；`before_value/after_value` 保存摘要字符串。日志只增不删、不提供修改接口。

## 8. 关键 SQL 与完整性校验

### 8.1 学生 1 统计口径验算

`sql/03_validate.sql` 对演示学生 1（褚俊杰）在 `APPROVED` 成绩上按学分加权计算，实测结果：

- 已通过课程：10 门
- 已获学分：32.50
- 加权平均分：78.57
- 平均学分绩点 GPA：2.79

### 8.2 48 项只读校验

`sql/03_validate.sql` 共 48 项检查，覆盖数量、唯一性、外键/账号关联、名单归属、成绩范围、标记与总评一致性、提交/通过必填总评、变更审批审计、学生 1 统计口径等。2026-12-21 最终重导后执行输出保存在 `docs/validation-output.txt`，汇总为：

```text
SUMMARY | 共 48 项检查，通过 48 项，失败 0 项 | FAIL = 0 | 0 | PASS
```

### 8.3 复现命令（PowerShell + 便携 MySQL）

```powershell
$mysql = '<workspace>\work\tools\mysql\mysql-8.4.10-winx64\bin\mysql.exe'
# 目标库必须先存在并选择，脚本本身不含 CREATE DATABASE/USE
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root `
  --default-character-set=utf8mb4 --database=grade_system `
  --execute="SOURCE <workspace>/outputs/grade-system/sql/01_schema.sql"
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root `
  --default-character-set=utf8mb4 --database=grade_system `
  --execute="SOURCE <workspace>/outputs/grade-system/sql/02_seed.sql"
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=Grade@2026Root `
  --default-character-set=utf8mb4 --table --database=grade_system `
  --execute="SOURCE <workspace>/outputs/grade-system/sql/03_validate.sql" |
  Set-Content -Encoding utf8 docs/validation-output.txt
```

测试库 `grade_system_test` 使用同一 `01_schema.sql` 与 `02_seed.sql` 导入；`mvn clean verify` 的集成测试连接该库，不污染演示库。
