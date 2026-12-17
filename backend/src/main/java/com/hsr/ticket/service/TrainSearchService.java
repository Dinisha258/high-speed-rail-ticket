package com.hsr.ticket.service;

import com.hsr.ticket.common.BizException;
import com.hsr.ticket.domain.SeatType;
import com.hsr.ticket.dto.*;
import com.hsr.ticket.mapper.SeatTypeMapper;
import com.hsr.ticket.mapper.TrainMapper;
import com.hsr.ticket.mapper.TrainStopMapper;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 车票查询服务。
 */
@Service
public class TrainSearchService {

    private final TrainMapper trainMapper;
    private final TrainStopMapper stopMapper;
    private final SeatTypeMapper seatTypeMapper;
    private final PricingService pricingService;
    private final SeatQueryService seatQueryService;

    public TrainSearchService(TrainMapper trainMapper, TrainStopMapper stopMapper,
                              SeatTypeMapper seatTypeMapper, PricingService pricingService,
                              SeatQueryService seatQueryService) {
        this.trainMapper = trainMapper;
        this.stopMapper = stopMapper;
        this.seatTypeMapper = seatTypeMapper;
        this.pricingService = pricingService;
        this.seatQueryService = seatQueryService;
    }

    /**
     * 按「日期 + 出发站 + 到达站」查票。
     *
     * <p>每个车次返回三种席别的动态票价与区间余票。
     */
    public List<TrainSearchItem> search(Long fromStationId, Long toStationId, LocalDate travelDate) {
        if (fromStationId == null || toStationId == null) {
            throw new BizException("请选择出发站和到达站");
        }
        if (fromStationId.equals(toStationId)) {
            throw new BizException("出发站和到达站不能相同");
        }
        if (travelDate.isBefore(LocalDate.now())) {
            throw new BizException("乘车日期不能早于今天");
        }

        List<TrainScheduleRow> rows = trainMapper.searchSchedules(fromStationId, toStationId);
        List<SeatType> seatTypes = seatTypeMapper.findAll();
        List<TrainSearchItem> result = new ArrayList<>();

        for (TrainScheduleRow row : rows) {
            Map<Long, Integer> availability = seatQueryService.availabilityByType(
                    row.getTrainId(), travelDate, row.getFromSeq(), row.getToSeq());

            List<SeatOffer> offers = new ArrayList<>();
            for (SeatType st : seatTypes) {
                PriceDetail price = pricingService.quote(row.getDistanceKm(), st.getId(),
                        travelDate, row.getDepartTime());
                int available = availability.getOrDefault(st.getId(), 0);

                SeatOffer offer = new SeatOffer();
                offer.setSeatTypeId(st.getId());
                offer.setSeatTypeName(st.getName());
                offer.setSeatTypeCode(st.getCode());
                offer.setBasePrice(price.getBasePrice());
                offer.setFactor(price.getFactor());
                offer.setPrice(price.getFinalPrice());
                offer.setAvailable(available);
                offer.setDisplay(display(available));
                if (available > 0 && available < 10) {
                    offer.setHint("仅剩 " + available + " 张");
                }
                offers.add(offer);
            }

            TrainSearchItem item = new TrainSearchItem();
            item.setTrainId(row.getTrainId());
            item.setTrainNo(row.getTrainNo());
            item.setTrainType(row.getTrainType());
            item.setFromStationId(row.getFromStationId());
            item.setFromStationName(row.getFromStationName());
            item.setFromSeq(row.getFromSeq());
            item.setDepartTime(formatTime(row.getDepartTime()));
            item.setToStationId(row.getToStationId());
            item.setToStationName(row.getToStationName());
            item.setToSeq(row.getToSeq());
            item.setArriveTime(formatTime(row.getArriveTime()));
            item.setDistanceKm(row.getDistanceKm());
            item.setSeats(offers);
            fillDuration(item, row);
            result.add(item);
        }

        result.sort(Comparator.comparing(TrainSearchItem::getDepartTime));
        return result;
    }

    /** 余票展示文案。 */
    public static String display(int available) {
        if (available <= 0) {
            return "无";
        }
        if (available >= SeatQueryService.AVAILABILITY_CAP) {
            return "有";
        }
        return String.valueOf(available);
    }

    private void fillDuration(TrainSearchItem item, TrainScheduleRow row) {
        LocalTime dep = row.getDepartTime();
        LocalTime arr = row.getArriveTime();
        if (dep == null || arr == null) {
            item.setDuration("-");
            item.setCrossDay(false);
            return;
        }
        long minutes = Duration.between(dep, arr).toMinutes();
        boolean crossDay = minutes < 0;
        if (crossDay) {
            minutes += 24 * 60;
        }
        item.setCrossDay(crossDay);
        item.setDuration(String.format("%d小时%02d分", minutes / 60, minutes % 60));
    }

    private String formatTime(LocalTime time) {
        return time == null ? null : time.toString().substring(0, 5);
    }

    /** 车次途经站。 */
    public List<StopRow> stops(Long trainId) {
        return stopMapper.findRowsByTrainId(trainId);
    }

    /** 区间票价表：任意起终点组合的票价（延伸项）。 */
    public List<Map<String, Object>> intervalPriceTable(Long trainId) {
        List<TrainScheduleRow> intervals = trainMapper.findAllIntervals(trainId);
        List<SeatType> seatTypes = seatTypeMapper.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (TrainScheduleRow row : intervals) {
            List<Map<String, Object>> prices = new ArrayList<>();
            for (SeatType st : seatTypes) {
                PriceDetail p = pricingService.quote(row.getDistanceKm(), st.getId(),
                        LocalDate.now(), row.getDepartTime());
                prices.add(Map.of(
                        "seatTypeId", st.getId(),
                        "seatTypeName", st.getName(),
                        "price", p.getFinalPrice(),
                        "basePrice", p.getBasePrice()
                ));
            }
            out.add(Map.of(
                    "fromStationName", row.getFromStationName(),
                    "toStationName", row.getToStationName(),
                    "fromSeq", row.getFromSeq(),
                    "toSeq", row.getToSeq(),
                    "distanceKm", row.getDistanceKm(),
                    "departTime", formatTime(row.getDepartTime()),
                    "arriveTime", formatTime(row.getArriveTime()),
                    "prices", prices
            ));
        }
        return out;
    }
}