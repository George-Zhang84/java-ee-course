# B9 部署套件 —— trade 微服务一键部署

本目录是 `final-microservices` 的**部署层**，不包含任何业务代码。它把 11 个进程（8 个 Spring Boot
服务 + MySQL + Redis + Nacos）和前端 nginx 编排成一个 `docker compose` 栈。

> 只改部署：本目录以外的 Java / 前端 / SQL / `scripts/` 回归脚本一律未改动。
> 服务端口、环境变量名、注册名都直接沿用 `application.yml` 与既有约定。

---

## 1. 目录内容

| 文件 | 用途 |
|---|---|
| `docker-compose.yml` | 12 个服务的编排：网络 `trade-net`、健康检查、`depends_on` 依赖顺序、jar 只读挂载、端口映射 |
| `Dockerfile` | 通用业务镜像 `eclipse-temurin:21-jre`（自带 curl/wget，无需装包）：建非 root 用户 `app`、预建 `/app/uploads`、`ENTRYPOINT java -jar /app/app.jar` |
| `web.Dockerfile` | 前端多阶段镜像：`node:24-alpine` 构建 `frontend/dist` → `nginx:alpine` 托管 |
| `nginx.conf` | nginx 站点配置：静态文件 + `/api`、`/uploads` 反代 `gateway:8080` + SPA 回退 |
| `.env.example` | 全部可覆盖变量与默认值 |
| `start-all.ps1` | 一键启动：构建 → `up -d` → 轮询 8 个端口 `/actuator/health`（最多 120s）→ 打印状态表 |
| `stop-all.ps1` | 一键停服：`docker compose down`，可选清库/删镜像 |
| `README.md` | 本手册 |

编排里多了一个 **`init-db`** 服务（一次性建库任务），它不属于业务服务：等 MySQL 健康后按固定顺序执行
`sql/` 下的 11 个脚本，成功后退出。原因见 [第 7 节](#7-设计说明为什么不用-docker-entrypoint-initdbd)。

---

## 2. 前置条件

| 项 | 要求 | 检查命令 |
|---|---|---|
| JDK | 21（与容器 `eclipse-temurin:21-jre` 对齐） | `java -version` |
| Maven | 3.8+，本机仓库已预热（离线构建） | `mvn -v` |
| Docker | Docker Desktop（Windows）或 Engine 24+ | `docker --version` |
| Docker Compose | v2 插件（需要 `depends_on.condition` / `service_completed_successfully`） | `docker compose version` |
| 空闲内存 | ≥ 3 GB（建议 4 GB；8 个 JVM 各 192~256m + MySQL + Nacos + Redis） | 任务管理器 / `docker info` |
| 磁盘 | ≥ 6 GB（镜像约 1.5 GB + MySQL 数据卷 + Maven 产物） | — |

Windows 额外要求：

1. Docker Desktop → Settings → Resources → **File sharing** 必须包含工程所在盘符（本项目在 `F:`），
   否则 `- ../order/target/order-1.0.0.jar:/app/app.jar:ro` 这类单文件挂载会失败或挂成空目录。
2. Docker Desktop → Settings → Resources → Memory 至少 **6 GB**（VM 上限 7.57 GB 时可用约 6.5 GB）。

**部署前先停掉本机直跑的 8 个 JVM**（`scripts\start-local.ps1` 起的那套），否则 8080/8101~8107 端口被占：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\stop-local.ps1
# 复核端口是否已空
8080,8101,8102,8103,8104,8105,8106,8107 | ForEach-Object {
    Get-NetTCPConnection -LocalPort $_ -State Listen -ErrorAction SilentlyContinue
}
```

---

## 3. 构建

### 3.1 打包 8 个可执行 jar

```powershell
cd F:\Code\java-ee-course\final-microservices
mvn -o -DskipTests package
```

产物（缺一个 compose 就起不来一个服务）：

```
gateway\target\gateway-1.0.0.jar
auth\target\auth-1.0.0.jar
user\target\user-1.0.0.jar
product\target\product-1.0.0.jar
order\target\order-1.0.0.jar
file\target\file-1.0.0.jar
wallet\target\wallet-1.0.0.jar
notify\target\notify-1.0.0.jar
```

校验（应为 8 行 OK）：

```powershell
'auth','user','product','order','file','wallet','notify','gateway' | ForEach-Object {
    $p = ".\$_\target\$_-1.0.0.jar"
    if (Test-Path $p) { "OK   $_" } else { "MISS $_" }
}
```

> `mvn -o` 是离线模式，要求本机 `~\.m2` 已有全部依赖；首次或依赖缺失时去掉 `-o`。

### 3.2 构建镜像

```powershell
cd deploy
docker compose build
```

- `trade-service:1.0.0`：8 个业务服务共用，镜像里**不含 jar**（jar 走挂载），构建很快。
- `trade-web:1.0.0`：需要联网 `npm ci`（拉 vue / element-plus / echarts）。国内建议：

```powershell
docker compose build web --build-arg NPM_REGISTRY=https://registry.npmmirror.com
```

首次还会拉取 `eclipse-temurin:21-jre`、`mysql:8.0`、`redis:7-alpine`、`nacos/nacos-server:v2.3.2`、
`node:24-alpine`、`nginx:alpine`，约 1.5 GB。

> 两个镜像的构建上下文都是**项目根目录**（`deploy/` 的上一级），因为 `web.Dockerfile` 要同时拿到
> `frontend/` 源码和 `deploy/nginx.conf`。`web.Dockerfile` 用白名单 COPY，不会把宿主机
> `frontend/node_modules` 和 `target/*.jar` 拷进镜像；但 BuildKit 仍会扫描上下文，首次构建会慢一些。

---

## 4. 一键启动 / 停止

```powershell
cd deploy

# 方式一：直接用 compose（前台看启动日志）
docker compose up -d

# 方式二：用封装脚本（构建 + 启动 + 轮询健康 + 状态表）
powershell -ExecutionPolicy Bypass -File .\start-all.ps1
```

`start-all.ps1` 输出示例：

```
[1/3] docker compose build ...
[2/3] docker compose up -d ...
[3/3] waiting for /actuator/health (max 120s) ...

Service   Port   Health   Detail
-------   ----   ------   ------
gateway   8080   UP       {"status":"UP"}
auth      8101   UP       {"status":"UP"}
...
```

停止：

```powershell
docker compose down                 # 停服，保留 mysql-data / redis-data 卷
powershell -ExecutionPolicy Bypass -File .\stop-all.ps1
```

---

## 5. 健康检查

```powershell
cd deploy

# 容器状态（healthy 才算真起来；starting 表示还在启动窗口内）
docker compose ps

# 8 个服务的 actuator
8080,8101,8102,8103,8104,8105,8106,8107 | ForEach-Object {
    try {
        $r = Invoke-RestMethod "http://127.0.0.1:$_/actuator/health" -TimeoutSec 3
        "$_  $($r.status)"
    } catch { "$_  DOWN ($($_.Exception.Message))" }
}

# 依赖中间件
docker compose exec mysql mysqladmin -uroot -p123456 ping
docker compose exec redis redis-cli ping
curl.exe -fsS http://127.0.0.1:8848/nacos/v1/console/health/readiness
```

浏览器验收：

| 地址 | 期望 |
|---|---|
| <http://localhost/> | 前端首页（校园二手交易平台） |
| <http://localhost:8080/actuator/health> | `{"status":"UP"}` |
| <http://localhost:8848/nacos/> | Nacos 控制台，服务列表里能看到 8 个 `trade-*` |
| <http://localhost/uploads/...> | 已上传的商品图（由网关转发到 file 服务） |

8 个服务注册名：`trade-gateway`、`trade-auth`、`trade-user`、`trade-product`、`trade-order`、
`trade-file`、`trade-wallet`、`trade-notify`。

---

## 6. 端口表

| 服务 | 容器端口 | 宿主机端口 | 说明 |
|---|---|---|---|
| mysql | 3306 | 3306 | 5 个 schema：`user_db` `product_db` `order_db` `wallet_db` `notify_db` |
| redis | 6379 | 6379 | 令牌黑名单 / 限流计数 |
| nacos | 8848 | 8848 | HTTP 控制台 + OpenAPI |
| nacos | 9848 | 9848 | 2.x 客户端 gRPC（**不映射会注册失败**） |
| gateway | 8080 | 8080 | 唯一对外 API 入口，`/actuator/health` 也在这个端口 |
| auth | 8101 | 8101 | 登录 / 注册 / 令牌 |
| user | 8102 | 8102 | 用户 / 角色 / 审计 |
| product | 8103 | 8103 | 商品 / 分类 / 收藏 |
| order | 8104 | 8104 | 订单 / 议价 / 评价 / outbox |
| file | 8105 | 8105 | 文件上传（宿主机 `uploads/`） |
| wallet | 8106 | 8106 | 钱包 / 流水 |
| notify | 8107 | 8107 | 站内消息 |
| web | 80 | 80（`WEB_PORT` 可改） | nginx：静态前端 + `/api`、`/uploads` 反代网关 |

端口都可用 `.env` 覆盖（`MYSQL_PORT`、`REDIS_PORT`、`NACOS_PORT`、`NACOS_GRPC_PORT`、`WEB_PORT`）；
业务端口与上表一致是硬约定（网关路由、nginx 反代、`scripts/` 里的冒烟脚本都按这套端口写死）。

---

## 7. 设计说明：为什么不用 `/docker-entrypoint-initdb.d/`

要求里给了"软链接方案"或"一次性 `init-db` 容器"二选一，这里选了**后者**，理由有三条（都已实测核对）：

1. **目录里多一个计划外脚本**：`sql/` 实际有 12 个文件，除了要求的 11 个，还有
   `99-reset-demo-data.sql`（自动化用例的演示数据复位脚本，会重置 6 个演示账号密码并删除 `flow*` 账号）。
   MySQL 官方镜像按**文件名字典序**执行，`99-` 排在最后，会被顺带执行 —— 部署时不该有这种副作用。
2. **失败不阻断**：官方镜像的 initdb 只在数据卷为空时跑一次，脚本报错后 mysqld 仍会继续启动，
   业务服务会带着半套表结构起来，日志里全是 `Table doesn't exist`。`init-db` 用
   `service_completed_successfully` 把建库失败变成硬失败，业务服务根本不会启动。
3. **顺序可审计 + 幂等**：11 个文件名硬编码在 compose 里（`00-create-databases` → `10-user-schema` →
   `11-user-data` → `20-product-schema` → `21-product-data` → `30-wallet-schema` → `31-wallet-data` →
   `40-order-schema` → `41-order-data` → `50-notify-schema` → `51-notify-data`），
   与要求完全一致；并且 `schema` 脚本用的是**裸 `CREATE TABLE`（没有 `IF NOT EXISTS`）**，
   所以 `init-db` 先查 `user_db.sys_user` 是否存在，已初始化就跳过，第二次 `up` 不会炸。

如果一定要用官方目录方式（例如本地开发时不在乎 99 脚本的副作用），把 `mysql.volumes` 加一行
`- ../sql:/docker-entrypoint-initdb.d/:ro` 并删掉 `init-db` 服务与各服务的 `init-db` 依赖即可。

其他设计取舍：

- **容器名**：没有写 `container_name`，交给 compose 生成 `trade-<service>-1`。
  这样不会和本机既有的 `mysql-rbac` / `redis-trade` / 独立 Nacos 容器**重名**，冲突只剩端口这一件事。
- **镜像只有一个**：8 个服务共用 `trade-service:1.0.0`，jar 通过只读卷挂载。改代码后
  `mvn package && docker compose restart auth` 即可，不用重建镜像。
- **不带 Sentinel Dashboard / Seata / Zipkin**：宿主机只剩约 3 GB 内存，这些组件每个至少 256~512 MB。
  网关的 `SENTINEL_DASHBOARD` 留空即不连 dashboard，规则走本地初始化，功能不受影响。
- **JVM 参数**：在 compose 的 `command` 里整体覆盖（`java -Xmx192m -Xss256k -XX:+UseSerialGC
  -XX:TieredStopAtLevel=1 -Duser.timezone=Asia/Shanghai -jar /app/app.jar`，gateway 用 256m）。
  `ENTRYPOINT` 是 `java -jar /app/app.jar`，若不覆盖，追加的参数会跑到 jar 名后面被当成程序参数。

---

## 8. 常见故障

### 8.1 Nacos 未就绪 → 服务注册失败 / 网关 503

**症状**

- 业务日志：`failed to req API:/nacos/v1/ns/instance/list`、`NacosException: server is DOWN`、
  `Client not connected, current status: STARTING`
- 网关卡：`503 Service Unavailable` / `Unable to find instance for trade-auth`
- Nacos 控制台里服务列表是空的

**原因**：Nacos 2.x 启动要 40~90 秒（JVM + 内嵌配置中心 + 鉴权初始化），业务服务抢跑了。

**处理**

```powershell
docker compose ps nacos                 # 必须 healthy 再往下看
docker compose logs -f --tail=100 nacos # 搜 "Nacos started successfully" / "Server is DOWN"
docker compose restart auth user product order file wallet notify gateway
```

排查要点：

- 9848 端口没映射或没监听时，客户端注册会一直重试 —— `docker compose port nacos 9848` 应返回 `0.0.0.0:9848`。
- Nacos 被 OOMKilled：`docker inspect --format '{{.State.OOMKilled}}' trade-nacos-1` 为 `true` 就调低
  `JVM_XMX`（已设 256m）或给 Docker VM 加内存。
- 鉴权：本编排 `NACOS_AUTH_ENABLE=false`；如果用了外部已开鉴权的 Nacos，需要在 `.env` 外补
  `NACOS_USERNAME` / `NACOS_PASSWORD`（`application.yml` 已支持这两个占位符）。
- 别在 Nacos 还没 healthy 时反复 `docker compose up` —— 会累积一堆 starting 容器。

### 8.2 端口冲突

**症状**：`Bind for 0.0.0.0:8080 failed: port is already allocated`、
`Error starting userland proxy: listen tcp4 0.0.0.0:8101: bind: address already in use`，
或 `docker compose ps` 里服务反复 restart。

**原因**：本机直跑的 8 个 JVM（`scripts\start-local.ps1`）占着 8080/8101~8107；或者既有的
`mysql-rbac`(3306) / `redis-trade`(6379) / 独立 Nacos(8848) 容器还在跑；IIS 也可能占 80。

**处理**

```powershell
# 谁占了端口
Get-NetTCPConnection -LocalPort 8080,8101,8102,8103,8104,8105,8106,8107,3306,6379,8848 -State Listen |
    Select-Object LocalPort, OwningProcess

# 停本机 JVM
powershell -ExecutionPolicy Bypass -File scripts\stop-local.ps1

# 停掉同名/同端口的旧容器
docker ps --format '{{.Names}}\t{{.Ports}}'
docker stop mysql-rbac redis-trade; docker rm mysql-rbac redis-trade
```

80 被占就把 `web` 换端口：`.env` 里 `WEB_PORT=8088`，浏览器改开 <http://localhost:8088/>。

### 8.3 内存不足

**症状**：容器莫名退出、`docker inspect` 的 `OOMKilled=true`、Docker Desktop 卡死、
`docker compose ps` 里服务 `Restarting`；事件日志里 `Out of memory: Killed process ... java`。

**原因**：8 个 JVM ×（192~256m heap + ~128m metaspace + 栈/直接内存）≈ 3.2 GB，再加 MySQL（~400 MB）、
Nacos（256m heap + 非堆）、nginx，峰值接近 Docker VM 上限。

**处理**

1. 关掉本机 IDE / 浏览器 / 本机直跑的 8 个 JVM（它们同时跑会直接翻倍）。
2. Docker Desktop → Settings → Resources → Memory 调到 6~7 GB。
3. 仍不够时按需起：`docker compose up -d mysql redis nacos init-db gateway auth product`
   （只验主链路），或把 compose 里 `-Xmx192m` 降到 `-Xmx160m`（注意 `scripts/start-local.ps1`
   的预算也是 192m，改完记得保持一致）。
4. 查内存实际占用：`docker stats --no-stream`。

### 8.4 jar 未构建 / 挂载失效

**症状**：容器起来就退，日志是
`Error: Unable to access jarfile /app/app.jar`，或 `no main manifest attribute`；
`docker compose ps` 显示 `Exited (1)`。

**原因**：`../<module>/target/<module>-1.0.0.jar` 不存在。Docker 对**不存在的挂载源**会静默创建空目录，
于是 `/app/app.jar` 变成目录，java 自然打不开。

**处理**

```powershell
mvn -o -DskipTests package

# 确认是文件不是目录，且不是 0 字节
Get-Item .\auth\target\auth-1.0.0.jar | Select-Object Name,Length,Mode

docker compose up -d --force-recreate auth
```

顺带检查：Windows 下 Docker Desktop 没共享 `F:` 盘时，挂载也会失败（表现为同一个错误）。

### 8.5 `init-db` 失败 → 业务服务全部不启动

**症状**：`docker compose ps` 里 `trade-init-db-1` 是 `Exited (1)`，其余业务服务根本没创建；
`docker compose logs init-db` 里有 `ERROR 1045`、`ERROR 2005`、`Duplicate entry` 等。

**处理**

```powershell
docker compose logs init-db

# 密码错（.env 里 MYSQL_ROOT_PASSWORD 与卷里旧密码不一致）→ 清库重来
docker compose down -v
docker compose up -d

# 手动执行某个脚本定位
docker compose exec -T mysql mysql -uroot -p123456 --default-character-set=utf8mb4 < ..\sql\20-product-schema.sql
```

注意：schema 脚本没有 `IF NOT EXISTS`，所以**不要**在已初始化的库上重复 `init-db`（编排里已做幂等跳过）。

### 8.6 前端镜像构建慢 / 失败

- `npm ci` 卡住或 `ETIMEDOUT`：加 `--build-arg NPM_REGISTRY=https://registry.npmmirror.com`。
- `Cannot find module ... .node` / `Exec format error`：说明宿主机 `frontend/node_modules` 被 COPY 进了
  镜像（Windows 的 esbuild 二进制在 alpine 里跑不了）。`web.Dockerfile` 已用白名单 COPY 规避，
  不要改成 `COPY frontend/ ./`。
- 构建完成后页面空白：`docker compose logs web` 看 nginx 是否启动；再确认 `dist` 里是 `index.html`
  而不是嵌套了一层 `dist/dist`。

### 8.7 上传 413 / 图片 404

- 413：nginx `client_max_body_size` 已调成 20m（与 `file` 服务的 `max-request-size` 对齐）。
- 404：`/uploads/**` 必须经网关转发到 `trade-file`；确认 `file` 服务 healthy 且宿主机 `uploads/`
  里有文件。Windows 挂载的目录对容器内 `app` 用户通常是可写的；Linux 上需 `chown -R 1000:1000 uploads`。

### 8.8 网关重启后前端 502

nginx 在启动时把 `gateway` 解析成 IP 并缓存。如果只是 `docker compose restart gateway`（IP 不变）没问题；
如果 `docker compose down && up` 重建了网络，需要一并重启 web：

```powershell
docker compose restart web
```

---

## 9. 停服 / 清库 / 重建

```powershell
cd deploy

# ---- 停服（保留数据卷，下次 up 数据还在，init-db 会跳过）----
docker compose stop
docker compose down

# ---- 清库（删 mysql-data / redis-data 卷，下次 up 重新跑 11 个 SQL 脚本）----
docker compose down -v

# ---- 连镜像一起删（换 jar 版本或改 Dockerfile 后重来）----
docker compose down -v --rmi local

# ---- 只重建某个服务（改了 jar）----
docker compose up -d --force-recreate --no-deps auth

# ---- 只看某个服务日志 ----
docker compose logs -f --tail=200 gateway

# ---- 进容器看配置 ----
docker compose exec gateway sh -c 'echo $NACOS_ADDR; echo $INTERNAL_SIGN_SECRET'
docker compose exec mysql mysql -uroot -p123456 -e 'SHOW DATABASES;'

# ---- 完整重来（推荐顺序）----
docker compose down -v
mvn -o -DskipTests package
docker compose build
docker compose up -d
```

`stop-all.ps1` 的对应用法：

```powershell
.\stop-all.ps1                    # docker compose down
.\stop-all.ps1 -RemoveVolumes     # docker compose down -v（清库）
.\stop-all.ps1 -RemoveImages      # 再加 --rmi local
```

---

## 10. 已知边界

- 本套件是**单机演示/答辩**部署：MySQL 单实例承载 5 个 schema，Nacos standalone 无持久化外置库，
  Redis 无密码、无哨兵。生产环境需要外置 MySQL、Nacos 集群、Redis 密码与 TLS。
- `JWT_SECRET` 与 `INTERNAL_SIGN_SECRET` 的默认值只能用于本地/课程环境，上线前必须在 `.env` 里换掉，
  且两处（网关 + 全部业务服务）必须一致。
- 本目录只做编排，不负责构建 jar，也不改 `scripts/` 下的回归脚本；冒烟脚本仍按宿主机端口访问
  `http://localhost:8080`，容器化后行为一致。
