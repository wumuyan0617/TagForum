package com.tagforum.backend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * TagForum 后端启动类。
 *
 * <p>接口前缀统一为 {@code /api}（见 application.yml 的 server.servlet.context-path），
 * 因此 Controller 上不要再重复写 /api。
 */
@SpringBootApplication
@MapperScan("com.tagforum.backend.mapper")
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
