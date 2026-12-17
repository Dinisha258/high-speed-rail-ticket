package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.dto.TicketRow;
import com.hsr.ticket.service.TicketService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 车票接口：我的车票、电子客票二维码。
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> myTickets(@RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        List<TicketRow> rows = ticketService.myTickets(page, size);
        return ApiResponse.ok(Map.of(
                "total", ticketService.countMyTickets(),
                "page", page,
                "size", size,
                "records", rows
        ));
    }

    /** 单张车票详情（含可用于生成二维码的签名）。 */
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        TicketRow row = ticketService.detail(id);
        String payload = String.format(
                "{\"t\":\"%s\",\"s\":\"%s\",\"d\":\"%s\",\"seat\":\"%s\",\"carriage\":\"%s\",\"no\":\"%s\",\"from\":\"%s\",\"to\":\"%s\",\"name\":\"%s\"}",
                row.getTicketNo(), row.getQrSign(), row.getTravelDate(),
                row.getSeatId(), row.getCarriageNo(), row.getSeatNo(),
                row.getFromStationName(), row.getToStationName(), row.getPassengerName());
        return ApiResponse.ok(Map.of("ticket", row, "qrPayload", payload));
    }
}