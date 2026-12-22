# 部署与运行说明

> 项目：大学成绩管理系统（《Java Web 应用》课程设计）  
> 对应报告第六章：6.1 部署步骤；6.2 系统运行环境要求与访问方式

## 1. 验证状态声明（先读）

| 部署方式 | 状态 | 证据 |
|---|---|---|
| 本机开发方式（便携 MySQL 8.4.10 + `mvn` + `npm`） | **已实际执行** | `docs/04-test-report.md` 中的构建、测试与 SQL 校验记录 |
| Docker Compose 三服务部署 | **配置文件已提供，本机未实机启动** | 本机无 Docker、无 WSL2（见 `docs/dev-log.md` 阶段 0/8）；`docker compose up -d --build` 等命令由项目负责人在具备 Docker 的机器上执行后回传结果 |
| GitHub 远程推送 | **已完成** | 公开仓库：<https://github.com/cellininatexas-glitch/Javaweb-grade-system>；项目负责人添加仓库 Deploy Key 后，经 SSH 将本地历史转换后的 SHA-256 仓库推送至远端 `main`（未使用 `gh`，未强制推送），过程见 `docs/dev-log.md` 阶段 9 与本文第 5 节 |

本文不会把“配置文件存在”写成“已验证可用”。第 4 节的 Compose 验证命令是交付给项目负责人在有 Docker 的环境执行的核对清单，尚未获得实测输出。

## 2. 运行环境要求

| 组件 | 版本要求 | 本项目实际核验版本 |
|---|---|---|
| 操作系统 | Windows 10/11、macOS、Linux | Windows 11（10.0.26200） |
| JDK | 21（Spring Boot 4 要求） | OpenJDK 21.0.10 LTS |
| Maven | 3.9+ | 3.9.9 |
| Node.js | 20.19+ 或 22.12+（Vite 7 要求） | 24.19.0 |
| npm | 10+ | 11.17.0 |
| MySQL | 8.4 LTS（生成列唯一索引依赖 8.x；脚本校验使用 8.4 语法） | 8.4.10 |
| 浏览器 | Chrome / Edge 最新稳定版 | 未做真实浏览器多分辨率走查（仅前端构建与接口测试） |
| Docker（仅方案 B 需要） | Docker Desktop + Compose v2 | 本机未安装，未实际验证 |

端口约定（本地开发）：后端 `8080`、前端开发服务器 `5173`、MySQL `3307`（便携实例，避开被系统占用的 3306）。Docker Compose 只对外暴露前端端口（默认 `8080`，可由 `APP_PORT` 改为 `8081`）。

## 3. 方式 A：本机开发部署（已实际使用）

### 3.1 准备数据库

1. 启动 MySQL 8.4（本机验证使用便携实例，配置见 `docs/dev-log.md` 阶段 0.3，数据目录与工具链位于工作区 `work/`，**不入库、不入压缩包**）。
2. 以 root 创建业务库、测试库与应用账号（仅本地演示；真实密码不得提交）：

```sql
CREATE DATABASE grade_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE grade_system_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'grade_app'@'%' IDENTIFIED BY 'Grade@2026App';
GRANT ALL PRIVILEGES ON grade_system.* TO 'grade_app'@'%';
GRANT ALL PRIVILEGES ON grade_system_test.* TO 'grade_app'@'%';
```

3. 导入建表脚本与种子数据。脚本本身不含 `CREATE DATABASE`/`USE`，因此必须在命令行选择目标库；PowerShell 下使用长参数 `--host` / `--port`，不要用紧凑写法 `-h127.0.0.1`（本机曾因参数解析异常失败）：

```powershell
$mysql = 'C:\path\to\mysql.exe'
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=你的root密码 --default-character-set=utf8mb4 grade_system < sql/01_schema.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=你的root密码 --default-character-set=utf8mb4 grade_system < sql/02_seed.sql
& $mysql --host=127.0.0.1 --port=3307 --user=root --password=你的root密码 --default-character-set=utf8mb4 --table grade_system < sql/03_validate.sql
```

`03_validate.sql` 为只读校验，末尾输出 `SUMMARY` 行；本次最终重导后实测 **48/48 PASS**，完整输出见 `docs/validation-output.txt`。

> `sql/tools/gen_seed.py` 只是种子数据生成器（需要 Python 与 `pymysql`），运行系统不需要它。  
> 后端集成测试连接的是独立的 `grade_system_test`（见 `backend/src/test/resources/application-test.yml`），会增删改其中的数据；重跑测试前请重新导入 `01_schema.sql` + `02_seed.sql`，或确认测试会自行清理。演示库 `grade_system` 不被自动化测试修改。

### 3.2 启动后端

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:Path = "$env:JAVA_HOME\bin;C:\path\to\apache-maven-3.9.9\bin;$env:Path"
mvn -f backend/pom.xml spring-boot:run
```

- 默认激活 `dev` profile（`application-dev.yml`）：开启 Swagger UI 与 DEBUG 日志。
- 默认数据源：`jdbc:mysql://127.0.0.1:3307/grade_system`，账号 `grade_app`，密码默认值仅用于本地演示，可用环境变量覆盖（见第 3.4 节）。
- 启动成功后健康检查：`GET http://localhost:8080/actuator/health` 返回 `{"status":"UP"}`。
- 接口文档（仅 dev）：`http://localhost:8080/swagger-ui.html`，OpenAPI JSON：`http://localhost:8080/v3/api-docs`。

### 3.3 启动前端

```powershell
Set-Location frontend
npm ci
npm run dev
```

访问 `http://localhost:5173`。Vite 开发服务器将 `/api` 代理到 `http://localhost:8080`（见 `frontend/vite.config.ts`）。生产构建：`npm run build`（等价于 `vue-tsc -b && vite build`），产物输出到 `frontend/dist/`（已被 `.gitignore` 忽略，不进入源码包）。

### 3.4 环境变量（后端 / Compose 共用）

`.env` 已在 `.gitignore` 中忽略，仅提交 `.env.example`。

| 变量 | 本地默认 | Compose 默认 | 说明 |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `docker` | docker profile 关闭 Swagger |
| `SERVER_PORT` | `8080` | `8080` | 后端容器内端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3307/grade_system?...` | `jdbc:mysql://mysql:3306/grade_system?...` | JDBC URL |
| `DB_USERNAME` | `grade_app` | `${MYSQL_USER}` | 应用数据库账号 |
| `DB_PASSWORD` | `Grade@2026App`（演示默认） | `${MYSQL_PASSWORD}`（必填） | 应用数据库密码 |
| `APP_JWT_SECRET` | 本地开发内置默认值 | `${APP_JWT_SECRET}`（必填，≥32 字节） | HS256 签名密钥；部署必须替换 |
| `APP_JWT_EXPIRE_MINUTES` | `120` | `120` | JWT 有效期（分钟） |
| `APP_CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 同左 | 允许跨域来源（Nginx 同源代理下不涉及跨域） |
| `APP_UPLOAD_DIR` | `./uploads` | `/app/uploads` | 成绩变更附件目录（挂载命名卷 `uploads_data`） |
| `SWAGGER_ENABLED` | `true` | docker profile 强制关闭 | springdoc 开关 |
| `MYSQL_ROOT_PASSWORD` | — | `.env` 必填 | Compose 中 MySQL root 密码 |
| `MYSQL_DATABASE` | — | `grade_system` | Compose 初始化数据库名 |
| `MYSQL_USER` / `MYSQL_PASSWORD` | — | `grade_app` / `.env` 必填 | Compose 初始化应用账号 |
| `APP_PORT` | — | `8080` | Compose 对外的前端端口（冲突可改 `8081`） |

## 4. 方式 B：Docker Compose 部署（配置文件已就绪，未实机验证）

### 4.1 交付文件

| 文件 | 作用 |
|---|---|
| `docker-compose.yml` | 定义 `mysql`、`backend`、`frontend` 三服务，命名卷 `grade-system-mysql-data`、`grade-system-uploads`，自定义 bridge 网络 `grade-system-net` |
| `.env.example` | 环境变量样板：`MYSQL_ROOT_PASSWORD`、`MYSQL_DATABASE`、`MYSQL_USER`、`MYSQL_PASSWORD`、`APP_JWT_SECRET`、`APP_JWT_EXPIRE_MINUTES`、`APP_PORT` |
| `backend/Dockerfile` | 多阶段：`maven:3.9-eclipse-temurin-21` 先 `dependency:go-offline` 再 `-DskipTests package`；运行阶段 `eclipse-temurin:21-jre`，安装 `curl`/`tzdata`，创建非 root 用户 `app`，时区 `Asia/Shanghai`，暴露 8080 |
| `backend/.dockerignore` | 排除 `target/`、`uploads/`、`logs/` 等 |
| `frontend/Dockerfile` | 多阶段：`node:22-alpine` 执行 `npm ci` + `npm run build`；运行阶段 `nginx:1.28-alpine`，复制 `nginx.conf` 与 `dist` |
| `frontend/nginx.conf` | SPA `try_files` 回退；`location /api/ { proxy_pass http://backend:8080/api/; }`；gzip；`client_max_body_size 6m`；`/healthz`；静态资源长缓存、`index.html` 不缓存；安全响应头 |
| `frontend/.dockerignore` | 排除 `node_modules/`、`dist/`、`.env*` 等 |

镜像标签：`mysql:8.4`、`maven:3.9-eclipse-temurin-21`、`eclipse-temurin:21-jre`、`node:22-alpine`、`nginx:1.28-alpine`。以上为配置文件中的目标标签，未在本机实际拉取。

### 4.2 启动步骤（由项目负责人在有 Docker 的机器上执行）

```powershell
# 在项目根目录（docker-compose.yml 所在目录）
Copy-Item .env.example .env
# 编辑 .env：替换 MYSQL_ROOT_PASSWORD、MYSQL_PASSWORD、APP_JWT_SECRET（至少 32 字节随机值）

docker compose up -d --build
docker compose ps
```

预期：三个服务状态均为 `healthy`（MySQL 用 `mysqladmin ping`，后端用 `curl /actuator/health`，前端用 `wget /healthz`）；启动顺序由 `depends_on: condition: service_healthy` 保证（mysql → backend → frontend）。

### 4.3 验证与冒烟

```powershell
docker compose ps
docker compose logs --tail=200 mysql
docker compose logs --tail=200 backend
docker compose logs --tail=200 frontend

# 健康检查（PowerShell）
Invoke-RestMethod http://localhost:8080/healthz
(Invoke-WebRequest http://localhost:8080/ -UseBasicParsing).StatusCode
# 登录冒烟（默认 APP_PORT=8080）
$body = @{ username = 'admin'; password = 'Admin@123' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/login -ContentType 'application/json' -Body $body
```

浏览器访问 `http://localhost:8080`（或 `.env` 中的 `APP_PORT`），用三类演示账号分别登录：`admin / Admin@123`、`teacher1 / Teacher@123`、`student1 / Student@123`，按报告与 README 的演示路径走查。

> 说明：MySQL 官方镜像只在数据目录为空的**首次启动**执行 `/docker-entrypoint-initdb.d`。`docker-compose.yml` 将 `./sql` 只读挂载到该目录，因此首次启动会依次执行 `01_schema.sql`、`02_seed.sql`、`03_validate.sql`：`01_schema.sql` 先 `DROP TABLE IF EXISTS` 再建表，`02_seed.sql` 写入演示数据，`03_validate.sql` 为只读校验（结果输出到 MySQL 容器日志）；`sql/tools/` 子目录不会被执行。

### 4.4 常用运维命令

```powershell
docker compose stop                 # 停止但保留容器
docker compose restart              # 重启（不重新构建镜像）
docker compose up -d --build       # 重新构建并启动
docker compose logs -f backend     # 跟踪后端日志
docker compose ps                  # 查看状态与健康检查
docker compose down                # 停止并删除容器与网络，保留数据卷
docker compose down -v             # 同时删除 mysql_data / uploads_data 命名卷，下一次 up 重新初始化数据库
```

注意：`docker compose down -v` 会清空演示数据与已上传附件，仅在需要重置演示环境时使用。

### 4.5 常见部署问题排查

| 现象 | 可能原因 | 处理 |
|---|---|---|
| 首次启动后表不存在/无数据 | 数据卷中已有旧数据，初始化脚本不会重复执行 | 重置演示环境：`docker compose down -v` 后重新 `up -d --build`，查看 `docker compose logs mysql` 确认初始化脚本执行 |
| backend 启动报数据库连接失败 | MySQL 尚未 healthy 或 `.env` 中 `MYSQL_USER/MYSQL_PASSWORD` 与 `DB_*` 不一致 | 查看 `docker compose logs mysql` 与 backend 日志；确认使用 `mysql:3306` 而非 `127.0.0.1`；健康检查通过后再观察 |
| backend 容器健康检查失败 | 应用未启动完成或 `APP_JWT_SECRET` 少于 32 字节 | `docker compose logs backend`；确认 `.env` 中密钥长度，等待 `start_period` |
| 前端页面正常但接口 502/404 | Nginx 代理地址或尾斜杠不匹配；backend 不健康 | 确认 `location /api/` 的 `proxy_pass http://backend:8080/api/;`；`docker compose ps` 检查 backend 是否 healthy |
| 浏览器访问端口被占用 | 本机 8080 被其他程序占用 | 在 `.env` 设置 `APP_PORT=8081` 后 `docker compose up -d` |
| 上传附件失败/重启后附件丢失 | 目录不可写或未使用命名卷 | 容器内目录为 `/app/uploads`，已由 `uploads_data` 持久化；仅接受 PDF/PNG/JPG 真实文件头，≤5MB |
| Windows 下 MySQL 客户端参数异常 | PowerShell 将 `-h127.0.0.1` 解析异常 | 使用长参数 `--host=127.0.0.1 --port=3307` |
| 修改了 `.env` 但后端仍是旧配置 | 环境变量在容器创建时注入 | `docker compose up -d --force-recreate backend` 或 `docker compose down` 后重新启动 |

### 4.6 本机未执行项（如实记录）

- 未执行 `docker compose up -d --build`、`docker compose ps`、`docker compose logs` 的实机验证，因为本机无 Docker 与 WSL2 且当前会话无管理员权限安装。上述“预期”与“排查”基于配置文件审查，不构成实测通过证据。
- 未在真实浏览器中按 1024/1366/1920 宽度进行多分辨率人工走查；仅完成 `vue-tsc -b && vite build` 与前端源码级核对。
- 未用 Office/WPS 实际打开系统导出的 XLSX（已验证导出文件为合法 XLSX ZIP 结构与内容字段，见测试报告）。
- 未执行 1 万条成绩规模专项压测；现有数据量为 1428 条成绩、1440 条名单。

## 5. GitHub 托管（公开仓库已推送）

公开仓库：<https://github.com/cellininatexas-glitch/Javaweb-grade-system>（SSH：`git@github.com:cellininatexas-glitch/Javaweb-grade-system.git`，默认分支 `main`）。

- 开发阶段本机无 `gh` CLI 与 GitHub 凭据，仅在项目目录内初始化本地 Git 仓库并完成多次有意义提交（见 `docs/dev-log.md` 阶段 9）。
- 后续项目负责人在 GitHub 创建仓库并添加带写权限的 Deploy Key，再以 SSH 完成推送（未使用 `gh`；私钥仅保存在本机 `~/.ssh`，不进入仓库）。
- 远端仓库为 **SHA-256 对象格式**，本地原仓库为 SHA-1；推送时在独立目录 `work/github-push-sha256` 用 `git fast-export` → `git fast-import` 将本地 15 条历史转换为 SHA-256，再以 `--allow-unrelated-histories -s ours` 合并远端初始提交并推送 `main`，**未强制推送、未覆盖远端初始提交**。本机 `outputs/grade-system` 仍为原始 SHA-1 仓库（未配置 remote）。
- 推送前已确认版本控制中无 `.env`、`target/`、`node_modules/`、`dist/`、根目录运行日志或上传附件（`.gitignore` 已覆盖）。

如需在其他机器重新克隆：

```powershell
# SSH（需配置对该仓库有权限的密钥）
git clone git@github.com:cellininatexas-glitch/Javaweb-grade-system.git
# 或 HTTPS（公开仓库可直接克隆）
git clone https://github.com/cellininatexas-glitch/Javaweb-grade-system.git
```

## 6. 演示账号与演示路径

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 管理员 | `admin` | `Admin@123` | 内置账号，不可禁用/改名 |
| 教师 | `teacher1` | `Teacher@123` | 陈志远（T2026001） |
| 教师 | `teacher2` | `Teacher@123` | 周敏（T2026002） |
| 学生 | `student1` | `Student@123` | 褚俊杰（2023010101） |

建议演示路径：教师录入并提交某教学班成绩 → 管理员审核退回（填写原因）→ 教师查看退回原因、修改并重新提交 → 管理员审核通过 → 教师对已通过成绩发起变更申请（上传 PDF/PNG/JPG 凭证）→ 管理员审批 → 学生查询成绩、GPA 与导出个人成绩单 → 管理员查看统计分析与审计日志。所有演示数据为课程虚构数据。
