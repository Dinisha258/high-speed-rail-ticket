package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.domain.SeatType;
import com.hsr.ticket.domain.Station;
import com.hsr.ticket.domain.Train;
import com.hsr.ticket.dto.SeatCell;
import com.hsr.ticket.dto.StopRow;
import com.hsr.ticket.dto.TrainSearchItem;
import com.hsr.ticket.mapper.SeatTypeMapper;
import com.hsr.ticket.mapper.StationMapper;
import com.hsr.ticket.mapper.TrainMapper;
import com.hsr.ticket.service.AntiBrushService;
import com.hsr.ticket.service.SeatQueryService;
import com.hsr.ticket.service.TrainSearchService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 公开查询接口（无需登录，对齐 12306「查票不用登录」的体验）。
 */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final StationMapper stationMapper;
    private final TrainMapper trainMapper;
    private final SeatTypeMapper seatTypeMapper;
    private final TrainSearchService trainSearchService;
    private final SeatQueryService seatQueryService;
    private final AntiBrushService antiBrushService;

    public PublicController(StationMapper stationMapper, TrainMapper trainMapper,
                            SeatTypeMapper seatTypeMapper, TrainSearchService trainSearchService,
                            SeatQueryService seatQueryService, AntiBrushService antiBrushService) {
        this.stationMapper = stationMapper;
        this.trainMapper = trainMapper;
        this.seatTypeMapper = seatTypeMapper;
        this.trainSearchService = trainSearchService;
        this.seatQueryService = seatQueryService;
        this.antiBrushService = antiBrushService;
    }

    /** 车站列表（可按关键字搜索）。 */
    @GetMapping("/stations")
    public ApiResponse<List<Station>> stations(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(stationMapper.search(keyword));
    }

    /** 车次列表。 */
    @GetMapping("/trains")
    public ApiResponse<List<Train>> trains() {
        return ApiResponse.ok(trainMapper.findAll());
    }

    /** 席别列表。 */
    @GetMapping("/seat-types")
    public ApiResponse<List<SeatType>> seatTypes() {
        return ApiResponse.ok(seatTypeMapper.findAll());
    }

    /**
     * 查票：日期 + 出发站 + 到达站。
     */
    @GetMapping("/search")
    public ApiResponse<List<TrainSearchItem>> search(
            @RequestParam Long fromStationId,
            @RequestParam Long toStationId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(trainSearchService.search(fromStationId, toStationId, date));
    }

    /** 车次途经站。 */
    @GetMapping("/trains/{trainId}/stops")
    public ApiResponse<List<StopRow>> stops(@PathVariable Long trainId) {
        return ApiResponse.ok(trainSearchService.stops(trainId));
    }

    /** 区间票价表：任意起终点组合的票价。 */
    @GetMapping("/trains/{trainId}/price-table")
    public ApiResponse<List<Map<String, Object>>> priceTable(@PathVariable Long trainId) {
        return ApiResponse.ok(trainSearchService.intervalPriceTable(trainId));
    }

    /**
     * 座位图：某区间某席别的座位占用情况。
     */
    @GetMapping("/seat-map")
    public ApiResponse<Map<Integer, List<SeatCell>>> seatMap(
            @RequestParam Long trainId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam Integer fromSeq,
            @RequestParam Integer toSeq,
            @RequestParam Long seatTypeId) {
        return ApiResponse.ok(seatQueryService.seatMapByCarriage(trainId, date, fromSeq, toSeq, seatTypeId));
    }

    /** 数学验证码（被限流后使用）。 */
    @GetMapping("/captcha")
    public ApiResponse<Map<String, Object>> captcha() {
        return ApiResponse.ok(antiBrushService.generateCaptcha());
    }

    /** 健康检查。 */
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of("status", "UP", "time", java.time.LocalDateTime.now().toString()));
    }
}