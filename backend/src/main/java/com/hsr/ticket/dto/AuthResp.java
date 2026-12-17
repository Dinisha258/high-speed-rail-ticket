package com.hsr.ticket.dto;

/**
 * 登录结果。
 */
public record AuthResp(
        String token,
        Long userId,
        String username,
        String role,
        String realName,
        String idCardMasked,
        String phoneMasked
) {
}