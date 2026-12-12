# 校园二手商品交易微服务平台

《Java 企业级应用》期末设计：在实验四单体系统（Spring Boot 3.3.5 + Vue3 + MySQL 单库）基础上，
改造为「1 个 API 网关 + 7 个业务服务 + 1 个公共模块」的分布式微服务架构。

## 架构一览

| 服务 | 端口 | 数据 | 职责 |
|---|---|---|---|
| gateway | 8080 | 无（Redis 黑名单） | 路由、JWT 校验、身份注入、内部签名、CORS、限流、traceId |
| auth | 8101 | user_db | 登录、注册、改密、退出、令牌签发 |
| user | 8102 | user_db | 用户、角色权限、审计、登录日志、看板聚合 |
| product | 8103 | product_db | 商品、分类、收藏、审核、浏览计数、内部锁定接口 |
| order | 8104 | order_db | 下单、支付编排、发货收货、取消、议价、评价、outbox |
| file | 8105 | 本地磁盘 | 上传、静态访问、删除 |
| wallet | 8106 | wallet_db | 账户、充值、流水、幂等扣款/入账 |
| notify | 8107 | notify_db | 站内消息、未读数、事件幂等消费 |

技术栈：Spring Boot 3.3.5 / Spring Cloud 2023.0.3 / Spring Cloud Alibaba 2023.0.3.2 / Nacos 2.3.2 /
OpenFeign / Sentinel / MyBatis-Plus 3.5.9 / MySQL 8 / Redis 7 / JDK 21；前端 Vue3 + Vite + Element Plus。

## 快速开始

```powershell
# 0. 前置：JDK 21、Maven 3.9、Docker（MySQL / Redis / Nacos 三个容器）
$env:JAVA_HOME='F:\Java\ms-21.0.12.1'

# 1. 建库建表（顺序不可调换）
#    00-create-databases -> 10/11 user -> 20/21 product -> 30/31 wallet -> 40/41 order -> 50/51 notify

# 2. 打包并启动
mvn -o -DskipTests package
powershell -File scripts\start-local.ps1
Start-Sleep -Seconds 50
powershell -File scripts\status.ps1        # 8 个端口 UP + Nacos 8 个服务

# 3. 回归（12 个脚本，含故障演练）
powershell -File scripts\run-all.ps1
powershell -File scripts\drill-b7.ps1

# 4. 前端
cd frontend; npm install; npm run dev      # http://localhost:5173
```

演示账号（密码均 `123456`）：`admin` / `manager` / `buyer1` / `buyer2` / `seller1` / `seller2`。

## 目录说明

```
final-microservices/
├── pom.xml              父工程（版本矩阵在此锁定）
├── common/              统一响应、错误码、JWT、HMAC 内部签名、traceId、权限拦截器
├── gateway/             路由 + 鉴权过滤器 + 限流 + CORS
├── auth|user|product|order|wallet|notify|file/   七个业务服务
├── frontend/            Vue3 单页应用（与实验四一致，仅余额来源改为查钱包）
├── sql/                 5 个 schema、20 张表、演示数据（按序号顺序执行）
├── scripts/             启动/停止/状态/12 个回归/故障演练/源码打包
├── deploy/              docker-compose 一键部署（MySQL/Redis/Nacos/8 服务/nginx）
└── docs/                00-微服务改造方案、01-进度与交接
```

## 关键设计

- **信任链**：只有网关解析 JWT，向下游注入 `X-User-Id` 等身份头 + HMAC-SHA256 签名；
  下游 `IdentityContextFilter` 验签后才认身份，`/internal/**` 无签名一律 401。
- **分布式事务**：本地消息表（outbox）+ 定时补偿 + 幂等消费，不用 Seata；
  选型对比见 `docs/00-微服务改造方案.md`。
- **幂等**：扣款/入账/退款用 `orderNo:动作`，通知用 `outboxEventId:userId`，
  全部由数据库唯一索引裁决。
- **状态机**：订单、商品、报价单的状态流转全部是 `UPDATE ... WHERE status=?` 条件更新。

更多细节见 `docs/`。
