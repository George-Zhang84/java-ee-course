# NewsHub · 重大新闻聚合平台

> 《Java 企业级应用》实验五：基于网络爬虫的新闻网站  
> Vue 3 + Spring Boot 3 + MySQL，前后端分离；核心是多线程抓取流水线、参数化新闻源与可观测的抓取任务。

![首页](docs/shots/home-final.png)

## 1. 项目简介

NewsHub 抓取重庆大学官网「重大新闻」栏目下的三个公开栏目（焦点新闻、综合新闻、媒体重大），
完成列表发现、详情解析、正文清洗、图片本地化、幂等入库，并提供编辑化的阅读界面与一套抓取控制台。

默认数据源：<https://www.cqu.edu.cn/zdxw.htm>  
当前演示数据：**133 条新闻、295 张本地化图片**，覆盖三个栏目（43 / 45 / 45）。

## 2. 功能

### 前台

- 首页：头条 Hero、分类切换、最新聚合、热榜、抓取动态、数据来源说明
- 新闻详情：分类、标题、时间、来源、阅读量、正文排版、封面、相关阅读
- 搜索：标题/摘要关键词检索 + 分页
- 热榜：按阅读量、收藏量、发布时间综合排序
- 收藏：账号维度收藏/取消收藏，跨设备保留
- 抓取动态：公开的累计新闻、今日新增、图片数、最近任务与礼貌抓取策略
- 响应式：桌面、平板、手机
- 登录/注册：JWT 无状态认证，BCrypt 密码

### 后台（ADMIN）

- 仪表盘：新闻总量、今日新增、阅读/收藏、分类分布、7 日入库趋势、最近任务
- 新闻源配置：CSS 选择器、分页、编码、QPS、页数全部参数化
- 能力边界：只支持服务端直接返回 HTML、分页可表达、无需登录/验证码/WAF 的站点；JS 动态渲染、JSON API、WAF/412、无限滚动不在配置能力内
- 分类管理：分类编码、名称、颜色、排序、启停；无新闻源/新闻引用的分类可删除，有引用时拒绝
- 定时任务：每个新闻源独立 cron、最大页数、启停、下次运行时间、立即运行
- 测试解析：保存前真实抓取一页列表 + 一条详情，返回命中条数、标题、日期、正文长度与样例
- 抓取任务：全量 / 增量、新建、取消、断点续爬、失败重试
- 任务详情：条目级状态、HTTP 状态、失败原因、抓取日志（taskId 贯穿）
- 线程池监控：5 个池的活跃/线程/排队/完成数、实时曲线、JVM 与 CPU、2 秒刷新
- 操作审计：新闻源与任务的写操作落 `sys_audit_log`

## 3. 技术栈

| 层次 | 技术 |
|---|---|
| 前端 | Vue 3.5、Vite 5、Vue Router 4、Pinia、Element Plus、ECharts、Axios、DOMPurify |
| 后端 | Java 21、Spring Boot 3.3.5、Spring Security 6、Spring AOP、Bean Validation、Actuator、springdoc-openapi |
| 抓取 | `java.net.http.HttpClient`、Jsoup 1.18、Guava `RateLimiter` |
| 持久层 | MyBatis-Plus 3.5.9、MySQL 8.0、HikariCP |
| 认证 | JJWT 0.12、BCrypt(10)、Caffeine 令牌黑名单 |
| 观测 | Micrometer + Prometheus registry、自定义线程池 Gauge、Caffeine 热榜缓存 |
| 测试 | JUnit 5、AssertJ、Mockito、Playwright（截图/联调） |

## 4. 架构

```mermaid
flowchart LR
    subgraph FE["Vue 3 SPA :5173"]
        VIEW[页面 / 组件]
        STORE[Pinia]
        API[Axios 拦截器]
    end

    subgraph BE["Spring Boot :8080"]
        SEC[JWT Filter + Security]
        CTRL[Controller]
        SVC[Service]
        MAP[MyBatis-Plus Mapper]
        PIPE[CrawlTaskRunner]
        LIST[list 线程池]
        FETCH[fetch 线程池]
        PARSE[parse 线程池]
        IMG[image 线程池]
        TASK[task 线程池]
    end

    DB[(MySQL exp5_news)]
    SITE[重庆大学官网]

    VIEW --> STORE --> API
    API -->|/api 代理| SEC --> CTRL --> SVC --> MAP --> DB
    CTRL -->|抓取任务| TASK --> PIPE
    PIPE --> LIST --> SITE
    PIPE --> FETCH --> SITE
    PIPE --> PARSE --> IMG --> SITE
    PARSE --> SVC
    SVC --> DB
```

### 抓取流水线

```mermaid
flowchart LR
    A[任务线程<br/>发现列表页] -->|URL 写入 crawl_item| B[(有界队列<br/>fetch 池 queue=200)]
    B --> C[抓取线程<br/>URL 限速 / 重试]
    C --> D[(有界队列<br/>parse 池 queue=500)]
    D --> E[解析线程<br/>Jsoup / 清洗 / 图片]
    E --> F[(image 池)]
    E -->|INSERT ... ON DUPLICATE KEY UPDATE| G[(news / news_image)]
    C -.失败.-> H[crawl_log / crawl_item FAILED]
    E -.解析失败.-> I[HTML 快照]
```

- 线程池全部显式配置 core/max/queue，拒绝策略 `CallerRunsPolicy` 形成反压。
- 单域名页面 `RateLimiter` QPS ≤ 1；图片资源独立桶（4 QPS）。
- URL 规范化 + MD5；内存 `ConcurrentHashMap` + 数据库唯一索引双去重。
- `crawl_item` 记录每个 URL 的状态，取消/重启后可只处理 `PENDING / FAILED` 条目。
- 计数器用 `LongAdder`，每 2 秒由 `CrawlProgressReporter` 刷回 `crawl_task`。

## 5. 快速开始

### 5.1 环境

| 项 | 本机值 |
|---|---|
| JDK | `F:\Java\ms-21.0.12.1`（必须显式 `JAVA_HOME`） |
| Maven | `F:\Develop\Tools\apache-maven-3.9.16\bin\mvn.cmd` |
| MySQL | Docker 容器 `mysql-rbac`，`localhost:3306`，`root/123456` |
| Node | 24.x / npm 11.x |
| 端口 | 后端 8080，前端 5173 |

### 5.2 初始化数据库

```powershell
docker start mysql-rbac
docker cp .\sql mysql-rbac:/tmp/newshub-sql
docker exec mysql-rbac sh -c "mysql -uroot -p123456 < /tmp/newshub-sql/01-schema.sql"
docker exec mysql-rbac sh -c "mysql -uroot -p123456 < /tmp/newshub-sql/02-seed.sql"
```

数据库名 `exp5_news`，11 张表，见 [sql/01-schema.sql](sql/01-schema.sql)。

已有库不重建时，只执行定时策略迁移：

```powershell
docker cp .\sql\03-schedule.sql mysql-rbac:/tmp/03-schedule.sql
docker exec mysql-rbac sh -c "mysql -uroot -p123456 < /tmp/03-schedule.sql"
```

### 5.3 启动后端

```powershell
$env:JAVA_HOME = 'F:\Java\ms-21.0.12.1'
cd backend
mvn spring-boot:run
```

- API：<http://localhost:8080/api>
- Swagger：<http://localhost:8080/swagger-ui.html>
- 健康检查：<http://localhost:8080/actuator/health>
- Prometheus：`/actuator/prometheus`（需 ADMIN JWT）

图片目录默认 `./data/news-images`，由 `StoragePathResolver` 统一解析：
无论从项目根还是 `backend` 启动，都会落到 `backend/data/news-images`。生产环境建议显式设置
`IMAGE_STORE_DIR` 为绝对路径。

### 5.4 启动前端

```powershell
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>。Vite 已代理 `/api` 与 `/uploads` 到 8080。

### 5.5 演示账号

| 角色 | 用户名 | 密码 | 用途 |
|---|---|---|---|
| 管理员 | `admin` | `Admin@123456` | 新闻源、分类、定时任务、抓取任务、线程监控 |
| 普通用户 | `demo` | `Demo@123456` | 浏览、搜索、收藏 |

> 生产部署必须替换 `JWT_SECRET` 与演示密码。

### 5.6 第一次抓取

1. 用 `admin` 登录 → 管理后台 → 新闻源配置；
2. 点「测试」确认三类源都能解析；
3. 进入「抓取任务」→ 新建抓取，选择源、增量/全量、最大页数；
4. 在任务详情看条目级进度，在「线程监控」看 fetch/parse 队列与活跃线程。

当前仓库附带的演示数据已入库，可直接浏览；重新抓取也是幂等的。

## 6. 项目结构

```text
exp5-newshub/
├── backend/                    Spring Boot 后端
│   ├── src/main/java/com/zhj/newshub/
│   │   ├── common/             统一响应、错误码、traceId、异常
│   │   ├── config/             线程池、安全、MyBatis、Jackson、OpenAPI
│   │   ├── security/           JWT、过滤器、401/403、令牌黑名单
│   │   ├── entity/ mapper/     11 张表的实体与 Mapper
│   │   ├── crawler/            抓取核心
│   │   │   ├── fetch/          HttpClient、限速、URL 规范化、SSRF 校验
│   │   │   ├── parse/          Jsoup 列表/详情解析、XSS 清洗
│   │   │   ├── image/          图片下载、压缩、路径改写
│   │   │   ├── store/          幂等入库
│   │   │   ├── CrawlTaskRunner 流水线编排
│   │   │   ├── CrawlTaskContext/Manager/ProgressReporter
│   │   │   └── CrawlMetrics/Binder
│   │   ├── service/ controller/ 业务与 REST API
│   │   └── dto/ request/response
│   ├── src/main/resources/application.yml
│   ├── src/test/               22 个单元测试
│   └── data/news-images/       本地化图片（运行期生成）
├── frontend/                   Vue 3 前端
│   ├── src/api/                Axios 封装
│   ├── src/stores/             Pinia
│   ├── src/router/             路由与守卫
│   ├── src/layouts/            前台 / 后台布局
│   ├── src/components/         卡片、热榜、状态标签、测试结果…
│   ├── src/views/              前台 9 页 + 后台 7 页
│   └── src/styles/main.css     设计系统
├── sql/                        schema + seed
├── docs/                       设计、接口、抓取契约、测试报告、截图
└── scripts/                    初始化与冒烟测试脚本
```

## 7. 文档

- [需求与架构设计](docs/01-需求与架构设计.md)
- [数据库与接口设计](docs/02-数据库与接口设计.md)
- [抓取契约与参数化配置](docs/03-抓取契约与参数化配置.md)
- [测试报告](docs/04-测试报告.md)
- [实验报告 DOCX](docs/5-20240648-张豪杰-基于网络爬虫的新闻网站.docx)
- [报告配图](docs/figures)（功能组织、总体架构、线程模型、ER、任务时序）
- 界面截图：[docs/shots](docs/shots)

## 8. 验证摘要

| 验证项 | 结果 |
|---|---|
| 单元测试 | `mvn test`，22/22 通过 |
| 全量抓取 | 3 源 × 3 页，133 条新闻、295 张图 |
| 增量幂等 | 15 条全部跳过，新闻总数仍 133，无重复 |
| 取消 / 续爬 | 取消后 11 条 PENDING；续爬任务处理 11 条成功 |
| 进程强杀恢复 | 重启后任务标记 STOPPED；续爬只处理 22 条未完成，成功 22 条 |
| SSRF | `http://127.0.0.1:8080` 被拒绝 |
| 404 容错 | 测试解析返回 `HTTP 404`，不抛 500 |
| 收藏幂等 | 重复添加只产生 1 条记录、计数为 1 |
| 注销黑名单 | 旧 JWT 再访问 `/api/auth/me` 返回 1002 |
| 前端构建 | `npm run build` 通过；Playwright 截图 0 控制台错误 |

## 9. 已知限制

- 仅支持服务端渲染 HTML；对纯 JS 动态站点需要额外的浏览器渲染层（当前不引入 WebMagic/Selenium，保持自研可讲清）。
- 搜索使用 MySQL `LIKE`，数据量大时应替换为 Elasticsearch 或 MySQL ngram 全文索引。
- 令牌黑名单是单机 Caffeine，多实例部署需迁移到 Redis。
- 管理端暂未提供新闻下线/编辑界面，可扩展 `sys_audit_log` + `news.status`。
- 图片本地化占用磁盘（当前约 54 MB）；生产可接对象存储与定期清理。

## 10. 课程提交说明

- 实验报告按模板第三、四部分撰写，配图取自 `docs/shots`。
- 视频演示建议顺序：首页/详情 → 新闻源测试解析 → 新建抓取 → 任务详情实时进度 → 线程池监控 → 取消/续爬 → 收藏/搜索。
- 源代码、SQL、文档与运行说明均在本目录；`backend/data`、`frontend/node_modules` 等运行期产物已在 `.gitignore` 中排除。
