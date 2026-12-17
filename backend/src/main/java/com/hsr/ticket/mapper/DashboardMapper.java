package com.hsr.ticket.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 运营看板统计查询。
 */
@Mapper
public interface DashboardMapper {

    /** 当日销售额（已支付 + 已完成）。 */
    @Select("""
            SELECT IFNULL(SUM(total_amount), 0) FROM ticket_order
            WHERE status IN ('PAID','COMPLETED') AND DATE(paid_at) = CURDATE()
            """)
    BigDecimal todaySales();

    /** 当日成交订单数。 */
    @Select("""
            SELECT COUNT(*) FROM ticket_order
            WHERE status IN ('PAID','COMPLETED') AND DATE(paid_at) = CURDATE()
            """)
    int todayOrderCount();

    @Select("SELECT COUNT(*) FROM ticket_order WHERE status = 'PENDING_PAY'")
    int pendingOrderCount();

    @Select("SELECT COUNT(*) FROM ticket_order")
    int totalOrderCount();

    @Select("SELECT COUNT(*) FROM sys_user")
    int totalUserCount();

    @Select("SELECT COUNT(*) FROM ticket WHERE status = 'USED'")
    int checkedTicketCount();

    /** 近 7 日销售趋势。 */
    @Select("""
            SELECT DATE(paid_at) AS d, COUNT(*) AS cnt, IFNULL(SUM(total_amount), 0) AS amount
            FROM ticket_order
            WHERE status IN ('PAID','COMPLETED') AND paid_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
            GROUP BY DATE(paid_at)
            ORDER BY d
            """)
    List<Map<String, Object>> salesTrend();

    /** 热门线路 TOP5。 */
    @Select("""
            SELECT sf.name AS fromStation, st.name AS toStation,
                   COUNT(*) AS cnt, IFNULL(SUM(o.total_amount), 0) AS amount
            FROM ticket_order o
            JOIN station sf ON sf.id = o.from_station_id
            JOIN station st ON st.id = o.to_station_id
            WHERE o.status IN ('PAID','COMPLETED')
            GROUP BY sf.name, st.name
            ORDER BY cnt DESC
            LIMIT 5
            """)
    List<Map<String, Object>> topRoutes();

    /**
     * 上座率热力图：各车次在未来 7 天的座位区间利用率。
     *
     * <p>利用率 = Σ(占用区间长度) / (座位数 × 站间段数)，区间复用的意义直接体现在这个指标上。
     */
    @Select("""
            SELECT t.train_no AS trainNo,
                   o.travel_date AS travelDate,
                   SUM(o.to_seq - o.from_seq) AS usedIntervals,
                   (SELECT COUNT(*) FROM seat s WHERE s.train_id = t.id) AS seatCount,
                   (SELECT COUNT(*) - 1 FROM train_stop ts WHERE ts.train_id = t.id) AS intervalCount
            FROM ticket_order o
            JOIN train t ON t.id = o.train_id
            WHERE o.status IN ('PAID','COMPLETED')
              AND o.travel_date BETWEEN CURDATE() AND DATE_ADD(CURDATE(), INTERVAL 6 DAY)
            GROUP BY t.id, t.train_no, o.travel_date
            ORDER BY o.travel_date, t.train_no
            """)
    List<Map<String, Object>> occupancyHeatmap();

    /** 各席别销量占比。 */
    @Select("""
            SELECT stp.name AS seatTypeName, COUNT(*) AS cnt, IFNULL(SUM(o.total_amount), 0) AS amount
            FROM ticket_order o JOIN seat_type stp ON stp.id = o.seat_type_id
            WHERE o.status IN ('PAID','COMPLETED')
            GROUP BY stp.name
            ORDER BY cnt DESC
            """)
    List<Map<String, Object>> seatTypeShare();

    /** 退票统计。 */
    @Select("""
            SELECT COUNT(*) AS cnt, IFNULL(SUM(fee), 0) AS feeAmount, IFNULL(SUM(refund_amount), 0) AS refundAmount
            FROM refund_record
            """)
    Map<String, Object> refundSummary();

    /** 某车次某日的区间占用明细（甘特图）。 */
    @Select("""
            SELECT g.travel_date AS travelDate, COUNT(*) AS segCount
            FROM seat_segment g
            WHERE g.status = 'VALID'
            GROUP BY g.travel_date
            ORDER BY g.travel_date
            """)
    List<Map<String, Object>> segmentByDate();
}