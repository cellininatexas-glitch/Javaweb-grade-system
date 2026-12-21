# -*- coding: utf-8 -*-
"""《大学成绩管理系统》可复现测试数据生成器（Python 3.10+，无第三方依赖）。"""
from pathlib import Path
from decimal import Decimal, ROUND_HALF_UP
from datetime import datetime, timedelta
import random

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "02_seed.sql"
R = random.Random(20261221)
NOW = datetime(2026, 12, 21, 9, 30, 0)
ADMIN_HASH = '$2a$10$2zBNE4VrYOEUmUsYRxTSyO2DbM.qDnd2e2H7z7O2I4blMVPTYjXZm'
TEACHER_HASH = '$2a$10$dPJVwlqz7FGIJZaeIYiIdendeBH4UjXOhnC4KojWIK0nsKm3c0sV2'
STUDENT_HASH = '$2a$10$cSWY028mPakpfSyO71kr0.Ez6e0T3c5wBcLTtiVExS.yf/XHu1/XC'
lines = []
row_counts = {}

def q(v):
    if v is None: return 'NULL'
    return "'" + str(v).replace('\\', '\\\\').replace("'", "''") + "'"

def dt(v):
    if v is None: return 'NULL'
    if isinstance(v, datetime): return q(v.strftime('%Y-%m-%d %H:%M:%S'))
    return q(v)

def ins(table, cols, vals):
    lines.append(f"INSERT INTO {table} ({', '.join(cols)}) VALUES ({', '.join(vals)});")
    row_counts[table] = row_counts.get(table, 0) + 1

def batch(table, cols, rows, chunk=100):
    for i in range(0, len(rows), chunk):
        body = ',\n'.join('  (' + ', '.join(r) + ')' for r in rows[i:i+chunk])
        lines.append(f"INSERT INTO {table} ({', '.join(cols)}) VALUES\n{body};")
        row_counts[table] = row_counts.get(table, 0) + len(rows[i:i+chunk])

def total_of(usual, midterm, final, ratios, mark='NORMAL'):
    if mark in ('ABSENT', 'CHEAT'): return Decimal('0.00')
    if mark == 'DEFERRED': return None
    u, m, f = ratios
    s = (Decimal(str(usual or 0))*Decimal(str(u)) + Decimal(str(midterm or 0))*Decimal(str(m)) + Decimal(str(final or 0))*Decimal(str(f))) / Decimal('100')
    return s.quantize(Decimal('0.01'), rounding=ROUND_HALF_UP)

def num2(v): return 'NULL' if v is None else str(Decimal(str(v)).quantize(Decimal('0.01')))

# 文件头
lines.extend(['-- =====================================================================', '-- 大学成绩管理系统 · 确定性测试数据（由 sql/tools/gen_seed.py 生成）',
              '-- 约定：人员、学号、工号、手机号、邮箱均为虚构；历史学期含完整审批数据。', '-- 执行顺序：01_schema.sql -> 02_seed.sql -> 03_validate.sql', '-- =====================================================================',
              'SET NAMES utf8mb4;', 'SET FOREIGN_KEY_CHECKS = 0;', 'START TRANSACTION;', ''])
for t in ['score_audit_log','score_change_request','score','teaching_class_student','teaching_class_clazz','teaching_class','semester','course','teacher','student','class_info','major','college','sys_operation_log','sys_role_permission','sys_user_role','sys_permission','sys_role','sys_user']:
    lines.append(f'DELETE FROM {t};')
lines.extend(['SET FOREIGN_KEY_CHECKS = 1;', ''])

# 角色、权限、用户
roles = [(1,'ADMIN','系统管理员','教务管理全量权限'),(2,'TEACHER','教师','本人教学班与成绩业务'),(3,'STUDENT','学生','本人成绩查询与导出')]
for r in roles: ins('sys_role',['id','code','name','description'],[str(r[0]),q(r[1]),q(r[2]),q(r[3])])

menus = [
 (1,'dashboard:view','工作台','MENU',None,'/dashboard','DataBoard',10),
 (2,'system:user:list','用户管理','MENU',None,'/system/users','User',20),
 (3,'system:role:list','角色管理','MENU',None,'/system/roles','UserFilled',30),
 (4,'base:college:list','学院管理','MENU',None,'/base/colleges','School',40),
 (5,'base:major:list','专业管理','MENU',None,'/base/majors','Collection',50),
 (6,'base:class:list','班级管理','MENU',None,'/base/classes','OfficeBuilding',60),
 (7,'base:student:list','学生管理','MENU',None,'/base/students','Avatar',70),
 (8,'base:teacher:list','教师管理','MENU',None,'/base/teachers','Postcard',80),
 (9,'base:course:list','课程管理','MENU',None,'/base/courses','Reading',90),
 (10,'base:semester:list','学期管理','MENU',None,'/base/semesters','Calendar',100),
 (11,'teaching:class:list','教学班管理','MENU',None,'/teaching/classes','Grid',110),
 (12,'score:entry','成绩录入','MENU',None,'/teaching/entry','EditPen',120),
 (13,'score:review','成绩审核','MENU',None,'/teaching/review','Finished',130),
 (14,'score:query','成绩查询','MENU',None,'/scores','Search',140),
 (15,'statistics:view','统计分析','MENU',None,'/statistics','TrendCharts',150),
 (16,'score:change:list','成绩变更','MENU',None,'/change-requests','Refresh',160),
 (17,'log:operation:list','操作日志','MENU',None,'/logs/operation','Document',170),
 (18,'log:audit:list','成绩审计','MENU',None,'/logs/audit','Tickets',180),
 (19,'profile:view','个人中心','MENU',None,'/profile','Setting',190),
]
buttons = []
def addbtn(i, code, name, parent): buttons.append((i,code,name,'BUTTON',parent,None,None,0))
addbtn(101,'system:user:manage','用户新增修改与重置密码',2); addbtn(102,'system:role:manage','角色授权管理',3)
for i, code, name in [(111,'base:college:manage','学院维护'),(112,'base:major:manage','专业维护'),(113,'base:class:manage','班级维护'),(114,'base:student:manage','学生维护'),(115,'base:teacher:manage','教师维护'),(116,'base:course:manage','课程维护'),(117,'base:semester:manage','学期与窗口维护')]:
    addbtn(i, code, name, {111:4,112:5,113:6,114:7,115:8,116:9,117:10}[i])
for b in [(121,'teaching:class:manage','教学班维护与名单',11),(122,'score:save','成绩暂存',12),(123,'score:submit','成绩提交',12),(124,'score:review:action','审核通过或退回',13),(125,'score:export','成绩导出',14),(126,'statistics:export','统计导出',15),(127,'score:change:apply','发起变更申请',16),(128,'score:change:review','审批变更申请',16),(129,'profile:password','修改密码',19)]: addbtn(*b)
perms = menus + buttons
batch('sys_permission',['id','code','name','type','parent_id','path','icon','sort_no'],[[str(p[0]),q(p[1]),q(p[2]),q(p[3]),'NULL' if p[4] is None else str(p[4]),q(p[5]),q(p[6]),str(p[7])] for p in perms])
admin_perms = [p[0] for p in perms]
teacher_ids = [1,11,12,14,15,16,19,122,123,125,127,129]
student_ids = [1,14,15,19,125,129]
for rid, ids in [(1,admin_perms),(2,teacher_ids),(3,student_ids)]:
    for pid in ids: ins('sys_role_permission',['role_id','permission_id'],[str(rid),str(pid)])

# 账号：管理员1 + 教师18 + 学生240；user_id 约定 admin=1, teacher_i=i+1, student_i=19+i
users = [(1,'admin',ADMIN_HASH,'系统管理员','ADMIN','13800000001','admin@grade.example')]
for i in range(1,19): users.append((i+1,f'teacher{i}',TEACHER_HASH,f'教师{i:02d}','TEACHER',f'1390000{i:04d}',f'teacher{i}@grade.example'))
# 中文虚构姓名池（与序号确定性映射）
surnames = list('赵钱孙李周吴郑王冯陈褚卫蒋沈韩杨朱秦尤许何吕施张孔曹严华金魏陶姜')
given = ['明远','思涵','雨桐','子轩','梓萱','浩然','欣怡','宇航','诗琪','嘉豪','若溪','俊杰','语嫣','博文','可馨','天佑','梦瑶','志远','静怡','文博','雅琪','晨阳','佳宁','一鸣','晓彤','致远','书瑶','景行','安然','星河']
def person_name(idx):
    return surnames[(idx*7+3)%len(surnames)] + given[(idx*11+idx//len(given))%len(given)]
for i in range(1,241):
    name = person_name(i)
    users.append((19+i,f'student{i}',STUDENT_HASH,name,'STUDENT',f'1370000{i:04d}',f'student{i}@grade.example'))
for u in users:
    ins('sys_user',['id','username','password','real_name','user_type','phone','email','status'], [str(u[0]),q(u[1]),q(u[2]),q(u[3]),q(u[4]),q(u[5]),q(u[6]),'1'])
    role_id = {'ADMIN':1,'TEACHER':2,'STUDENT':3}[u[4]]
    ins('sys_user_role',['user_id','role_id'],[str(u[0]),str(role_id)])

# 学院、专业、行政班
colleges = [(1,'C01','计算机与人工智能学院','覆盖计算机科学、人工智能方向'),(2,'C02','软件与数据科学学院','覆盖软件工程、数据科学方向'),(3,'C03','信息与通信工程学院','覆盖电子信息、通信工程方向')]
for c in colleges: ins('college',['id','code','name','description'],[str(c[0]),q(c[1]),q(c[2]),q(c[3])])
majors = [(1,2,'080902','软件工程',4),(2,1,'080901','计算机科学与技术',4),(3,1,'080717T','人工智能',4),(4,2,'080910T','数据科学与大数据技术',4),(5,3,'080701','电子信息工程',4),(6,3,'080703','通信工程',4)]
for m in majors: ins('major',['id','college_id','code','name','duration'],[str(m[0]),str(m[1]),q(m[2]),q(m[3]),str(m[4])])
classes = [(1,1,'SE2301','软件工程2301班',2023),(2,1,'SE2401','软件工程2401班',2024),(3,2,'CS2301','计算机科学与技术2301班',2023),(4,2,'CS2201','计算机科学与技术2201班',2022),(5,3,'AI2301','人工智能2301班',2023),(6,4,'BD2401','数据科学与大数据技术2401班',2024),(7,5,'EE2301','电子信息工程2301班',2023),(8,6,'TE2401','通信工程2401班',2024)]
for c in classes: ins('class_info',['id','major_id','code','name','grade'],[str(c[0]),str(c[1]),q(c[2]),q(c[3]),str(c[4])])
# 学生、教师档案
teachers = []
teacher_names = ['陈志远','周敏','吴建国','郑晓燕','冯立新','褚文静','卫东升','蒋雨晴','沈国华','韩梅','杨振宇','朱慧敏','秦海峰','尤佳宁','许明哲','何晓峰','吕嘉诚','施若兰']
college_for_teacher = [2]*8 + [1]*6 + [3]*4
titles = ['副教授','讲师','教授','讲师','副教授','讲师','教授','讲师','副教授','讲师','教授','副教授','讲师','讲师','副教授','教授','讲师','助教']
for i in range(1,19):
    n = teacher_names[i-1]; users[1+i] # 校验账号已存在
    teachers.append((i,1+i,f'T2026{i:03d}',n,('男' if i%2 else '女'),college_for_teacher[i-1],titles[i-1],f'1390000{i:04d}',f'teacher{i}@grade.example'))
    ins('teacher',['id','user_id','teacher_no','name','gender','college_id','title','phone','email','status'], [str(i),str(1+i),q(teachers[-1][2]),q(n),q(teachers[-1][4]),str(college_for_teacher[i-1]),q(titles[i-1]),q(f'1390000{i:04d}'),q(f'teacher{i}@grade.example'),'1'])
# 修正教师姓名与 sys_user 保持一致
for i,t in enumerate(teachers,1):
    lines.append(f"UPDATE sys_user SET real_name={q(t[3])} WHERE id={t[1]};")

students = []
student_uid_by_id = {}
for idx in range(1,241):
    class_id = (idx-1)//30 + 1
    seq = (idx-1)%30 + 1
    cl = classes[class_id-1]; major = majors[cl[1]-1]
    no = f"{cl[4]}{major[0]:02d}{class_id:02d}{seq:02d}"
    # 学号各段：年级 + 专业序号 + 行政班序号 + 班内序号（全为虚构）
    name = users[19+idx-1][3]
    gender = '男' if idx%2 else '女'
    student_uid_by_id[idx] = 19+idx
    students.append((idx,19+idx,no,name,gender,class_id,cl[4],f'1370000{idx:04d}',f'student{idx}@grade.example'))
    ins('student',['id','user_id','student_no','name','gender','class_id','enrollment_year','phone','email','status'],[str(idx),str(19+idx),q(no),q(name),q(gender),str(class_id),str(cl[4]),q(f'1370000{idx:04d}'),q(f'student{idx}@grade.example'),'1'])

# 课程
courses = [
 (1,'CS101','程序设计基础',1,'4.0',64,'REQUIRED','CLOSED_BOOK'),(2,'CS102','数据结构',1,'4.0',64,'REQUIRED','CLOSED_BOOK'),
 (3,'CS201','计算机组成原理',1,'3.5',56,'REQUIRED','CLOSED_BOOK'),(4,'CS202','操作系统',1,'4.0',64,'REQUIRED','CLOSED_BOOK'),
 (5,'CS203','计算机网络',1,'3.5',56,'REQUIRED','CLOSED_BOOK'),(6,'CS301','数据库系统原理',1,'3.5',56,'REQUIRED','EXAM_REFORM'),
 (7,'AI101','人工智能导论',1,'2.0',32,'ELECTIVE','OPEN_BOOK'),(8,'SE101','软件工程导论',2,'3.0',48,'REQUIRED','CLOSED_BOOK'),
 (9,'SE102','Java Web 应用开发',2,'4.0',64,'REQUIRED','EXAM_REFORM'),(10,'SE201','软件测试技术',2,'3.0',48,'REQUIRED','OPEN_BOOK'),
 (11,'SE202','软件需求工程',2,'2.0',32,'ELECTIVE','EXAM_REFORM'),(12,'DS101','大数据技术基础',2,'3.5',56,'REQUIRED','CLOSED_BOOK'),
 (13,'DS201','数据可视化',2,'2.0',32,'ELECTIVE','OPEN_BOOK'),(14,'DS202','机器学习基础',2,'3.0',48,'ELECTIVE','CLOSED_BOOK'),
 (15,'EE101','电路分析基础',3,'4.0',64,'REQUIRED','CLOSED_BOOK'),(16,'EE201','信号与系统',3,'4.0',64,'REQUIRED','CLOSED_BOOK'),
 (17,'EE202','数字电子技术',3,'3.5',56,'REQUIRED','CLOSED_BOOK'),(18,'TE101','通信原理',3,'4.0',64,'REQUIRED','CLOSED_BOOK'),
 (19,'TE201','嵌入式系统设计',3,'3.0',48,'ELECTIVE','EXAM_REFORM'),(20,'GE101','工程伦理与职业素养',3,'1.5',24,'ELECTIVE','OPEN_BOOK')]
for c in courses: ins('course',['id','code','name','college_id','credit','hours','course_type','exam_type'],[str(c[0]),q(c[1]),q(c[2]),str(c[3]),q(c[4]),str(c[5]),q(c[6]),q(c[7])])

semesters = [
 (1,'2025-2026',1,'2025-2026学年第一学期','2025-09-01','2026-01-18','2025-08-25 08:00:00','2025-09-07 23:59:00','2025-12-22 08:00:00','2026-01-11 23:59:00',0),
 (2,'2025-2026',2,'2025-2026学年第二学期','2026-02-23','2026-07-05','2026-02-16 08:00:00','2026-03-01 23:59:00','2026-06-15 08:00:00','2026-07-05 23:59:00',0),
 (3,'2026-2027',1,'2026-2027学年第一学期','2026-08-31','2027-01-17','2026-08-24 08:00:00','2026-09-06 23:59:00','2026-12-15 08:00:00','2026-12-31 23:59:00',1)]
for s in semesters: ins('semester',['id','academic_year','term','name','start_date','end_date','select_start','select_end','entry_start','entry_end','is_current'],[str(s[0]),q(s[1]),str(s[2]),q(s[3]),q(s[4]),q(s[5]),q(s[6]),q(s[7]),q(s[8]),q(s[9]),str(s[10])])

# 教学班规格
tc_specs = [
 # id, semester, course, teacher, class_ids, status
 (1,1,8,1,[1,2],'APPROVED'),(2,1,1,10,[2,6],'APPROVED'),(3,1,2,9,[1],'APPROVED'),(4,1,10,2,[1],'APPROVED'),(5,1,12,5,[1],'APPROVED'),(6,1,3,11,[3],'APPROVED'),(7,1,4,12,[4],'APPROVED'),(8,1,5,13,[3,4],'APPROVED'),(9,1,7,14,[5],'APPROVED'),(10,1,13,6,[6],'APPROVED'),(11,1,15,15,[7],'APPROVED'),(12,1,16,16,[7],'APPROVED'),(13,1,18,17,[8],'APPROVED'),(14,1,20,18,[5,8],'APPROVED'),
 (15,2,9,1,[1],'APPROVED'),(16,2,11,2,[1,2],'APPROVED'),(17,2,14,7,[1],'APPROVED'),(18,2,6,11,[1,3],'APPROVED'),(19,2,2,9,[2],'APPROVED'),(20,2,8,3,[6],'APPROVED'),(21,2,12,5,[6],'APPROVED'),(22,2,4,12,[3],'APPROVED'),(23,2,5,13,[3],'APPROVED'),(24,2,1,10,[5],'APPROVED'),(25,2,7,14,[5],'APPROVED'),(26,2,17,16,[7],'APPROVED'),(27,2,19,17,[7],'APPROVED'),(28,2,15,15,[8],'APPROVED'),
 (29,3,9,1,[1,2],'DRAFT'),(30,3,10,1,[1],'REJECTED'),(31,3,14,7,[1,6],'APPROVED'),(32,3,6,11,[1],'APPROVED'),(33,3,5,13,[3],'SUBMITTED'),(34,3,4,12,[3],'APPROVED'),(35,3,13,6,[6],'APPROVED'),(36,3,12,5,[6],'DRAFT'),(37,3,7,14,[5],'APPROVED'),(38,3,3,11,[5],'SUBMITTED'),(39,3,17,16,[7],'APPROVED'),(40,3,18,17,[8],'APPROVED')]
ratios_cycle = [(30,20,50),(30,0,70),(20,20,60),(40,10,50),(20,30,50),(25,25,50)]
tc_by_id = {}; roster_by_tc = {}; tc_ratios = {}
for i,(tc_id,sem,cid,tid,class_ids,score_status) in enumerate(tc_specs,1):
    course = courses[cid-1]; semrow = semesters[sem-1]
    ay, term = semrow[1], semrow[2]
    code = f"{ay.replace('-', '')}-{term}-{course[1]}-{i:02d}"
    ratios = ratios_cycle[(i-1)%len(ratios_cycle)]; tc_ratios[tc_id]=ratios
    roster = [sid for sid in range(1,241) if (sid-1)//30+1 in class_ids]
    roster_by_tc[tc_id]=roster
    # 当前学期开课时间设为 2026-09-01，历史学期按各自学期开始日期
    created = {'1': '2025-09-10 10:00:00','2':'2026-03-02 10:00:00','3':'2026-09-07 10:00:00'}[str(sem)]
    ins('teaching_class',['id','code','course_id','teacher_id','semester_id','capacity','usual_ratio','midterm_ratio','final_ratio','status','created_by','created_at','updated_at'],[str(tc_id),q(code),str(cid),str(tid),str(sem),str(max(60,len(roster))),str(ratios[0]),str(ratios[1]),str(ratios[2]),q('PUBLISHED'),'1',q(created),q(created)])
    tc_by_id[tc_id] = dict(id=tc_id, code=code, course_id=cid, teacher_id=tid, semester_id=sem, ratios=ratios, score_status=score_status, roster=roster)
    for c in class_ids:
        ins('teaching_class_clazz',['teaching_class_id','class_id'],[str(tc_id),str(c)])
    for sid in roster:
        ins('teaching_class_student',['teaching_class_id','student_id','source','created_at'],[str(tc_id),str(sid),q('NORMAL'),q(created)])
# 成绩生成：固定随机种子；将状态与时间线写入，保证“退回→重提→通过”等演示场景
score_rows = []          # 供业务变更使用
score_id = 0
score_audits = []
def add_audit(score_id_, tc_id, student_id, action, before=None, after=None, reason=None, operator_id=None, operator_name=None, created=None):
    score_audits.append((score_id_,tc_id,student_id,action,before,after,reason,operator_id,operator_name,created))

def audit_text(usual, mid, final, total, mark):
    return f"平时={usual if usual is not None else '-'};期中={mid if mid is not None else '-'};期末={final if final is not None else '-'};总评={total if total is not None else '-'};标记={mark}"

def gen_score(tc, sid, status):
    nonlocal_dummy = None
    usual_r, mid_r, final_r = tc['ratios']
    ability = 57 + ((sid*13 + tc['id']*7) % 35) + R.uniform(-4,4)
    usual = max(40, min(100, round(ability + 4 + R.uniform(-5,5), 2)))
    mid = None if mid_r == 0 else max(35, min(100, round(ability + R.uniform(-7,7), 2)))
    final = max(30, min(100, round(ability + R.uniform(-8,8), 2)))
    mark = 'NORMAL'
    key = tc['id']*131 + sid*17
    if key % 79 == 0: mark = 'DEFERRED'
    elif key % 67 == 0: mark = 'ABSENT'
    elif key % 53 == 0: mark = 'CHEAT'
    if mark == 'ABSENT': final = 0.0
    if mark == 'CHEAT': final = 0.0
    if mark == 'DEFERRED': final = None
    total = total_of(usual, mid, final, tc['ratios'], mark)
    return dict(usual=usual, mid=mid, final=final, total=total, mark=mark)

def first_normal(tc_id):
    return next(r for r in score_rows if r['tc']==tc_id and r['mark']=='NORMAL')

# 时间：历史学期 2026-01/07，本学期 2026-12
def score_times(tc):
    sem = tc['semester_id']; st = tc['score_status']
    if sem == 1:
        created = datetime(2026,1,8,9,0,0)+timedelta(minutes=tc['id']*3)
        submitted = created+timedelta(days=1,hours=2)
        reviewed = submitted+timedelta(days=2,hours=3)
    elif sem == 2:
        created = datetime(2026,6,28,9,0,0)+timedelta(minutes=tc['id']*2)
        submitted = created+timedelta(days=1,hours=1)
        reviewed = submitted+timedelta(days=1,hours=5)
    else:
        if tc['id']==36: created=datetime(2026,12,20,16,10,0); submitted=None; reviewed=None
        elif tc['id']==29: created=datetime(2026,12,20,15,20,0); submitted=None; reviewed=None
        elif tc['id'] in (33,38): created=datetime(2026,12,19,10,0,0); submitted=datetime(2026,12,20,11,20,0); reviewed=None
        elif tc['id']==30: created=datetime(2026,12,16,9,10,0); submitted=datetime(2026,12,17,10,30,0); reviewed=datetime(2026,12,18,14,20,0)
        else: created=datetime(2026,12,17,9,0,0); submitted=created+timedelta(hours=5); reviewed=submitted+timedelta(days=1,hours=2)
    return created, submitted, reviewed

for tc in tc_by_id.values():
    tid = tc['teacher_id']; teacher_user = tid+1; teacher_name = teachers[tid-1][3]
    created, submitted, reviewed = score_times(tc)
    roster = tc['roster']
    if tc['id'] == 29: roster = roster[:48]  # 尚未录完：48/60，用于完整性校验演示
    for pos,sid in enumerate(roster):
        score_id += 1
        g = gen_score(tc, sid, tc['score_status'])
        row = dict(id=score_id, tc=tc['id'], student_id=sid, status=tc['score_status'], **g)
        score_rows.append(row)
        rz = created + timedelta(seconds=pos*3) if tc['semester_id']==3 else created
        submitted_at = submitted if tc['score_status'] in ('SUBMITTED','APPROVED','REJECTED') else None
        reviewed_at = reviewed if tc['score_status'] in ('APPROVED','REJECTED') else None
        reviewed_by = 1 if reviewed_at else None
        reject = '期末卷面与总评差异较大，且发现两名学生平时分偏高，请复核后重新提交。' if tc['score_status']=='REJECTED' else None
        version = 4 if tc['score_status'] in ('APPROVED','REJECTED') else 3
        ins('score',['id','teaching_class_id','student_id','usual_score','midterm_score','final_score','total_score','mark','status','reject_reason','version','submitted_at','reviewed_at','reviewed_by','created_by','updated_by','created_at','updated_at'],[
            str(score_id),str(tc['id']),str(sid),num2(g['usual']),num2(g['mid']),num2(g['final']),num2(g['total']),q(g['mark']),q(tc['score_status']),q(reject),str(version),dt(submitted_at),dt(reviewed_at),'NULL' if reviewed_by is None else str(reviewed_by),str(teacher_user),str(teacher_user),dt(rz),dt(reviewed_at or submitted_at or rz)])
    # 名单与状态审计
    add_audit(None, tc['id'], None, 'ROSTER_GENERATE', None, '生成名单 ' + str(len(tc['roster'])) + ' 人', '按行政班生成教学班名单', 1, '系统管理员', created-timedelta(days=1))
    if tc['score_status'] in ('SUBMITTED','APPROVED','REJECTED'):
        add_audit(None, tc['id'], None, 'SUBMIT', 'DRAFT', 'SUBMITTED', '教师完成录入并提交审核', teacher_user, teacher_name, submitted)
    if tc['score_status'] == 'APPROVED':
        add_audit(None, tc['id'], None, 'APPROVE', 'SUBMITTED', 'APPROVED', '成绩审核通过', 1, '系统管理员', reviewed)
    if tc['score_status'] == 'REJECTED':
        add_audit(None, tc['id'], None, 'REJECT', 'SUBMITTED', 'REJECTED', '期末卷面与总评差异较大，且发现两名学生平时分偏高，请复核后重新提交。', 1, '系统管理员', reviewed)

# 列：成绩变更申请（两条待审批、两条已通过且已实际写回成绩、一条已拒绝）
def get_score_by_id(sid): return next(r for r in score_rows if r['id']==sid)
def change_payload(tc_id, student_id, field, delta):
    row = next(r for r in score_rows if r['tc']==tc_id and r['student_id']==student_id)
    old = dict(usual=row['usual'], mid=row['mid'], final=row['final'], total=row['total'], mark=row['mark'])
    new_usual, new_mid, new_final = row['usual'], row['mid'], row['final']
    if field=='final': new_final = round(new_final + delta, 2)
    elif field=='usual': new_usual = round(new_usual + delta, 2)
    elif field=='mid': new_mid = round(new_mid + delta, 2)
    new_total = total_of(new_usual, new_mid, new_final, tc_by_id[tc_id]['ratios'], row['mark'])
    return row, old, dict(usual=new_usual, mid=new_mid, final=new_final, total=new_total, mark=row['mark'])

cr_specs = []
# 1 pending：student1 / Java Web；2 pending：TC34 的第一条 NORMAL
r1,o1,n1 = change_payload(15,1,'final',6); cr_specs.append((r1,o1,n1,'PENDING','学生1反映期末课程设计展示分漏登 6 分，经核对原始评分表属实。','教师复核评分表.pdf'))
r34 = first_normal(34); r2,o2,n2 = change_payload(34,r34['student_id'],'final',6); cr_specs.append((r2,o2,n2,'PENDING','复核机考原始记录，发现最后一道小题漏计 6 分。','期末机考复核记录.pdf'))
r3,o3,n3 = change_payload(1,2,'final',6); cr_specs.append((r3,o3,n3,'APPROVED','期末大作业答辩分漏登 6 分，已核验答辩记录。','答辩评分更正说明.pdf'))
r4,o4,n4 = change_payload(16,5,'usual',4); cr_specs.append((r4,o4,n4,'APPROVED','实验课出勤记录补录，平时成绩增加 4 分。','实验考勤补录单.pdf'))
r37 = first_normal(37); r5,o5,n5 = change_payload(37,r37['student_id'],'final',6); cr_specs.append((r5,o5,n5,'REJECTED','申请期末总评加 6 分。','成绩复核申请.jpg'))
change_times = [datetime(2026,12,20,15,30,0),datetime(2026,12,21,8,40,0),datetime(2026,7,3,9,0,0),datetime(2026,7,4,10,0,0),datetime(2026,12,18,16,0,0)]
for i,(row,old,new,status,reason,att) in enumerate(cr_specs,1):
    tc = tc_by_id[row['tc']]; applicant_id = tc['teacher_id']+1; applicant_name = teachers[tc['teacher_id']-1][3]
    created = change_times[i-1]
    reviewed_at = None if status=='PENDING' else created+timedelta(hours=3)
    if i==3: reviewed_at=datetime(2026,7,3,15,20,0)
    if i==4: reviewed_at=datetime(2026,7,4,16,10,0)
    if i==5: reviewed_at=datetime(2026,12,18,17,10,0)
    comment = None if status=='PENDING' else ('原始评分依据充分，同意更正并留痕。' if status=='APPROVED' else '原始评分表、试卷与系统记录一致，不予修改。')
    reviewer = None if status=='PENDING' else 1; reviewer_name = None if status=='PENDING' else '系统管理员'
    ins('score_change_request',['id','score_id','teaching_class_id','student_id','applicant_id','applicant_name','old_usual_score','old_midterm_score','old_final_score','old_total_score','old_mark','new_usual_score','new_midterm_score','new_final_score','new_total_score','new_mark','reason','attachment_name','attachment_path','status','review_comment','reviewer_id','reviewer_name','reviewed_at','created_at','updated_at'],[
        str(i),str(row['id']),str(row['tc']),str(row['student_id']),str(applicant_id),q(applicant_name),num2(old['usual']),num2(old['mid']),num2(old['final']),num2(old['total']),q(old['mark']),num2(new['usual']),num2(new['mid']),num2(new['final']),num2(new['total']),q(new['mark']),q(reason),q(att),q(f'demo/change-{i}.pdf'),q(status),q(comment),'NULL' if reviewer is None else str(reviewer),q(reviewer_name),dt(reviewed_at),dt(created),dt(reviewed_at or created)])
    add_audit(row['id'],row['tc'],row['student_id'],'CHANGE_APPLY',audit_text(old['usual'],old['mid'],old['final'],old['total'],old['mark']),audit_text(new['usual'],new['mid'],new['final'],new['total'],new['mark']),reason,applicant_id,applicant_name,created)
    if status=='APPROVED':
        # 审批通过后写回成绩并递增版本；保留申请快照
        row['usual'],row['mid'],row['final'],row['total'],row['mark'] = new['usual'],new['mid'],new['final'],new['total'],new['mark']
        idx_in_scores = score_rows.index(row)
        # 直接更新数据库中的成绩行
        lines.append(f"UPDATE score SET usual_score={num2(new['usual'])}, midterm_score={num2(new['mid'])}, final_score={num2(new['final'])}, total_score={num2(new['total'])}, mark={q(new['mark'])}, version=version+1, updated_by=1, updated_at={dt(reviewed_at)} WHERE id={row['id']};")
        add_audit(row['id'],row['tc'],row['student_id'],'CHANGE_APPROVE',audit_text(old['usual'],old['mid'],old['final'],old['total'],old['mark']),audit_text(new['usual'],new['mid'],new['final'],new['total'],new['mark']),comment,1,'系统管理员',reviewed_at)
    elif status=='REJECTED':
        add_audit(row['id'],row['tc'],row['student_id'],'CHANGE_REJECT',audit_text(old['usual'],old['mid'],old['final'],old['total'],old['mark']),audit_text(old['usual'],old['mid'],old['final'],old['total'],old['mark']),comment,1,'系统管理员',reviewed_at)

# 写入全部审计（按时间排序，便于阅读）
score_audits.sort(key=lambda x: x[9] or NOW)
for a in score_audits:
    ins('score_audit_log',['score_id','teaching_class_id','student_id','action','before_value','after_value','reason','operator_id','operator_name','created_at'],['NULL' if a[0] is None else str(a[0]),'NULL' if a[1] is None else str(a[1]),'NULL' if a[2] is None else str(a[2]),q(a[3]),q(a[4]),q(a[5]),q(a[6]),'NULL' if a[7] is None else str(a[7]),q(a[8]),dt(a[9])])
# 操作日志（脱敏摘要，永不写密码、令牌或具体成绩明细）
oplogs = [
 (None,'admin','认证','登录','POST','/api/auth/login','FAIL','账号或密码错误','127.0.0.1',48,'2026-12-21 08:02:11'),
 (1,'admin','认证','登录','POST','/api/auth/login','SUCCESS','管理员登录成功','127.0.0.1',62,'2026-12-21 08:02:35'),
 (1,'admin','系统用户','查询','GET','/api/system/users','SUCCESS','分页查询用户','127.0.0.1',21,'2026-12-21 08:05:10'),
 (1,'admin','成绩审核','查询','GET','/api/scores/review/pending','SUCCESS','查询待审核教学班','127.0.0.1',18,'2026-12-21 08:12:42'),
 (2,'teacher1','认证','登录','POST','/api/auth/login','SUCCESS','教师登录成功','127.0.0.1',57,'2026-12-21 08:20:03'),
 (2,'teacher1','成绩录入','查询','GET','/api/teaching-classes/30','SUCCESS','查看退回教学班','127.0.0.1',31,'2026-12-21 08:21:15'),
 (2,'teacher1','成绩录入','暂存','PUT','/api/scores/batch','SUCCESS','保存 2 条成绩草稿','127.0.0.1',44,'2026-12-21 08:24:08'),
 (2,'teacher1','成绩录入','提交','POST','/api/scores/submit/30','SUCCESS','重新提交教学班成绩','127.0.0.1',89,'2026-12-21 08:25:01'),
 (1,'admin','成绩审核','通过','POST','/api/scores/review/30/approve','SUCCESS','审核通过教学班 30','127.0.0.1',75,'2026-12-21 08:31:20'),
 (2,'teacher1','成绩变更','查询','GET','/api/change-requests','SUCCESS','查询本人变更申请','127.0.0.1',26,'2026-12-21 08:42:10'),
 (3,'teacher2','认证','登录','POST','/api/auth/login','SUCCESS','教师登录成功','127.0.0.1',55,'2026-12-21 08:50:11'),
 (3,'teacher2','成绩导出','导出','GET','/api/scores/export','SUCCESS','导出教学班成绩 Excel','127.0.0.1',182,'2026-12-21 08:52:30'),
 (20,'student1','认证','登录','POST','/api/auth/login','SUCCESS','学生登录成功','127.0.0.1',51,'2026-12-21 09:00:17'),
 (20,'student1','成绩查询','查询','GET','/api/scores/my','SUCCESS','查询本人成绩','127.0.0.1',29,'2026-12-21 09:01:04'),
 (20,'student1','成绩查询','查询','GET','/api/scores/999999','FAIL','无权访问该成绩','127.0.0.1',12,'2026-12-21 09:01:44'),
 (20,'student1','成绩查询','导出','GET','/api/scores/my/export','SUCCESS','导出个人成绩单','127.0.0.1',214,'2026-12-21 09:02:20'),
 (None,'student1','认证','登录','POST','/api/auth/login','FAIL','密码错误','127.0.0.1',49,'2026-12-21 09:08:02'),
 (20,'student1','个人中心','修改密码','PUT','/api/auth/password','FAIL','原密码不正确','127.0.0.1',60,'2026-12-21 09:10:30'),
 (20,'student1','个人中心','修改资料','PUT','/api/auth/profile','SUCCESS','更新联系电话与邮箱','127.0.0.1',34,'2026-12-21 09:12:05'),
 (1,'admin','统计','查询','GET','/api/statistics/overview','SUCCESS','查看教务总览','127.0.0.1',73,'2026-12-21 09:18:22'),
 (1,'admin','操作日志','查询','GET','/api/logs/operation','SUCCESS','分页查询操作日志','127.0.0.1',19,'2026-12-21 09:20:40'),
 (1,'admin','基础数据','导出','GET','/api/base/students/export','SUCCESS','导出学生名册','127.0.0.1',165,'2026-12-21 09:21:15')]
for o in oplogs:
    ins('sys_operation_log',['user_id','username','module','action','method','path','result','detail','ip','duration_ms','created_at'],['NULL' if o[0] is None else str(o[0]),q(o[1]),q(o[2]),q(o[3]),q(o[4]),q(o[5]),q(o[6]),q(o[7]),q(o[8]),str(o[9]),q(o[10])])

lines.extend(['', 'COMMIT;', ''])
lines.append('-- 数据量汇总（由生成器输出，执行后以 03_validate.sql 的查询结果为准）')
for k in sorted(row_counts): lines.append(f'-- {k}: {row_counts[k]}')
lines.append('')
OUT.write_text('\n'.join(lines), encoding='utf-8')
print(f'已生成 {OUT}，{OUT.stat().st_size} 字节')
for k in sorted(row_counts): print(f'{k}: {row_counts[k]}')