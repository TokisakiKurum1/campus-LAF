# =============================================================================
# 校园失物招领（campus-LAF）三阶段构建
#   Stage 1：Node 构建 Vue 前端，产出 frontend/dist
#   Stage 2：Maven 把前端产物塞进 Spring Boot 的 static/ 再打包 JAR
#   Stage 3：仅 JRE 的最小运行镜像（非 root 用户）
# 用法（在仓库根目录）：
#   docker compose up -d --build
# =============================================================================

# ---------- Stage 1：构建前端 ----------
FROM node:20-slim AS frontend

# 国内构建走 npmmirror，避免拉包超时；需要官方源时改这一行
ARG NPM_REGISTRY=https://registry.npmmirror.com

WORKDIR /build/frontend

# 先只拷依赖清单，利用镜像层缓存：源码改动不会触发重新 npm ci
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --registry=${NPM_REGISTRY}

# 再拷源码并构建，产物在 /build/frontend/dist
COPY frontend/ ./
RUN npm run build


# ---------- Stage 2：打包后端 JAR（同时把前端产物放进 static/） ----------
FROM maven:3.9-eclipse-temurin-21 AS backend

WORKDIR /build

# 先解析依赖，同样利用缓存；离线层可复用于后续源码变更
COPY backend/pom.xml ./
RUN mvn -B -ntp dependency:go-offline

# 后端源码（.dockerignore 已排除 target/ 与 static/，避免把本机产物带进来）
COPY backend/src ./src

# 关键一步：把 Stage 1 的 dist 复制到 Spring Boot 静态资源目录，
# 打包后 JAR 内即为 classpath:/static/，由 SpaForwardController 提供页面回退
COPY --from=frontend /build/frontend/dist ./src/main/resources/static

# 跳过测试：测试依赖 MySQL 测试库，容器构建阶段不连库；测试在 CI/本机跑
RUN mvn -B -ntp -DskipTests package

# 产物名由 pom.xml 决定，这里用通配定位唯一 JAR（排除 .original）
RUN cp target/campus-laf-backend-*.jar /build/app.jar


# ---------- Stage 3：运行镜像 ----------
FROM eclipse-temurin:21-jre

# 非 root 运行：应用被攻破时权限最小化；/app/uploads 留给数据卷挂载
RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app/uploads \
    && chown -R app:app /app

WORKDIR /app

COPY --from=backend /build/app.jar /app/app.jar

USER app

# 容器内固定监听 8080（对外映射由 compose 决定）
EXPOSE 8080

# 时区与 JVM 内存上限：容器里用 cgroup 限额的 75%，避免被 OOMKill
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=Asia/Shanghai"

# 默认参数可由 compose 的 command 追加覆盖（如关闭 dev 调试入口）
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar $@", "--"]
