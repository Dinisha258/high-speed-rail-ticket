package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.service.TicketService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟闸机接口。
 *
 * <p>无需登录令牌：闸机端用「票号 + HMAC 签名」自证，
 * 签名由服务端密钥生成，伪造者无法算出正确签名。
 */
@RestController
@RequestMapping("/api/gate")
public class GateController {

    private final TicketService ticketService;

    public GateController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    /**
     * 扫码进站：验签 + 状态校验 + 核销。
     */
    @PostMapping("/verify")
    public ApiResponse<Map<String, Object>> verify(@RequestBody Map<String, String> body) {
        String ticketNo = body.get("ticketNo");
        String sign = body.get("sign");
        if (ticketNo == null || ticketNo.isBlank()) {
            return ApiResponse.fail(400, "缺少车票号");
        }
        return ApiResponse.ok("核销成功", ticketService.verifyAndCheckin(ticketNo, sign));
    }
}