# backend — Spring Boot 3 + MyBatis-Plus

> 起步骨架占位。代码在第 1 周由成员 C 初始化、A 定分层。

## 初始化方式（任选其一）

**用 Spring Initializr 命令行：**
```bash
cd backend
curl -s https://start.spring.io/starter.zip \
  -d type=maven-project -d language=java -d javaVersion=17 \
  -d bootVersion=3.3.0 \
  -d groupId=com.tagforum -d artifactId=backend -d name=backend \
  -d dependencies=web,mybatis,mysql,validation \
  -o starter.zip && unzip starter.zip && rm starter.zip
```

**或网页版**：https://start.spring.io → 选 Maven / Java 17 / Spring Boot 3.x，
依赖加 `Spring Web`、`MyBatis Framework`、`MySQL Driver`、`Validation`，解压到本目录。

## 计划目录结构

```
backend/
├─ pom.xml
├─ Dockerfile
└─ src/main/
   ├─ java/com/tagforum/backend/
   │  ├─ BackendApplication.java
   │  ├─ controller/   # Auth/Section/Post/Tag/Search/Comment/Admin
   │  ├─ service/
   │  ├─ mapper/
   │  ├─ entity/       # User/Section/Post/Tag/PostTag/Comment/CommentLike
   │  ├─ dto/
   │  ├─ common/       # ApiResponse/错误码/全局异常/JWT/拦截器
   │  └─ config/       # CORS/MyBatisPlus/拦截器注册
   └─ resources/
      ├─ application.yml
      └─ db/init.sql   # 库表 + 种子数据（见 docs/database-design.md）
```

## 关键依赖（pom.xml）

- `spring-boot-starter-web`、`spring-boot-starter-validation`
- `mybatis-plus-spring-boot3-starter`
- `mysql-connector-j`
- `io.jsonwebtoken:jjwt`（JWT）
- `org.springframework.security:spring-security-crypto`（BCrypt 密码哈希，可选整包 security）
- 可选 `spring-boot-starter-test`、`lombok`

## 配置要点（application.yml）

- `server.servlet.context-path: /api`
- 数据源读环境变量（docker-compose.yml 已注入 `SPRING_DATASOURCE_*`）
- 本地开发把真实口令放 `application-local.yml`（已 gitignore）

## 启动

```bash
mvn spring-boot:run        # http://localhost:8080/api
```

接口清单见 [../docs/api-design.md](../docs/api-design.md)，分层与安全约定见 [../docs/architecture.md](../docs/architecture.md)。
