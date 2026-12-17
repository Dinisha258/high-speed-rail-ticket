package com.hsr.ticket.service;

import com.hsr.ticket.domain.Seat;
import com.hsr.ticket.mapper.SeatMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * 自动分座测试：偏好优先、排除已占、无座返回 null。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("自动分座")
class SeatQueryServiceTest {

    @Mock
    private SeatMapper seatMapper;

    private SeatQueryService service;

    private final LocalDate date = LocalDate.of(2026, 12, 12);
    private final Long trainId = 1L;
    private final Long seatTypeId = 1L;

    @BeforeEach
    void setUp() {
        service = new SeatQueryService(seatMapper);
    }

    private Seat seat(long id, int carriage, String no, String position) {
        Seat s = new Seat();
        s.setId(id);
        s.setTrainId(trainId);
        s.setCarriageNo(carriage);
        s.setSeatNo(no);
        s.setSeatTypeId(seatTypeId);
        s.setPosition(position);
        return s;
    }

    private List<Seat> candidates() {
        return List.of(
                seat(1, 1, "01A", "WINDOW"),
                seat(2, 1, "01B", "MIDDLE"),
                seat(3, 1, "01C", "AISLE"),
                seat(4, 1, "01D", "AISLE"),
                seat(5, 1, "01F", "WINDOW")
        );
    }

    @Test
    @DisplayName("无偏好时返回序号最小的可用座位")
    void picksFirstWhenNoPreference() {
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(candidates());

        Seat picked = service.autoPick(trainId, date, 0, 2, seatTypeId, null, Set.of());
        assertNotNull(picked);
        assertEquals(1L, picked.getId());
    }

    @Test
    @DisplayName("偏好靠过道时优先选 AISLE 座位")
    void prefersRequestedPosition() {
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(candidates());

        Seat picked = service.autoPick(trainId, date, 0, 2, seatTypeId, "AISLE", Set.of());
        assertNotNull(picked);
        assertEquals("AISLE", picked.getPosition());
        assertEquals(3L, picked.getId());
    }

    @Test
    @DisplayName("偏好高但只剩别的类型时，退化为可用座位而不是失败")
    void fallsBackWhenPreferenceUnavailable() {
        List<Seat> onlyMiddle = List.of(seat(2, 1, "01B", "MIDDLE"));
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(onlyMiddle);

        Seat picked = service.autoPick(trainId, date, 0, 2, seatTypeId, "WINDOW", Set.of());
        assertNotNull(picked);
        assertEquals(2L, picked.getId());
    }

    @Test
    @DisplayName("同一订单内已分配的座位会被排除")
    void excludesSeatsAlreadyTakenInSameOrder() {
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(candidates());

        Set<Long> used = new HashSet<>();
        used.add(1L);
        Seat picked = service.autoPick(trainId, date, 0, 2, seatTypeId, null, used);
        assertNotNull(picked);
        assertEquals(2L, picked.getId());
    }

    @Test
    @DisplayName("所有候选都被排除时返回 null，由上层判定余票不足")
    void returnsNullWhenAllExcluded() {
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(candidates());

        Set<Long> used = new HashSet<>(List.of(1L, 2L, 3L, 4L, 5L));
        assertNull(service.autoPick(trainId, date, 0, 2, seatTypeId, null, used));
    }

    @Test
    @DisplayName("完全没有可用座位时返回 null")
    void returnsNullWhenNoSeats() {
        when(seatMapper.findAvailableSeats(eq(trainId), eq(date), eq(0), eq(2), eq(seatTypeId), anyInt()))
                .thenReturn(new ArrayList<>());

        assertNull(service.autoPick(trainId, date, 0, 2, seatTypeId, null, Set.of()));
    }
}