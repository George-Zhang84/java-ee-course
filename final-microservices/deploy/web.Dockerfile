# =============================================================================
# 前端镜像：node:24-alpine 构建 Vue3 + Vite，nginx:alpine 托管 + 反代网关
#
# 构建（由 compose 自动完成）：
#   docker build -f deploy/web.Dockerfile -t trade-web:1.0.0 .
#
# 注意：构建上下文是项目根目录（compose 里 context: ..），
# 所以下面所有 COPY 路径都带 frontend/ 前缀，deploy/nginx.conf 也带 deploy/ 前缀。
# =============================================================================

# ---------- 阶段 1：构建 dist ----------
FROM node:24-alpine AS build

WORKDIR /app

# npm 镜像可覆盖：docker compose build web --build-arg NPM_REGISTRY=https://registry.npmmirror.com
ARG NPM_REGISTRY=https://registry.npmjs.org

# 只 COPY 依赖清单，先装依赖再拷源码 —— 源码改动时可复用 npm ci 这一层缓存
COPY frontend/package.json frontend/package-lock.json ./

# 国内网络建议改用 npmmirror，否则拉 element-plus / echarts 会很慢
RUN npm config set registry "$NPM_REGISTRY" \
    && npm ci --no-audit --no-fund

# 白名单式拷贝：不把宿主机 frontend/node_modules 带进来
#（Windows 下那些 .node 原生二进制在 alpine 里跑不起来，且会覆盖刚装好的依赖）
COPY frontend/index.html frontend/vite.config.js ./
COPY frontend/src ./src

RUN npm run build

# ---------- 阶段 2：nginx 托管 ----------
FROM nginx:alpine

ENV TZ=Asia/Shanghai

# 覆盖默认站点配置：静态文件 + /api、/uploads 反代 gateway:8080
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
