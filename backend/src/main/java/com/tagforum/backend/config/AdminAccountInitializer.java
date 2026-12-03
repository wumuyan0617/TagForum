package com.tagforum.backend.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tagforum.backend.common.AccountConst;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 首次启动时自动创建管理员账号。
 *
 * <p>为什么不用 init.sql 写死密码哈希：哈希需要真算一遍，写死容易过期、也容易泄露。
 * 这里用同一个 BCrypt 编码器在启动时生成，配 docker-compose 一键起即可演示管理功能。
 *
 * <p><b>演示前务必改掉默认密码</b>，或在配置里把 {@code tagforum.admin.init-enabled} 设为 false。
 */
@Component
@ConditionalOnProperty(name = "tagforum.admin.init-enabled", havingValue = "true", matchIfMissing = true)
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String nickname;

    public AdminAccountInitializer(UserMapper userMapper,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${tagforum.admin.username:admin}") String username,
                                   @Value("${tagforum.admin.password:admin123}") String password,
                                   @Value("${tagforum.admin.nickname:管理员}") String nickname) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
        this.nickname = nickname;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (exists != null && exists > 0) {
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setNickname(nickname);
        admin.setRole(AccountConst.ROLE_ADMIN);
        admin.setStatus(AccountConst.STATUS_NORMAL);
        admin.setCreatedAt(LocalDateTime.now());
        userMapper.insert(admin);
        log.warn("已创建管理员账号 [{}] / [{}]，演示前请修改密码", username, password);
    }
}
