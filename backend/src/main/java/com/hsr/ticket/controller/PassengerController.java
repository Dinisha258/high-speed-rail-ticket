package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.domain.Passenger;
import com.hsr.ticket.service.PassengerService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 常用乘车人接口。
 */
@RestController
@RequestMapping("/api/passengers")
public class PassengerController {

    private final PassengerService passengerService;

    public PassengerController(PassengerService passengerService) {
        this.passengerService = passengerService;
    }

    @GetMapping
    public ApiResponse<List<Passenger>> list() {
        return ApiResponse.ok(passengerService.list());
    }

    @PostMapping
    public ApiResponse<Passenger> create(@Valid @RequestBody Passenger passenger) {
        return ApiResponse.ok("新增成功", passengerService.create(passenger));
    }

    @PutMapping("/{id}")
    public ApiResponse<Passenger> update(@PathVariable Long id, @RequestBody Passenger passenger) {
        return ApiResponse.ok("修改成功", passengerService.update(id, passenger));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        passengerService.delete(id);
        return ApiResponse.ok();
    }
}