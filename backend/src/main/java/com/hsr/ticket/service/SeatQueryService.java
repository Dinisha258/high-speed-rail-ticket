package com.hsr.ticket.service;

import com.hsr.ticket.domain.Seat;
import com.hsr.ticket.dto.SeatCell;
import com.hsr.ticket.dto.SeatCount;
import com.hsr.ticket.mapper.SeatMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 座位查询服务：区间余票、座位图、自动分座。
 *
 * <p>这里集中体现「同一座位不同区间可以重复卖」的判定逻辑：
 * 某座位在 [fromSeq, toSeq) 上可用的充要条件是——
 * 该座位当天不存在任何 VALID 区间与之相交。
 */
@Service
public class SeatQueryService {

    /** 余票展示封顶值：超过 20 张统一显示「有」 */
    public static final int AVAILABILITY_CAP = 20;

    private final SeatMapper seatMapper;

    public SeatQueryService(SeatMapper seatMapper) {
        this.seatMapper = seatMapper;
    }

    /** 某车次某区间各席别的余票。 */
    public Map<Long, Integer> availabilityByType(Long trainId, LocalDate travelDate,
                                                 Integer fromSeq, Integer toSeq) {
        List<SeatCount> list = seatMapper.countAvailableGroupByType(trainId, travelDate, fromSeq, toSeq);
        Map<Long, Integer> result = new HashMap<>();
        for (SeatCount sc : list) {
            result.put(sc.getSeatTypeId(), sc.getCnt() == null ? 0 : sc.getCnt());
        }
        return result;
    }

    /** 某车次某区间指定席别的余票数。 */
    public int countAvailable(Long trainId, LocalDate travelDate, Integer fromSeq,
                              Integer toSeq, Long seatTypeId) {
        return seatMapper.countAvailableSeats(trainId, travelDate, fromSeq, toSeq,
                seatTypeId, Integer.MAX_VALUE);
    }

    /**
     * 取该区间可用的座位（按车厢、座位号升序）。
     */
    public List<Seat> findAvailableSeats(Long trainId, LocalDate travelDate, Integer fromSeq,
                                         Integer toSeq, Long seatTypeId, int limit) {
        return seatMapper.findAvailableSeats(trainId, travelDate, fromSeq, toSeq, seatTypeId, limit);
    }

    /**
     * 自动分座：按座位偏好挑选一个区间不冲突的座位。
     *
     * <p>偏好 WINDOW（靠窗）/ AISLE（靠过道），无匹配则退化为序号最小的可用座位。
     *
     * @param excludeSeatIds 同一订单内已分配给其他乘客的座位，需要排除
     */
    public Seat autoPick(Long trainId, LocalDate travelDate, Integer fromSeq, Integer toSeq,
                         Long seatTypeId, String preference, java.util.Set<Long> excludeSeatIds) {
        // 多取一些候选，便于在偏好不满足时兜底
        List<Seat> candidates = seatMapper.findAvailableSeats(trainId, travelDate, fromSeq, toSeq,
                seatTypeId, AVAILABILITY_CAP + (excludeSeatIds == null ? 0 : excludeSeatIds.size()) + 1);
        if (candidates.isEmpty()) {
            return null;
        }
        Map<Long, Seat> byId = candidates.stream()
                .collect(Collectors.toMap(Seat::getId, Function.identity(), (a, b) -> a));

        // 排除本单已占用的座位
        if (excludeSeatIds != null && !excludeSeatIds.isEmpty()) {
            candidates = candidates.stream()
                    .filter(s -> !excludeSeatIds.contains(s.getId()))
                    .toList();
            if (candidates.isEmpty()) {
                return null;
            }
        }

        if (preference != null && !preference.isBlank()) {
            String pref = preference.toUpperCase();
            List<Seat> matched = candidates.stream()
                    .filter(s -> pref.equalsIgnoreCase(s.getPosition()))
                    .toList();
            if (!matched.isEmpty()) {
                return matched.get(0);
            }
        }
        return candidates.get(0);
    }

    /** 座位图（含占用标记）。 */
    public List<SeatCell> seatMap(Long trainId, LocalDate travelDate, Integer fromSeq,
                                  Integer toSeq, Long seatTypeId) {
        return seatMapper.findSeatMap(trainId, travelDate, fromSeq, toSeq, seatTypeId);
    }

    /** 按 carriages 分组，方便前端按车厢渲染。 */
    public Map<Integer, List<SeatCell>> seatMapByCarriage(Long trainId, LocalDate travelDate,
                                                          Integer fromSeq, Integer toSeq, Long seatTypeId) {
        return seatMap(trainId, travelDate, fromSeq, toSeq, seatTypeId).stream()
                .collect(Collectors.groupingBy(SeatCell::getCarriageNo,
                        java.util.TreeMap::new, Collectors.toList()));
    }
}