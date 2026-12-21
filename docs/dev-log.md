# 开发日志（dev-log）

> 项目：大学成绩管理系统（《Java Web 应用》课程设计）
> 负责人：课程设计项目组｜指导教师：课程指导教师
> 说明：本日志只记录**实际执行过**的命令、真实输出与真实问题；未执行事项明确标注“未执行”。

## 阶段 0：环境准备（2026-12-21）

### 0.1 工作目录确认

```powershell
Get-Location
# Path
# ----
# <workspace>
```

初始目录仅含空的 `outputs/` 与 `work/`，无既有项目代码，无需覆盖复用。项目根目录定为
`outputs/grade-system/`（交付物），MySQL 数据与工具链放置于 `work/`（不入库、不入压缩包）。

### 0.2 环境检测真实输出

| 项 | 检测命令 | 实际结果 | 结论 |
|---|---|---|---|
| JDK（PATH 默认） | `java -version` | `java version "1.8.0_141"`（Oracle JDK 8，位于 `<local-jdk8>`） | 不满足 Boot 4，**不使用** |
| JDK 21 | `& "C:\Program Files\Java\jdk-21.0.10\bin\java.exe" -version` | `java version "21.0.10" 2026-01-20 LTS`；环境变量 `JAVA_HOME=C:\Program Files\Java\jdk-21.0.10` 已指向该 JDK | **采用 JDK 21.0.10**，Maven 运行时实际使用它 |
| Maven | `Get-Command mvn` → 缺失；`apache-maven-3.9.9\bin\mvn.cmd -v` | `Apache Maven 3.9.9`，`Java version: 21.0.10 ... Default locale: zh_CN, platform encoding: UTF-8` | 可用（位于 `<local-maven-3.9.9>`，未写入系统 PATH） |
| Node | `node -v` | `v24.19.0` | 满足 Vite 7 要求（≥20.19 或 ≥22.12） |
| npm | `npm -v` | `11.17.0` | 可用，前端包管理器选 npm，保留 `package-lock.json` |
| pnpm | `pnpm -v` | `12.5.1` | 可用但本项目不使用，避免双包管理器锁文件混用 |
| Git | `git --version` | `git version 2.55.0.windows.3` | 可用 |
| Git 身份 | `git config --global user.name/email` | 未配置（`unable to read config file .../.gitconfig`） | 仓库内使用**本地**配置（见阶段 4），不写全局配置 |
| Docker | `Get-Command docker` → 缺失；`wsl --status` | Docker 未安装；WSL 未安装（提示需 `wsl --install`，需管理员并重启） | **本机无法实测 Docker**；当前会话非管理员，不能安装。阶段 8 生成真实部署文件与操作步骤，验证状态如实标注为“未在本机执行” |
| gh CLI | `Get-Command gh` → 缺失 | 无 | 阶段 9 仅完成本地 Git 历史与推送步骤，不声称已推送 |
| MySQL | `Get-Command mysql` → 缺失 | 系统未安装 MySQL 客户端/服务端；检测到 3306 端口已被系统某个受保护进程占用 | 在工作区自行部署 **MySQL 8.4.10 便携版**（见 0.3） |
| Python | `python --version` | `3.10.5`，已装 `python-docx 1.2.0`、`openpyxl 3.1.5`、`matplotlib 3.10.9`、`pillow 12.3.0`、`lxml 6.1.3`、`requests 2.34.2` | 用于种子数据生成、报告草稿与辅助校验 |
| 操作系统 | `[Environment]::OSVersion.VersionString` | Windows 11 家庭版中文版，`Microsoft Windows NT 10.0.26200.0` | — |
| 网络 | `Invoke-WebRequest -Method Head` | Maven Central 200、npm registry 200 | 可下载依赖 |
| 资源 | `Win32_OperatingSystem.FreePhysicalMemory` / C 盘剩余 | 内存空闲约 4.38 GB，C 盘剩余约 39.12 GB | 满足 Maven + Vite + 便携 MySQL 并行需要 |

**缺失项与处理方式**

1. **Docker Desktop / WSL2**：需要管理员权限安装并重启，交由项目负责人执行：
   ```powershell
   # 以管理员身份打开 PowerShell
   wsl --install
   # 重启后安装 Docker Desktop（https://www.docker.com/products/docker-desktop/），启用 WSL2 引擎
   docker version
   docker compose version
   docker run --rm hello-world
   ```
   完成后回传以上命令输出与截图，再执行阶段 8 的 `docker compose up -d --build` 等真实验证。**在此之前绝不声称 Docker 已验证。**
2. **GitHub 凭据 / gh**：需项目负责人登录自己的 GitHub 账号并创建仓库（步骤见 README 与 docs/dev-log 阶段 9）。
3. **学校报告模板《Java Web 课程设计报告模板 .docx》**：在 `Documents`、`Desktop`、`Downloads` 中检索未找到；阶段 10 编写最终 Word 报告前需项目负责人提供，否则只能产出按第 11 节规范排版的**非模板草稿**并明确标注。

### 0.3 便携式 MySQL 8.4.10 实际部署（替代缺失的本机 MySQL）

本机没有 Docker 与 MySQL，但课程要求 SQL 必须在真实 MySQL 8.4 上执行，因此下载官方 Windows ZIP 并以普通用户进程方式运行（不写系统目录、不注册服务、不需要管理员）：

```powershell
curl.exe -L -o work\tools\mysql-8.4.10-winx64.zip https://cdn.mysql.com/archives/mysql-8.4/mysql-8.4.10-winx64.zip
# 实际下载 280,672,277 字节
tar.exe -xf work\tools\mysql-8.4.10-winx64.zip -C work\tools\mysql
& work\tools\mysql\mysql-8.4.10-winx64\bin\mysqld.exe --initialize-insecure --basedir=... --datadir=work\mysql-data
# 首次尝试端口 3306：error.log 报 "Do you already have another mysqld server running on port: 3306 ?" → 改用 3307
# 第二次启动（work\my.ini: port=3307, utf8mb4, default-time-zone=+08:00, innodb_buffer_pool_size=128M, performance_schema=OFF）
& work\tools\mysql\mysql-8.4.10-winx64\bin\mysqladmin.exe -h 127.0.0.1 -P 3307 -u root ping
# 输出：mysqld is alive
mysql> SELECT VERSION();
# 8.4.10
```

随后创建库与账号（仅本地开发用，真实 `.env` 不入库）：

```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY 'Grade@2026Root';
CREATE DATABASE grade_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE grade_system_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'grade_app'@'%' IDENTIFIED BY 'Grade@2026App';
GRANT ALL PRIVILEGES ON grade_system.* TO 'grade_app'@'%';
GRANT ALL PRIVILEGES ON grade_system_test.* TO 'grade_app'@'%';
```

### 0.4 阶段计划（按提示词第 13 节）

| 阶段 | 计划产出 | 状态 |
|---|---|---|
| 0 环境准备 | 环境检测、便携 MySQL、开发日志 | 进行中→完成（Docker/GitHub 受限项已如实记录） |
| 1 需求分析 | `docs/01-requirements.md` | 待开始 |
| 2 架构设计 | `docs/02-architecture.md`（版本核验记录） | 待开始 |
| 3 数据库设计 | `sql/01_schema.sql`、`sql/02_seed.sql`、`sql/03_validate.sql`、`docs/03-database.md` | 待开始 |
| 4 项目初始化 | 后端骨架 + 前端骨架 + 首次提交 | 待开始 |
| 5 核心业务模块 | 认证/RBAC/基础数据/教学班/成绩/审核/变更/统计/导出/日志 | 待开始 |
| 6 前后端联调 | 全部页面接真实接口 | 待开始 |
| 7 测试 | 单元/集成/接口/越权/性能测试与测试报告 | 待开始 |
| 8 Docker 部署 | Dockerfile×2、nginx.conf、compose、.env.example、README；本机无法实测 | 待开始 |
| 9 GitHub | 本地提交历史 + 推送步骤 | 待开始 |
| 10 设计报告 | 需学校模板；先准备内容 | 待开始 |
| 11 最终整理 | zip < 2MB、AI 使用说明、清单 | 待开始 |