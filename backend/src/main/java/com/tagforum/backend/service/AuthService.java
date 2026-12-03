package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tagforum.backend.common.AccountConst;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.CurrentUser;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.common.JwtUtil;
import com.tagforum.backend.dto.LoginReq;
import com.tagforum.backend.dto.LoginVO;
import com.tagforum.backend.dto.RegisterReq;
import com.tagforum.backend.dto.UpdateProfileReq;
import com.tagforum.backend.dto.UserVO;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 模块①：账号与权限。
 *
 * <p>安全要点：密码只存 BCrypt 哈希；登录失败不区分"用户不存在"和"密码错误"，
 * 避免被用来枚举用户名。
 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public UserVO register(RegisterReq req) {
        Long exists = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, req.username()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名已被占用");
        }
        User user = new User();
        user.setUsername(req.username());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setNickname(req.nickname());
        user.setRole(AccountConst.ROLE_USER);
        user.setStatus(AccountConst.STATUS_NORMAL);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return UserVO.of(user);
    }

    public LoginVO login(LoginReq req) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, req.username()));
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名或密码错误");
        }
        // 注意：禁言用户仍可登录（可以浏览），只是不能发帖/评论，由 @RequireNotMuted 拦截
        String token = jwtUtil.createToken(user.getId(), user.getRole());
        return new LoginVO(token, UserVO.of(user));
    }

    /**
     * 退出登录。JWT 无状态，服务端不维护会话，前端丢弃 token 即可。
     * 保留该接口是为了前端调用方便、也为将来做黑名单留位置。
     */
    public void logout() {
        // no-op
    }

    public UserVO me() {
        return UserVO.of(loadCurrent());
    }

    @Transactional
    public UserVO updateProfile(UpdateProfileReq req) {
        User user = loadCurrent();
        boolean changed = false;

        if (req.nickname() != null && !req.nickname().isBlank()) {
            user.setNickname(req.nickname());
            changed = true;
        }
        if (req.newPassword() != null && !req.newPassword().isBlank()) {
            if (req.oldPassword() == null
                    || !passwordEncoder.matches(req.oldPassword(), user.getPasswordHash())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "原密码不正确");
            }
            user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
            changed = true;
        }
        if (!changed) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有需要修改的内容");
        }
        userMapper.updateById(user);
        return UserVO.of(user);
    }

    private User loadCurrent() {
        User user = userMapper.selectById(CurrentUser.requireId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }
}
