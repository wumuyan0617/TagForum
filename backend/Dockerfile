# syntax=docker/dockerfile:1
# TagForum 后端镜像：多阶段构建（Maven 构建 → JRE 17 运行）
# 用法：docker build -t tagforum/backend ./backend

# ---------- 构建阶段 ----------
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build

# 先只拷贝 pom 并预拉依赖，源码改动时可复用依赖层缓存
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -DskipTests package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:17-jre
WORKDIR /app

ENV TZ=Asia/Shanghai \
    JAVA_OPTS=""

# 只拷贝可执行 jar（排除 .jar.original）
COPY --from=build /build/target/backend-*.jar /app/app.jar

EXPOSE 8080

# 通过 JAVA_OPTS 可在 compose/env 里调 JVM 参数，默认空
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
