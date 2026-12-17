package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.domain.SysUser;
import com.hsr.ticket.dto.AuthResp;
import com.hsr.ticket.dto.LoginReq;
import com.hsr.ticket.dto.RegisterReq;
import com.hsr.ticket.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResp> register(@Valid @RequestBody RegisterReq req) {
        return ApiResponse.ok("注册成功", authService.register(req));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResp> login(@Valid @RequestBody LoginReq req) {
        return ApiResponse.ok("登录成功", authService.login(req));
    }

    @GetMapping("/me")
    public ApiResponse<SysUser> me() {
        return ApiResponse.ok(authService.currentUser());
    }
}