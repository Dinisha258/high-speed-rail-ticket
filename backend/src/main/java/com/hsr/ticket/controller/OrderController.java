package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.common.PageResult;
import com.hsr.ticket.dto.ChangeOrderReq;
import com.hsr.ticket.dto.CreateOrderReq;
import com.hsr.ticket.dto.OrderDetailResp;
import com.hsr.ticket.dto.OrderRow;
import com.hsr.ticket.service.OrderService;
import com.hsr.ticket.service.RefundService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * 订单接口：下单、支付、取消、退票、改签、查询。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final RefundService refundService;

    public OrderController(OrderService orderService, RefundService refundService) {
        this.orderService = orderService;
        this.refundService = refundService;
    }

    /** 下单。 */
    @PostMapping
    public ApiResponse<OrderDetailResp> create(@Valid @RequestBody CreateOrderReq req) {
        return ApiResponse.ok("下单成功，请在 15 分钟内完成支付", orderService.create(req));
    }

    /** 支付（模拟）。 */
    @PostMapping("/{id}/pay")
    public ApiResponse<OrderDetailResp> pay(@PathVariable Long id,
                                            @RequestBody(required = false) Map<String, String> body) {
        String method = body == null ? "MOCK" : body.getOrDefault("method", "MOCK");
        return ApiResponse.ok("支付成功，已出票", orderService.pay(id, method));
    }

    /** 取消待支付订单。 */
    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return ApiResponse.ok("订单已取消", null);
    }

    /** 退票。 */
    @PostMapping("/{id}/refund")
    public ApiResponse<Map<String, Object>> refund(@PathVariable Long id) {
        return ApiResponse.ok("退票成功", refundService.refund(id));
    }

    /** 改签。 */
    @PostMapping("/change")
    public ApiResponse<OrderDetailResp> change(@Valid @RequestBody ChangeOrderReq req) {
        return ApiResponse.ok("改签成功", refundService.change(req));
    }

    /** 订单列表（按时间、状态筛选）。 */
    @GetMapping
    public ApiResponse<PageResult<OrderRow>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(orderService.list(page, size, status, startDate, endDate, keyword));
    }

    /** 订单详情。 */
    @GetMapping("/{id}")
    public ApiResponse<OrderDetailResp> detail(@PathVariable Long id) {
        return ApiResponse.ok(orderService.detail(id));
    }
}