# 图传数据处理及软件管理平台（video-platform）

面向多路视频流统一接入、传输保障、录像与图像增强、智能告警闭环、数据治理、系统运维、用户权限与开放接口的 B/S 管理系统。一期交付包含 15 个业务功能模块、4 类开放接口、登录页与工作台，共 17 个页面。

## 技术栈

| 层次 | 选型 |
| --- | --- |
| 前端 | Vue 3.5 / Vite 5 / vue-router 4（hash 模式）/ Element Plus 2.8 / ECharts 5 / axios |
| 后端 | Spring Boot 3.2.5（web / jdbc / validation）+ spring-security-crypto（BCrypt），JdbcTemplate 直连，无 ORM |
| 数据库 | MySQL 8，库 `video_platform`，`schema.sql` 建表 34 张，启动时幂等执行并灌入演示数据 |
| 部署 | Nginx 静态托管 + `/api/` 反向代理，systemd 托管后端进程，ufw / 云安全组控制入口 |

## 目录结构

```
video-platform/
├── backend/                        # 后端工程（Spring Boot 3.2.5，Java 17）
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/videoiot/
│       │   ├── VideoPlatformApplication.java
│       │   ├── common/             # ApiResponse、BizException、Db、GlobalExceptionHandler
│       │   ├── security/           # AuthFilter、TokenStore、AuthContext
│       │   ├── service/            # AuditService、SeedService
│       │   └── controller/         # 15 个控制器，共 102 个 REST 接口
│       └── resources/
│           ├── application.yml     # 端口、数据源、日志、SQL 初始化
│           └── schema.sql          # 34 张业务表 DDL
├── frontend/                       # 前端工程（Vue 3 + Vite）
│   ├── package.json
│   ├── vite.config.js              # 开发态 /api 代理到 127.0.0.1:18090
│   └── src/
│       ├── main.js / App.vue / router.js / api.js / styles.css
│       ├── layout/Layout.vue       # 侧栏导航与按角色菜单过滤
│       └── views/                  # 18 个视图（登录、工作台、15 业务页、用户中心）
└── docs/                           # 交付文档与页面截图
    ├── 图传平台-操作说明与演示文档.docx
    ├── 图传平台-测试报告.docx
    ├── 图传平台-系统架构与功能模块说明.docx
    ├── 图传平台-项目验收报告.docx
    ├── operation-guide.html / test-report.html / architecture.html / acceptance-report.html
    └── shots/                      # 17 张页面截图
```

## 功能模块

- **核心业务管理**：视频接入、实时传输、链路保障、安全机制、远程控制、平台联动、扩展能力
- **实时视频与数据管理**：实时视频预览、录像管理、图像增强、智能告警、数据管理、系统运维、接口服务
- **用户管理**：用户权限管理（组织 / 角色 / 菜单 / 数据权限）、用户中心设置
- **开放接口**：`/api/open/stream`、`/api/open/alerts`、`/api/open/devices`、`/api/open/users`，appKey + appSecret 鉴权并记录调用日志

## 本地运行

前置：JDK 17、Maven、MySQL 8、Node.js 18+。

```bash
# 1. 数据库：创建库 video_platform（utf8mb4），后端启动时会自动执行 schema.sql 并初始化演示数据
#    连接参数可用环境变量覆盖：DB_URL / DB_USER / DB_PASS

# 2. 启动后端（默认监听 127.0.0.1:18090）
cd backend
mvn spring-boot:run

# 3. 启动前端（默认 5173，/api 代理到 127.0.0.1:18090）
cd frontend
npm install
npm run dev
```

浏览器访问 `http://localhost:5173/`，使用演示账号登录（账号与口令见 `docs/图传平台-操作说明与演示文档.docx` 第一章；登录需输入图形验证码）。

> 注意：`SeedService` 仅在 `sys_user` 为空时初始化演示数据；演示口令与开放接口演示凭证均为公开演示值，正式环境启用前必须修改并轮换。

## 生产部署

服务器以 `Nginx + systemd + MySQL` 方式部署，关键配置：

- 后端：`java -Xms512m -Xmx2g -jar video-platform.jar`，监听 `127.0.0.1:18090`，环境变量 `SERVER_PORT` / `DB_URL` / `DB_USER` / `DB_PASS` / `LOG_FILE` 通过 `.env` 注入（权限 600）。
- 前端：`npm run build` 产物 `dist/` 由 Nginx 托管，`/api/` 反向代理到 `127.0.0.1:18090`，其余路径回落 `index.html`。
- 端口：Nginx 站点对外监听 8082（内网）与 9502（公网），ufw 与云安全组同步放行。
- 日志：`/data/video-platform/logs/app.log`。

部署目录约定（`/data/video-platform/`）：

```
backend/target/video-platform.jar   # 后端构建产物
frontend/dist/                      # 前端构建产物
deploy/.env                         # 数据库连接等环境变量（600，不入库）
logs/app.log                        # 运行日志
backup/                             # 配置与数据备份
```

## 文档索引

| 文档 | 内容 |
| --- | --- |
| `docs/图传平台-操作说明与演示文档.docx` | 17 屏逐页操作指引、演示路径、开放接口调用示例、常见问题 |
| `docs/图传平台-测试报告.docx` | 118 项接口用例、17 屏页面校验、10 项核心交互、演示数据统计 |
| `docs/图传平台-系统架构与功能模块说明.docx` | 四层架构、23 个模块职责、34 张表、协作关系与边界事实 |
| `docs/图传平台-项目验收报告.docx` | 验收依据与范围、40 项分项结论、问题清单、验收结论与签字栏 |

## 已知边界

- 平台不承担视频流的实解码与转发：实时预览与录像回放为占位画面，`/api/screen/stream/{id}` 为约定地址，接入真实流媒体服务后可补齐。
- 图像增强与智能识别目前交付的是算法清单、规则与配置管理能力，未接入真实推理引擎。
- 开放接口的限流与幂等仅登记参数，未实现请求拦截；平台联动推送仅记录推送日志，未做真实外发。
- 令牌为进程内内存会话，服务重启后需重新登录；生产多实例部署前需改为共享会话存储。
- 详细问题与整改状态见 `docs/图传平台-项目验收报告.docx` 第六章。
