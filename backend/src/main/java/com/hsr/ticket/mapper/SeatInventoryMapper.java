package com.hsr.ticket.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

/**
 * 座位库存锚点行 —— 并发控制的落点。
 *
 * <h3>为什么需要这张表</h3>
 * <p>InnoDB 的行锁只能锁「已经存在的行」。如果某座位某天还没有任何记录，
 * 直接 {@code SELECT ... FOR UPDATE} 会锁不到任何行（只锁到间隙），
 * 两个事务就可能同时判定「无冲突」并各自插入重叠区间，造成超卖。
 *
 * <h3>为什么用 INSERT ... ON DUPLICATE KEY UPDATE</h3>
 * <p>早期实现用的是「{@code INSERT IGNORE} + {@code SELECT ... FOR UPDATE}」，
 * 压测中出现了死锁：{@code INSERT IGNORE} 命中重复键时只加<b>共享锁</b>，
 * 两个事务都拿到共享锁后再各自升级为排他锁，就会互相等待。
 * <p>改用 {@code INSERT ... ON DUPLICATE KEY UPDATE}（空更新版本号），
 * 无论行是否存在都直接取得<b>排他锁</b>并持有到事务结束，
 * 天然把「同一座位同一天」的所有下单串行化，且不会死锁升级。
 */
@Mapper
public interface SeatInventoryMapper {

    /**
     * 保证锚点行存在，并对它加排他锁（X 锁），持有到事务提交。
     *
     * <p>行不存在 → 插入并锁住新行；行已存在 → 命中重复键走 UPDATE 分支，
     * 对已存在的行加 X 锁，等前一个事务释放后继续。
     */
    @Insert("""
            INSERT INTO seat_inventory (seat_id, travel_date)
            VALUES (#{seatId}, #{travelDate})
            ON DUPLICATE KEY UPDATE version = version
            """)
    int lockRow(@Param("seatId") Long seatId, @Param("travelDate") LocalDate travelDate);

    @Update("""
            UPDATE seat_inventory SET version = version + 1, sold_count = sold_count + 1
            WHERE seat_id = #{seatId} AND travel_date = #{travelDate}
            """)
    int increaseVersion(@Param("seatId") Long seatId, @Param("travelDate") LocalDate travelDate);
}