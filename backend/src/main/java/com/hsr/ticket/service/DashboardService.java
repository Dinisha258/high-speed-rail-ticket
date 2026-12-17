package com.hsr.ticket.service;

import com.hsr.ticket.dto.GanttRow;
import com.hsr.ticket.dto.StopRow;
import com.hsr.ticket.mapper.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * 运营数据看板服务。
 */
@Service
public class DashboardService {

    private final DashboardMapper dashboardMapper;
    private final RefundMapper refundMapper;
    private final WaitlistMapper waitlistMapper;
    private final SeatSegmentMapper segmentMapper;
    private final TrainStopMapper stopMapper;
    private final TrainMapper trainMapper;
    private final PricingService pricingService;

    public DashboardService(DashboardMapper dashboardMapper, RefundMapper refundMapper,
                            WaitlistMapper waitlistMapper, SeatSegmentMapper segmentMapper,
                            TrainStopMapper stopMapper, TrainMapper trainMapper,
                            PricingService pricingService) {
        this.dashboardMapper = dashboardMapper;
        this.refundMapper = refundMapper;
        this.waitlistMapper = waitlistMapper;
        this.segmentMapper = segmentMapper;
        this.stopMapper = stopMapper;
        this.trainMapper = trainMapper;
        this.pricingService = pricingService;
    }

    /** 概览指标。 */
    public Map<String, Object> overview() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("todaySales", dashboardMapper.todaySales());
        map.put("todayOrders", dashboardMapper.todayOrderCount());
        map.put("pendingOrders", dashboardMapper.pendingOrderCount());
        map.put("totalOrders", dashboardMapper.totalOrderCount());
        map.put("totalUsers", dashboardMapper.totalUserCount());
        map.put("checkedTickets", dashboardMapper.checkedTicketCount());
        map.put("waitingCount", waitlistMapper.countWaiting());
        map.put("todayRefundCount", refundMapper.countToday());
        map.put("todayRefundAmount", refundMapper.sumTodayRefund());
        map.put("todayRefundFee", refundMapper.sumTodayFee());
        map.put("salesTrend", dashboardMapper.salesTrend());
        map.put("topRoutes", dashboardMapper.topRoutes());
        map.put("seatTypeShare", dashboardMapper.seatTypeShare());
        return map;
    }

    public List<Map<String, Object>> salesTrend() {
        return dashboardMapper.salesTrend();
    }

    public List<Map<String, Object>> topRoutes() {
        return dashboardMapper.topRoutes();
    }

    /**
     * 上座率热力图：把原始统计换算成 0~1 的利用率。
     */
    public List<Map<String, Object>> occupancyHeatmap() {
        List<Map<String, Object>> raw = dashboardMapper.occupancyHeatmap();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            Number used = (Number) row.get("usedIntervals");
            Number seatCount = (Number) row.get("seatCount");
            Number intervalCount = (Number) row.get("intervalCount");
            double capacity = seatCount.doubleValue() * Math.max(1, intervalCount.doubleValue());
            double rate = capacity <= 0 ? 0 : used.doubleValue() / capacity;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("trainNo", row.get("trainNo"));
            item.put("travelDate", String.valueOf(row.get("travelDate")));
            item.put("usedIntervals", used);
            item.put("capacity", (long) capacity);
            item.put("rate", BigDecimal.valueOf(rate).setScale(4, RoundingMode.HALF_UP));
            item.put("percent", BigDecimal.valueOf(rate * 100).setScale(1, RoundingMode.HALF_UP));
            out.add(item);
        }
        return out;
    }

    public List<Map<String, Object>> seatTypeShare() {
        return dashboardMapper.seatTypeShare();
    }

    /**
     * 座位占用甘特图数据：X 轴站序，Y 轴座位，色块表示占用区间。
     */
    public Map<String, Object> seatGantt(Long trainId, LocalDate travelDate) {
        var train = trainMapper.findById(trainId);
        if (train == null) {
            throw new com.hsr.ticket.common.BizException("车次不存在");
        }
        List<StopRow> stops = stopMapper.findRowsByTrainId(trainId);
        List<GanttRow> rows = segmentMapper.findGanttData(trainId, travelDate);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("trainNo", train.getTrainNo());
        result.put("travelDate", travelDate.toString());
        result.put("stations", stops.stream().map(StopRow::getStationName).toList());
        result.put("seqs", stops.stream().map(StopRow::getSeq).toList());
        result.put("segments", rows);
        result.put("totalSeats", rows.stream().map(GanttRow::getSeatId).distinct().count());
        return result;
    }

    /**
     * 动态定价曲线：未来 30 天同一区间的价格系数。
     */
    public List<Map<String, Object>> priceCurve(Long trainId, Integer fromSeq, Integer toSeq, Long seatTypeId) {
        var schedule = trainMapper.findSchedule(trainId, fromSeq, toSeq);
        if (schedule == null) {
            throw new com.hsr.ticket.common.BizException("车次区间不存在");
        }
        List<Map<String, Object>> curve = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 30; i++) {
            LocalDate date = today.plusDays(i);
            var detail = pricingService.quote(schedule.getDistanceKm(), seatTypeId,
                    date, schedule.getDepartTime());
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", date.toString());
            point.put("daysBefore", i);
            point.put("factor", detail.getFactor());
            point.put("basePrice", detail.getBasePrice());
            point.put("price", detail.getFinalPrice());
            point.put("rules", detail.getAppliedRules());
            curve.add(point);
        }
        return curve;
    }
}