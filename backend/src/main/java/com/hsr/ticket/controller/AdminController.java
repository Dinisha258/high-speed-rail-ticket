package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.common.PageResult;
import com.hsr.ticket.domain.OperationLog;
import com.hsr.ticket.domain.PricingRule;
import com.hsr.ticket.domain.SysUser;
import com.hsr.ticket.mapper.OperationLogMapper;
import com.hsr.ticket.mapper.PricingRuleMapper;
import com.hsr.ticket.mapper.UserMapper;
import com.hsr.ticket.service.DashboardService;
import com.hsr.ticket.util.MaskUtil;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 管理端接口：运营看板、座位甘特图、动态定价规则、操作日志。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final DashboardService dashboardService;
    private final PricingRuleMapper pricingRuleMapper;
    private final OperationLogMapper logMapper;
    private final UserMapper userMapper;

    public AdminController(DashboardService dashboardService, PricingRuleMapper pricingRuleMapper,
                           OperationLogMapper logMapper, UserMapper userMapper) {
        this.dashboardService = dashboardService;
        this.pricingRuleMapper = pricingRuleMapper;
        this.logMapper = logMapper;
        this.userMapper = userMapper;
    }

    // ------------------------- 看板 -------------------------

    @GetMapping("/dashboard/overview")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(dashboardService.overview());
    }

    @GetMapping("/dashboard/heatmap")
    public ApiResponse<List<Map<String, Object>>> heatmap() {
        return ApiResponse.ok(dashboardService.occupancyHeatmap());
    }

    @GetMapping("/dashboard/gantt")
    public ApiResponse<Map<String, Object>> gantt(
            @RequestParam Long trainId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(dashboardService.seatGantt(trainId, date));
    }

    @GetMapping("/dashboard/price-curve")
    public ApiResponse<List<Map<String, Object>>> priceCurve(
            @RequestParam Long trainId,
            @RequestParam Integer fromSeq,
            @RequestParam Integer toSeq,
            @RequestParam Long seatTypeId) {
        return ApiResponse.ok(dashboardService.priceCurve(trainId, fromSeq, toSeq, seatTypeId));
    }

    @GetMapping("/dashboard/seat-type-share")
    public ApiResponse<List<Map<String, Object>>> seatTypeShare() {
        return ApiResponse.ok(dashboardService.seatTypeShare());
    }

    // ------------------------- 动态定价规则 -------------------------

    @GetMapping("/pricing-rules")
    public ApiResponse<List<PricingRule>> pricingRules() {
        return ApiResponse.ok(pricingRuleMapper.findAll());
    }

    @PostMapping("/pricing-rules")
    public ApiResponse<PricingRule> createRule(@RequestBody PricingRule rule) {
        if (rule.getEnabled() == null) {
            rule.setEnabled(1);
        }
        if (rule.getPriority() == null) {
            rule.setPriority(0);
        }
        pricingRuleMapper.insert(rule);
        return ApiResponse.ok("规则已新增", rule);
    }

    @PutMapping("/pricing-rules/{id}")
    public ApiResponse<PricingRule> updateRule(@PathVariable Long id, @RequestBody PricingRule rule) {
        rule.setId(id);
        pricingRuleMapper.update(rule);
        return ApiResponse.ok("规则已更新", rule);
    }

    @DeleteMapping("/pricing-rules/{id}")
    public ApiResponse<Void> deleteRule(@PathVariable Long id) {
        pricingRuleMapper.delete(id);
        return ApiResponse.ok("规则已删除", null);
    }

    // ------------------------- 日志与用户 -------------------------

    @GetMapping("/logs")
    public ApiResponse<PageResult<OperationLog>> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long userId) {
        long total = logMapper.countPage(action, userId);
        List<OperationLog> rows = logMapper.findPage(action, userId, (page - 1) * size, size);
        return ApiResponse.ok(PageResult.of(total, page, size, rows));
    }

    @GetMapping("/users")
    public ApiResponse<List<SysUser>> users() {
        List<SysUser> users = userMapper.findAll();
        users.forEach(u -> {
            u.setIdCard(MaskUtil.idCard(u.getIdCard()));
            u.setPhone(MaskUtil.phone(u.getPhone()));
            u.setPasswordHash(null);
            u.setSalt(null);
        });
        return ApiResponse.ok(users);
    }
}