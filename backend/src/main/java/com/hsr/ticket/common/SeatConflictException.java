package com.hsr.ticket.common;

/**
 * 座位区间冲突异常。
 *
 * <p>用于触发「重新分座」的重试逻辑：捕获后回滚事务、重新查询、再试一次。
 */
public class SeatConflictException extends RuntimeException {

    public SeatConflictException(String message) {
        super(message);
    }
}