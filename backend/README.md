# backend — Spring Boot 3 + MyBatis-Plus

## 当前状态

| 部分 | 负责人 | 状态 |
|---|---|---|
| `common/` 公共层（统一响应、错误码、JWT、拦截器、鉴权注解） | A | ✅ 完成 |
| 7 张表的 DDL、实体、Mapper | A | ✅ 完成 |
| 模块① 账号权限（注册/登录/退出/me/改资料） | A | ✅ 完成 |
| 模块④ 评论、楼中楼、点赞 | A | ✅ 完成 |
| 模块⑤ 管理（分区/删帖删评/禁言/用户列表） | A | ✅ 完成 |
| 模块② 分区与发帖 | C | ✅ 分区列表、帖子 CRUD、标签绑定 |
| 模块③ 标签与检索 | C | ✅ 热门标签、标签聚合、组合检索 |
| 接口测试（H2，不依赖 Docker） | A / C | ✅ 4 个测试类，36 个用例 |

交接细节见 [../docs/handoff-a.md](../docs/handoff-a.md)，契约以 [../docs/api-design.md](../docs/api-design.md) 为准。

## 环境要求

- JDK 17+（Spring Boot 3 要求，JDK 8 跑不了）
- Maven 3.9+
- Docker（可选，用来起 MySQL；跑测试不需要）

## 本地启动

```bash
# 1) 起数据库（或直接用本机 MySQL 8）
docker compose up -d mysql

# 2) 起后端
cd backend
mvn spring-boot:run        # http://localhost:8080/api
```

如果 Windows 下 `spring-boot:run` 报主类找不到，可在 `backend` 目录用 `mvn package` 后执行
`java -jar target/backend-0.1.0.jar`。

MySQL 首次初始化时会执行 `db/03-post-created-index.sql`。已有数据库可用
`SHOW INDEX FROM t_post WHERE Key_name = 'idx_post_created';` 检查，缺少时对 `tagforum` 库执行该脚本一次。

首次启动会自动创建管理员账号 `admin` / `admin123`
（配置项 `tagforum.admin.*`，**演示前务必改密码**）。

## 跑测试

```bash
mvn test
```

测试用 H2 内存库（`MODE=MySQL`）+ MockMvc，**不需要 Docker/MySQL**：

| 测试类 | 覆盖 |
|---|---|
| `AuthFlowTest` | 注册、登录、me、改昵称/密码、重复用户名、未登录、用户名字符与密码长度校验 |
| `CommentFlowTest` | 发评论、楼中楼、一级楼层分页与评论总数、跨页点赞统计、点赞 toggle、游客视角、级联删除、越权、计数 |
| `AdminFlowTest` | 权限拦截、分区增删改、限时转永久禁言、解禁后清空截止时间、禁言后旧 token 不能发言、删他人评论、删帖级联、用户搜索 |
| `ContentFlowTest` | 分区与发帖闭环、标签与检索、分页和排序、浏览计数、权限与删帖清理 |

## 目录结构

```
backend/
├─ pom.xml
└─ src/main/
   ├─ java/com/tagforum/backend/
   │  ├─ BackendApplication.java   # @MapperScan
   │  ├─ common/                   # ApiResponse/ErrorCode/BizException/JwtUtil
   │  │                            # CurrentUser/LoginInterceptor/annotation*
   │  ├─ config/                   # Password/MybatisPlus/WebMvc/AdminAccountInitializer
   │  ├─ entity/  mapper/          # 7 张表（共享底座，别再另建）
   │  ├─ dto/                      # 请求体与 VO（record）
   │  ├─ service/                  # AuthService/CommentService/AdminService
   │  └─ controller/               # Auth/User/Comment/Admin
   └─ resources/
      ├─ application.yml
      └─ db/
         ├─ 01-schema.sql          # 建表（A 维护）
         ├─ 02-seed.sql            # 种子数据（C 维护）
         └─ 03-post-created-index.sql  # 全站最新列表索引
```

## 关键依赖

- `spring-boot-starter-web`、`spring-boot-starter-validation`
- `mybatis-plus-spring-boot3-starter` 3.5.7
- `mysql-connector-j`
- `io.jsonwebtoken:jjwt` 0.12.6
- `spring-security-crypto`（只用于 BCrypt）
- 测试：`spring-boot-starter-test` + `h2`

## 写业务代码的约定（务必遵守）

```java
@RestController
@RequestMapping("/posts")           // 不要再写 /api，context-path 已经是 /api
public class PostController {

    @PostMapping
    @RequireLogin                    // 未登录 40101
    @RequireNotMuted                 // 禁言中 40302 ← 发帖必须加，否则禁言无效
    public ApiResponse<PostVO> create(@Valid @RequestBody CreatePostReq req) {
        return ApiResponse.ok(postService.create(req));
    }
}
```

- 当前登录用户：`CurrentUser.requireId()` / `CurrentUser.get()`，**不要自己解析 token**。
- 出错：`throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在")`，不要自己拼响应。
- 通用分页使用 `PageVO.of(list, total, page, size)`。帖子评论使用 `CommentPageVO`，`total` 统计全部评论，`rootTotal` 统计一级楼层。
- 表结构改动先找 A（DDL 是所有人的上游）。
