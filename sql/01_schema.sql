-- =====================================================================
-- 大学成绩管理系统 · 数据库建表脚本（MySQL 8.4 LTS）
-- 文件：sql/01_schema.sql
-- 说明：不含 CREATE DATABASE / USE，执行前请先选择目标库（Docker 初始化时由
--       MYSQL_DATABASE 自动选中；本机执行：mysql ... grade_system < 01_schema.sql）
-- 约定：InnoDB / utf8mb4_0900_ai_ci / DATETIME；基础数据与业务数据统一 BIGINT 自增主键
-- =====================================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS score_audit_log;
DROP TABLE IF EXISTS score_change_request;
DROP TABLE IF EXISTS score;
DROP TABLE IF EXISTS teaching_class_student;
DROP TABLE IF EXISTS teaching_class_clazz;
DROP TABLE IF EXISTS teaching_class;
DROP TABLE IF EXISTS semester;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS class_info;
DROP TABLE IF EXISTS major;
DROP TABLE IF EXISTS college;
DROP TABLE IF EXISTS sys_operation_log;
DROP TABLE IF EXISTS sys_role_permission;
DROP TABLE IF EXISTS sys_user_role;
DROP TABLE IF EXISTS sys_permission;
DROP TABLE IF EXISTS sys_role;
DROP TABLE IF EXISTS sys_user;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. 权限域
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password      VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
    real_name     VARCHAR(50)  NOT NULL COMMENT '真实姓名/显示名',
    user_type     VARCHAR(20)  NOT NULL COMMENT '账号类型 ADMIN/TEACHER/STUDENT',
    phone         VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
    email         VARCHAR(100) DEFAULT NULL COMMENT '电子邮箱',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    last_login_at DATETIME     DEFAULT NULL COMMENT '最近登录时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_type_status (user_type, status),
    CONSTRAINT chk_user_type CHECK (user_type IN ('ADMIN','TEACHER','STUDENT')),
    CONSTRAINT chk_user_status CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

CREATE TABLE sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(50)  NOT NULL COMMENT '角色编码 ADMIN/TEACHER/STUDENT',
    name        VARCHAR(50)  NOT NULL COMMENT '角色名称',
    description VARCHAR(200) DEFAULT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色';

CREATE TABLE sys_permission (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    code      VARCHAR(80)  NOT NULL COMMENT '权限标识，如 student:list / score:entry',
    name      VARCHAR(50)  NOT NULL COMMENT '权限/菜单名称',
    type      VARCHAR(10)  NOT NULL COMMENT 'MENU菜单 BUTTON按钮',
    parent_id BIGINT       DEFAULT NULL COMMENT '父权限ID（树形）',
    path      VARCHAR(120) DEFAULT NULL COMMENT '前端路由路径（菜单）',
    icon      VARCHAR(50)  DEFAULT NULL COMMENT '菜单图标名',
    sort_no   INT          NOT NULL DEFAULT 0 COMMENT '排序号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (code),
    KEY idx_perm_parent (parent_id),
    CONSTRAINT chk_perm_type CHECK (type IN ('MENU','BUTTON'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限/菜单';

CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    KEY idx_ur_role (role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role (id) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户-角色';

CREATE TABLE sys_role_permission (
    role_id       BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    KEY idx_rp_perm (permission_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES sys_role (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_rp_perm FOREIGN KEY (permission_id) REFERENCES sys_permission (id) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-权限';

CREATE TABLE sys_operation_log (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    user_id     BIGINT        DEFAULT NULL COMMENT '操作人ID（匿名登录失败时为空）',
    username    VARCHAR(50)   DEFAULT NULL COMMENT '操作账号快照',
    module      VARCHAR(50)   NOT NULL COMMENT '模块',
    action      VARCHAR(80)   NOT NULL COMMENT '动作',
    method      VARCHAR(10)   DEFAULT NULL COMMENT 'HTTP 方法',
    path        VARCHAR(200)  DEFAULT NULL COMMENT '请求路径（不含查询串中的敏感值）',
    result      VARCHAR(10)   NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAIL',
    detail      VARCHAR(500)  DEFAULT NULL COMMENT '摘要，禁止写入密码/token',
    ip          VARCHAR(64)   DEFAULT NULL,
    duration_ms INT           DEFAULT NULL COMMENT '耗时毫秒',
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_oplog_created (created_at),
    KEY idx_oplog_user (user_id),
    KEY idx_oplog_module (module, action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统操作日志（不存敏感数据）';

-- ---------------------------------------------------------------------
-- 2. 组织与基础数据域
-- ---------------------------------------------------------------------
CREATE TABLE college (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(20)  NOT NULL COMMENT '学院代码',
    name        VARCHAR(100) NOT NULL COMMENT '学院名称',
    description VARCHAR(255) DEFAULT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_college_code (code),
    UNIQUE KEY uk_college_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院';

CREATE TABLE major (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    college_id BIGINT       NOT NULL COMMENT '所属学院',
    code       VARCHAR(20)  NOT NULL COMMENT '专业代码',
    name       VARCHAR(100) NOT NULL COMMENT '专业名称',
    duration   INT          NOT NULL DEFAULT 4 COMMENT '学制（年）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_major_code (code),
    KEY idx_major_college (college_id),
    CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES college (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_major_duration CHECK (duration BETWEEN 2 AND 8)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业';

CREATE TABLE class_info (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    major_id   BIGINT       NOT NULL COMMENT '所属专业',
    code       VARCHAR(30)  NOT NULL COMMENT '行政班代码',
    name       VARCHAR(100) NOT NULL COMMENT '行政班名称',
    grade      INT          NOT NULL COMMENT '年级（入学年份）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_class_code (code),
    KEY idx_class_major (major_id),
    KEY idx_class_grade (grade),
    CONSTRAINT fk_class_major FOREIGN KEY (major_id) REFERENCES major (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_class_grade CHECK (grade BETWEEN 2000 AND 2100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='行政班';

CREATE TABLE student (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL COMMENT '关联登录账号',
    student_no    VARCHAR(30)  NOT NULL COMMENT '学号（虚构）',
    name          VARCHAR(50)  NOT NULL COMMENT '姓名（虚构）',
    gender        VARCHAR(10)  NOT NULL DEFAULT '男' COMMENT '性别',
    class_id      BIGINT       NOT NULL COMMENT '行政班',
    enrollment_year INT        NOT NULL COMMENT '入学年份',
    phone         VARCHAR(20)  DEFAULT NULL,
    email         VARCHAR(100) DEFAULT NULL,
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1在读 0停用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no (student_no),
    UNIQUE KEY uk_student_user (user_id),
    KEY idx_student_class (class_id),
    KEY idx_student_status (status),
    CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_info (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_student_gender CHECK (gender IN ('男','女')),
    CONSTRAINT chk_student_status CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生';

CREATE TABLE teacher (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL COMMENT '关联登录账号',
    teacher_no VARCHAR(30)  NOT NULL COMMENT '工号（虚构）',
    name       VARCHAR(50)  NOT NULL COMMENT '姓名（虚构）',
    gender     VARCHAR(10)  NOT NULL DEFAULT '男',
    college_id BIGINT       NOT NULL COMMENT '所属学院',
    title      VARCHAR(30)  NOT NULL DEFAULT '讲师' COMMENT '职称',
    phone      VARCHAR(20)  DEFAULT NULL,
    email      VARCHAR(100) DEFAULT NULL,
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '1在职 0停用',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_no (teacher_no),
    UNIQUE KEY uk_teacher_user (user_id),
    KEY idx_teacher_college (college_id),
    KEY idx_teacher_status (status),
    CONSTRAINT fk_teacher_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_teacher_college FOREIGN KEY (college_id) REFERENCES college (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_teacher_gender CHECK (gender IN ('男','女')),
    CONSTRAINT chk_teacher_status CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教师';

CREATE TABLE course (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(30)  NOT NULL COMMENT '课程代码',
    name        VARCHAR(100) NOT NULL COMMENT '课程名称',
    college_id  BIGINT       NOT NULL COMMENT '开课学院',
    credit      DECIMAL(3,1) NOT NULL COMMENT '学分（>0）',
    hours       INT          NOT NULL COMMENT '学时',
    course_type VARCHAR(20)  NOT NULL COMMENT 'REQUIRED必修 ELECTIVE选修',
    exam_type   VARCHAR(20)  NOT NULL DEFAULT 'CLOSED_BOOK' COMMENT 'CLOSED_BOOK闭卷 OPEN_BOOK开卷 EXAM_REFORM考核改革',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_code (code),
    KEY idx_course_college (college_id),
    CONSTRAINT fk_course_college FOREIGN KEY (college_id) REFERENCES college (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_course_credit CHECK (credit > 0 AND credit <= 20),
    CONSTRAINT chk_course_hours CHECK (hours > 0),
    CONSTRAINT chk_course_type CHECK (course_type IN ('REQUIRED','ELECTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程';

CREATE TABLE semester (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    academic_year VARCHAR(20) NOT NULL COMMENT '学年，如 2026-2027',
    term         TINYINT      NOT NULL COMMENT '学期 1/2',
    name         VARCHAR(50)  NOT NULL COMMENT '学期名称',
    start_date   DATE         NOT NULL,
    end_date     DATE         NOT NULL,
    select_start DATETIME     NOT NULL COMMENT '选课/退选窗口开始',
    select_end   DATETIME     NOT NULL COMMENT '选课/退选窗口结束',
    entry_start  DATETIME     NOT NULL COMMENT '成绩录入窗口开始',
    entry_end    DATETIME     NOT NULL COMMENT '成绩录入窗口结束',
    is_current   TINYINT      NOT NULL DEFAULT 0 COMMENT '1当前学期 0否（全库至多一个1）',
    current_flag TINYINT GENERATED ALWAYS AS (CASE WHEN is_current = 1 THEN 1 ELSE NULL END) STORED COMMENT '用于唯一约束：全库至多一个当前学期',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_semester_year_term (academic_year, term),
    UNIQUE KEY uk_semester_current (current_flag),
    CONSTRAINT chk_semester_term CHECK (term IN (1,2)),
    CONSTRAINT chk_semester_dates CHECK (end_date > start_date),
    CONSTRAINT chk_semester_select_window CHECK (select_end > select_start),
    CONSTRAINT chk_semester_entry_window CHECK (entry_end > entry_start),
    CONSTRAINT chk_semester_current CHECK (is_current IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期与业务窗口';

-- ---------------------------------------------------------------------
-- 3. 教学班与名单
-- ---------------------------------------------------------------------
CREATE TABLE teaching_class (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    code          VARCHAR(40)  NOT NULL COMMENT '教学班代码',
    course_id     BIGINT       NOT NULL,
    teacher_id    BIGINT       NOT NULL,
    semester_id   BIGINT       NOT NULL,
    capacity      INT          NOT NULL DEFAULT 60 COMMENT '容量',
    usual_ratio   DECIMAL(4,1) NOT NULL COMMENT '平时成绩占比（%）',
    midterm_ratio DECIMAL(4,1) NOT NULL COMMENT '期中成绩占比（%，允许为0）',
    final_ratio   DECIMAL(4,1) NOT NULL COMMENT '期末成绩占比（%）',
    status        VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/CLOSED',
    created_by    BIGINT       DEFAULT NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tc_code (code),
    KEY idx_tc_semester (semester_id, status),
    KEY idx_tc_teacher (teacher_id),
    KEY idx_tc_course (course_id),
    CONSTRAINT fk_tc_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tc_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tc_semester FOREIGN KEY (semester_id) REFERENCES semester (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_tc_ratio_sum CHECK (usual_ratio + midterm_ratio + final_ratio = 100),
    CONSTRAINT chk_tc_ratio_range CHECK (usual_ratio >= 0 AND usual_ratio <= 100 AND midterm_ratio >= 0 AND midterm_ratio <= 100 AND final_ratio >= 0 AND final_ratio <= 100),
    CONSTRAINT chk_tc_capacity CHECK (capacity > 0),
    CONSTRAINT chk_tc_status CHECK (status IN ('DRAFT','PUBLISHED','CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教学班';

CREATE TABLE teaching_class_clazz (
    id                BIGINT NOT NULL AUTO_INCREMENT,
    teaching_class_id BIGINT NOT NULL,
    class_id          BIGINT NOT NULL COMMENT '关联行政班（名单来源）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tcc (teaching_class_id, class_id),
    KEY idx_tcc_class (class_id),
    CONSTRAINT fk_tcc_tc FOREIGN KEY (teaching_class_id) REFERENCES teaching_class (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_tcc_class FOREIGN KEY (class_id) REFERENCES class_info (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教学班-行政班关联';

CREATE TABLE teaching_class_student (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    teaching_class_id BIGINT      NOT NULL,
    student_id        BIGINT      NOT NULL,
    source            VARCHAR(10) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL按班生成 ADD补选',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tcs (teaching_class_id, student_id),
    KEY idx_tcs_student (student_id),
    CONSTRAINT fk_tcs_tc FOREIGN KEY (teaching_class_id) REFERENCES teaching_class (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_tcs_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_tcs_source CHECK (source IN ('NORMAL','ADD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教学班名单';

-- ---------------------------------------------------------------------
-- 4. 成绩域
-- ---------------------------------------------------------------------
CREATE TABLE score (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    teaching_class_id BIGINT       NOT NULL,
    student_id        BIGINT       NOT NULL,
    usual_score       DECIMAL(5,2) DEFAULT NULL COMMENT '平时成绩 0-100',
    midterm_score     DECIMAL(5,2) DEFAULT NULL COMMENT '期中成绩 0-100',
    final_score       DECIMAL(5,2) DEFAULT NULL COMMENT '期末成绩 0-100',
    total_score       DECIMAL(5,2) DEFAULT NULL COMMENT '总评（服务端计算；缓考为空）',
    mark              VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL正常 ABSENT缺考 DEFERRED缓考 CHEAT作弊',
    status            VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT草稿 SUBMITTED待审核 APPROVED已通过 REJECTED已退回',
    reject_reason     VARCHAR(500) DEFAULT NULL COMMENT '最近一次退回原因',
    version           INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    submitted_at      DATETIME     DEFAULT NULL,
    reviewed_at       DATETIME     DEFAULT NULL,
    reviewed_by       BIGINT       DEFAULT NULL,
    created_by        BIGINT       DEFAULT NULL,
    updated_by        BIGINT       DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_score_tc_student (teaching_class_id, student_id),
    KEY idx_score_student (student_id),
    KEY idx_score_tc_status (teaching_class_id, status),
    KEY idx_score_status (status),
    CONSTRAINT fk_score_tc FOREIGN KEY (teaching_class_id) REFERENCES teaching_class (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_score_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_score_usual CHECK (usual_score IS NULL OR (usual_score >= 0 AND usual_score <= 100)),
    CONSTRAINT chk_score_midterm CHECK (midterm_score IS NULL OR (midterm_score >= 0 AND midterm_score <= 100)),
    CONSTRAINT chk_score_final CHECK (final_score IS NULL OR (final_score >= 0 AND final_score <= 100)),
    CONSTRAINT chk_score_total CHECK (total_score IS NULL OR (total_score >= 0 AND total_score <= 100)),
    CONSTRAINT chk_score_mark CHECK (mark IN ('NORMAL','ABSENT','DEFERRED','CHEAT')),
    CONSTRAINT chk_score_status CHECK (status IN ('DRAFT','SUBMITTED','APPROVED','REJECTED')),
    CONSTRAINT chk_score_version CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成绩（禁止删除）';

CREATE TABLE score_change_request (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    score_id          BIGINT       NOT NULL,
    teaching_class_id BIGINT       NOT NULL,
    student_id        BIGINT       NOT NULL,
    applicant_id      BIGINT       NOT NULL COMMENT '发起教师用户ID',
    applicant_name    VARCHAR(50)  NOT NULL,
    old_usual_score   DECIMAL(5,2) DEFAULT NULL,
    old_midterm_score DECIMAL(5,2) DEFAULT NULL,
    old_final_score   DECIMAL(5,2) DEFAULT NULL,
    old_total_score   DECIMAL(5,2) DEFAULT NULL,
    old_mark          VARCHAR(20)  NOT NULL,
    new_usual_score   DECIMAL(5,2) DEFAULT NULL,
    new_midterm_score DECIMAL(5,2) DEFAULT NULL,
    new_final_score   DECIMAL(5,2) DEFAULT NULL,
    new_total_score   DECIMAL(5,2) DEFAULT NULL,
    new_mark          VARCHAR(20)  NOT NULL,
    reason            VARCHAR(500) NOT NULL,
    attachment_name   VARCHAR(255) DEFAULT NULL COMMENT '原始附件文件名',
    attachment_path   VARCHAR(255) DEFAULT NULL COMMENT '服务器随机存储文件名',
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    review_comment    VARCHAR(500) DEFAULT NULL,
    reviewer_id       BIGINT       DEFAULT NULL,
    reviewer_name     VARCHAR(50)  DEFAULT NULL,
    reviewed_at       DATETIME     DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    pending_score_id  BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN score_id ELSE NULL END) STORED COMMENT '同一成绩至多一个待审批申请',
    PRIMARY KEY (id),
    UNIQUE KEY uk_change_pending_score (pending_score_id),
    KEY idx_change_score (score_id),
    KEY idx_change_tc (teaching_class_id),
    KEY idx_change_status (status),
    KEY idx_change_applicant (applicant_id),
    CONSTRAINT fk_change_score FOREIGN KEY (score_id) REFERENCES score (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_change_tc FOREIGN KEY (teaching_class_id) REFERENCES teaching_class (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_change_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_change_status CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    CONSTRAINT chk_change_old_mark CHECK (old_mark IN ('NORMAL','ABSENT','DEFERRED','CHEAT')),
    CONSTRAINT chk_change_new_mark CHECK (new_mark IN ('NORMAL','ABSENT','DEFERRED','CHEAT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成绩变更申请';

CREATE TABLE score_audit_log (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    score_id          BIGINT       DEFAULT NULL COMMENT '单条成绩相关时记录',
    teaching_class_id BIGINT       DEFAULT NULL,
    student_id        BIGINT       DEFAULT NULL,
    action            VARCHAR(40)  NOT NULL COMMENT 'SUBMIT/APPROVE/REJECT/CHANGE_APPLY/CHANGE_APPROVE/CHANGE_REJECT/ROSTER_*',
    before_value      VARCHAR(255) DEFAULT NULL COMMENT '变更前摘要',
    after_value       VARCHAR(255) DEFAULT NULL COMMENT '变更后摘要',
    reason            VARCHAR(500) DEFAULT NULL,
    operator_id       BIGINT       DEFAULT NULL,
    operator_name     VARCHAR(50)  DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_score (score_id),
    KEY idx_audit_tc (teaching_class_id),
    KEY idx_audit_action (action),
    KEY idx_audit_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成绩审计日志（只增不删）';