# =============================================================================
# 通用业务服务镜像（8 个 Spring Boot 服务共用）
#
# 特点：
#   * 镜像里【不】包含 jar —— jar 由 docker-compose 以只读卷挂载到 /app/app.jar，
#     这样 `mvn package` 后只需重启容器即可更新服务，不必重建镜像。
#   * 单独运行本镜像时必须自己提供 /app/app.jar，否则 java 会报找不到文件。
#   * 非 root（app:app）运行；/app/uploads 预建好给 file 服务做上传目录。
#   * ENTRYPOINT 用 exec 形式，JVM 能收到 SIGTERM，`docker compose down` 可优雅停机。
#
# 构建（由 compose 自动完成）：
#   docker build -f deploy/Dockerfile -t trade-service:1.0.0 .
# =============================================================================
FROM eclipse-temurin:21-jre

# 时区必须写死：JDBC URL 里 connectionTimeZone=Asia/Shanghai，容器默认 UTC 会让
# 日志时间与数据库时间差 8 小时（订单超时扫描尤其容易踩）。
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    FILE_UPLOAD_DIR=/app/uploads

# 实测 eclipse-temurin:21-jre（Ubuntu 24.04 基础镜像）自带 /usr/bin/curl 与
# /usr/bin/wget，所以这里【不装任何包】，构建过程除了拉基础镜像完全离线。
# compose 的 healthcheck 正是用它访问 http://127.0.0.1:<port>/actuator/health。
# 若将来换成精简版基础镜像（如 *-jre-alpine / distroless），需要自行补 curl，
# 或把 healthcheck 换成 bash /dev/tcp 探测：
#   test: ["CMD-SHELL", "bash -c 'exec 3<>/dev/tcp/127.0.0.1/8101'"]
#
# 非 root 运行：groupadd/useradd 在该镜像中位于 /usr/sbin，可用。
RUN groupadd --system app \
    && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app/uploads \
    && chown -R app:app /app

WORKDIR /app

# 非 root 运行：即使 file 服务被攻破也拿不到宿主权限
USER app

# 端口由各服务 application.yml 固定（8080/8101..8107），这里只做文档性声明
EXPOSE 8080 8101 8102 8103 8104 8105 8106 8107

# compose 会用 command 整体覆盖这条命令以追加 -Xmx/-Xss 等参数；
# 不带参数直接 `docker run` 时走这条默认命令。
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
