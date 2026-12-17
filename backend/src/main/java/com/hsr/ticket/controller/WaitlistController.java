package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.dto.WaitlistReq;
import com.hsr.ticket.dto.WaitlistRow;
import com.hsr.ticket.service.WaitlistService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 候补购票接口。
 */
@RestController
@RequestMapping("/api/waitlist")
public class WaitlistController {

    private final WaitlistService waitlistService;

    public WaitlistController(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    /** 登记候补。 */
    @PostMapping
    public ApiResponse<WaitlistRow> create(@Valid @RequestBody WaitlistReq req) {
        return ApiResponse.ok("候补登记成功，有票后系统将按顺序自动为您购票", waitlistService.create(req));
    }

    /** 我的候补。 */
    @GetMapping
    public ApiResponse<Map<String, Object>> list() {
        List<WaitlistRow> rows = waitlistService.myList();
        return ApiResponse.ok(Map.of("total", rows.size(), "records", rows));
    }

    /** 取消候补。 */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> cancel(@PathVariable Long id) {
        waitlistService.cancel(id);
        return ApiResponse.ok("候补已取消", null);
    }
}