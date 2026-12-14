package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.common.annotation.RequireLogin;
import com.tagforum.backend.dto.LoginReq;
import com.tagforum.backend.dto.LoginVO;
import com.tagforum.backend.dto.RegisterReq;
import com.tagforum.backend.dto.UserVO;
import com.tagforum.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 模块①：注册 / 登录 / 退出。 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<UserVO> register(@Valid @RequestBody RegisterReq req) {
        return ApiResponse.ok(authService.register(req));
    }

    @PostMapping("/login")
    public ApiResponse<LoginVO> login(@Valid @RequestBody LoginReq req) {
        return ApiResponse.ok(authService.login(req));
    }

    /** JWT 无状态，服务端无需清理，接口保留给前端统一调用。 */
    @PostMapping("/logout")
    @RequireLogin
    public ApiResponse<Void> logout() {
        authService.logout();
        return ApiResponse.ok();
    }
}
