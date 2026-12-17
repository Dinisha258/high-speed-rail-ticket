package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.domain.SysUser;
import com.hsr.ticket.dto.AuthResp;
import com.hsr.ticket.dto.LoginReq;
import com.hsr.ticket.dto.RegisterReq;
import com.hsr.ticket.mapper.UserMapper;
import com.hsr.ticket.util.JwtUtil;
import com.hsr.ticket.util.MaskUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

/**
 * 认证服务：注册、登录、当前用户。
 *
 * <p>密码使用 BCrypt 加盐哈希存储，数据库中绝不出现明文。
 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final LogService logService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserMapper userMapper, JwtUtil jwtUtil, LogService logService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.logService = logService;
    }

    @Transactional
    public AuthResp register(RegisterReq req) {
        if (userMapper.countByUsername(req.username()) > 0) {
            throw new BizException("用户名已被占用");
        }
        String hash = encoder.encode(req.password());
        SysUser user = new SysUser();
        user.setUsername(req.username());
        user.setPasswordHash(hash);
        user.setSalt(extractSalt(hash));
        user.setRole("PASSENGER");
        user.setRealName(req.realName());
        user.setIdCard(req.idCard());
        user.setPhone(req.phone());
        user.setStatus(1);
        userMapper.insert(user);

        logService.record(user.getId(), user.getUsername(), "REGISTER",
                "user:" + user.getId(), "注册用户 " + req.username(), true);
        return buildAuth(user);
    }

    public AuthResp login(LoginReq req) {
        SysUser user = userMapper.findByUsername(req.username());
        if (user == null || !encoder.matches(req.password(), user.getPasswordHash())) {
            logService.record(null, req.username(), "LOGIN", "user:" + req.username(),
                    "登录失败：用户名或密码错误", false);
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            logService.record(user.getId(), user.getUsername(), "LOGIN", "user:" + user.getId(),
                    "登录失败：账号已禁用", false);
            throw new BizException("账号已被禁用");
        }
        logService.record(user.getId(), user.getUsername(), "LOGIN",
                "user:" + user.getId(), "登录成功", true);
        return buildAuth(user);
    }

    public SysUser currentUser() {
        Long userId = AuthContext.requireUserId();
        SysUser user = userMapper.findById(userId);
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        user.setPasswordHash(null);
        user.setSalt(null);
        return user;
    }

    private AuthResp buildAuth(SysUser user) {
        String token = jwtUtil.create(user.getId(), user.getUsername(), user.getRole());
        return new AuthResp(token, user.getId(), user.getUsername(), user.getRole(),
                user.getRealName(), MaskUtil.idCard(user.getIdCard()), MaskUtil.phone(user.getPhone()));
    }

    /** 从 BCrypt 密文中取出盐段，仅为演示「加盐」这一点，校验时并不需要它。 */
    private String extractSalt(String hash) {
        String[] parts = hash.split("\\$");
        return parts.length >= 4 ? parts[3] : randomSalt();
    }

    private String randomSalt() {
        byte[] bytes = new byte[12];
        random.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}