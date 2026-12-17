package com.hsr.ticket.service;

import com.hsr.ticket.config.HsrProperties;
import com.hsr.ticket.mapper.TicketMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 电子客票签名测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("电子客票 HMAC 签名")
class TicketServiceTest {

    @Mock
    private TicketMapper ticketMapper;

    @Mock
    private LogService logService;

    private TicketService service;
    private final LocalDate date = LocalDate.of(2026, 12, 12);

    @BeforeEach
    void setUp() {
        HsrProperties props = new HsrProperties();
        props.getTicket().setSignSecret("GATE-HMAC-SECRET-FOR-RAIL-TICKET-2026");
        service = new TicketService(ticketMapper, props, logService);
    }

    @Test
    @DisplayName("同样的票面信息签名稳定，可用于验签")
    void signatureIsDeterministic() {
        String a = service.sign("T202612120001", date, 1001L, 0, 2);
        String b = service.sign("T202612120001", date, 1001L, 0, 2);
        assertEquals(a, b);
        assertFalse(a.isBlank());
    }

    @Test
    @DisplayName("票面信息被篡改，签名随之改变")
    void tamperedTicketProducesDifferentSignature() {
        String origin = service.sign("T202612120001", date, 1001L, 0, 2);

        assertNotEquals(origin, service.sign("T202612120002", date, 1001L, 0, 2));
        assertNotEquals(origin, service.sign("T202612120001", date.plusDays(1), 1001L, 0, 2));
        assertNotEquals(origin, service.sign("T202612120001", date, 9999L, 0, 2));
        assertNotEquals(origin, service.sign("T202612120001", date, 1001L, 0, 3));
        assertNotEquals(origin, service.sign("T202612120001", date, 1001L, 1, 2));
    }

    @Test
    @DisplayName("不同密钥产生不同签名")
    void differentSecretProducesDifferentSignature() {
        HsrProperties other = new HsrProperties();
        other.getTicket().setSignSecret("another-secret-key-for-test-only-000000");
        TicketService otherService = new TicketService(ticketMapper, other, logService);

        assertNotEquals(
                service.sign("T202612120001", date, 1001L, 0, 2),
                otherService.sign("T202612120001", date, 1001L, 0, 2));
    }

    @Test
    @DisplayName("签名是 URL-Safe Base64，可直接放进二维码")
    void signatureIsUrlSafe() {
        String sign = service.sign("T202612120001", date, 1001L, 0, 2);
        assertTrue(sign.matches("[A-Za-z0-9_-]+"), "签名只应包含 URL 安全字符：" + sign);
    }
}