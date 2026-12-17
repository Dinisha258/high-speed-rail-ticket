package com.hsr.ticket.controller;

import com.hsr.ticket.common.ApiResponse;
import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.domain.Passenger;
import com.hsr.ticket.domain.Train;
import com.hsr.ticket.dto.CreateOrderReq;
import com.hsr.ticket.dto.OrderDetailResp;
import com.hsr.ticket.dto.TrainScheduleRow;
import com.hsr.ticket.mapper.PassengerMapper;
import com.hsr.ticket.mapper.TrainMapper;
import com.hsr.ticket.mapper.TrainStopMapper;
import com.hsr.ticket.service.OrderService;
import com.hsr.ticket.service.SeatQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 演示辅助接口：一键生成「今日可检票」的车票，方便演示闸机核销。
 *
 * <p>真实系统不会有这种接口，仅用于课程演示时省去手动挑班次的麻烦。
 */
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final TrainMapper trainMapper;
    private final TrainStopMapper stopMapper;
    private final PassengerMapper passengerMapper;
    private final SeatQueryService seatQueryService;
    private final OrderService orderService;

    public DemoController(TrainMapper trainMapper, TrainStopMapper stopMapper,
                          PassengerMapper passengerMapper, SeatQueryService seatQueryService,
                          OrderService orderService) {
        this.trainMapper = trainMapper;
        this.stopMapper = stopMapper;
        this.passengerMapper = passengerMapper;
        this.seatQueryService = seatQueryService;
        this.orderService = orderService;
    }

    /**
     * 为当前用户购买一张「今天、尚未发车」的车票，用于闸机演示。
     */
    @PostMapping("/today-ticket")
    public ApiResponse<OrderDetailResp> todayTicket() {
        Long userId = AuthContext.requireUserId();
        List<Passenger> passengers = passengerMapper.findByUserId(userId);
        if (passengers.isEmpty()) {
            throw new BizException("请先添加常用乘车人");
        }
        Passenger passenger = passengers.get(0);

        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        List<Train> trains = trainMapper.findAll();

        for (Train train : trains) {
            var stops = stopMapper.findByTrainId(train.getId());
            if (stops.size() < 2) {
                continue;
            }
            var first = stops.get(0);
            var last = stops.get(stops.size() - 1);
            if (first.getDepartTime() == null || first.getDepartTime().isBefore(now)) {
                continue;
            }
            int available = seatQueryService.countAvailable(train.getId(), today,
                    first.getSeq(), last.getSeq(), 1L);
            if (available <= 0) {
                continue;
            }
            try {
                CreateOrderReq req = new CreateOrderReq(
                        train.getId(), today, first.getSeq(), last.getSeq(), 1L,
                        List.of(new CreateOrderReq.PassengerSpec(passenger.getId(), null, null, null, null)),
                        null);
                OrderDetailResp created = orderService.create(req);
                return ApiResponse.ok("已生成今日演示车票",
                        orderService.pay(created.getOrder().getId(), "MOCK"));
            } catch (Exception ignored) {
                // 换下一趟车继续尝试
            }
        }
        throw new BizException("今天已没有可购买的车次，无法生成演示车票");
    }
}