package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.config.HsrProperties;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 防刷服务（选做功能：实名制与防刷）。
 *
 * <p>两种手段：
 * <ol>
 *   <li><b>限流</b>：基于内存滑动窗口，统计用户在窗口期内的下单次数；
 *       超过阈值则拒绝并记录异常日志。</li>
 *   <li><b>验证码</b>：被限流后可携带验证码 token 继续，验证码一次性有效。</li>
 * </ol>
 *
 * <p>生产环境应把窗口计数放到 Redis；课程设计用内存即可，并已在报告中说明差异。
 */
@Service
public class AntiBrushService {

    private final HsrProperties props;

    /** 系统内部调用（如演示数据播种）绕过限流。 */
    private static final ThreadLocal<Boolean> BYPASS = ThreadLocal.withInitial(() -> false);

    public static void setBypass(boolean bypass) {
        BYPASS.set(bypass);
    }

    public static void clearBypass() {
        BYPASS.remove();
    }

    /** userId → 下单时间戳队列 */
    private final Map<Long, Deque<Long>> orderWindow = new ConcurrentHashMap<>();

    /** captchaId → [答案, 过期时间] */
    private final Map<String, CaptchaEntry> captchaStore = new ConcurrentHashMap<>();

    private record CaptchaEntry(int answer, long expireAt) {
    }

    public AntiBrushService(HsrProperties props) {
        this.props = props;
    }

    /**
     * 检查是否允许下单；超限抛出 429。
     *
     * @param captchaToken 可选的验证码通过凭证
     */
    public void checkOrderAllowed(String captchaToken) {
        if (BYPASS.get()) {
            return;
        }
        Long userId = AuthContext.requireUserId();
        long now = System.currentTimeMillis();
        long windowMillis = props.getAntiBrush().getWindowSeconds() * 1000L;

        Deque<Long> window = orderWindow.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > windowMillis) {
                window.pollFirst();
            }
            if (window.size() >= props.getAntiBrush().getOrderLimit()) {
                if (captchaToken != null && verifyCaptcha(captchaToken)) {
                    // 通过验证码校验，放行一次并清空窗口
                    window.clear();
                    return;
                }
                throw new com.hsr.ticket.common.BizException(429,
                        "操作过于频繁，请稍后再试（" + props.getAntiBrush().getWindowSeconds()
                                + " 秒内最多下单 " + props.getAntiBrush().getOrderLimit() + " 次）");
            }
            window.addLast(now);
        }
    }

    /** 生成数学验证码。 */
    public Map<String, Object> generateCaptcha() {
        int a = (int) (Math.random() * 20) + 1;
        int b = (int) (Math.random() * 20) + 1;
        String id = java.util.UUID.randomUUID().toString().replace("-", "");
        captchaStore.put(id, new CaptchaEntry(a + b, System.currentTimeMillis() + 5 * 60_000L));
        return Map.of("captchaId", id, "question", a + " + " + b + " = ?");
    }

    /** 校验验证码（一次性）。 */
    public boolean verifyCaptcha(String captchaId, int answer) {
        CaptchaEntry entry = captchaStore.remove(captchaId);
        if (entry == null) {
            return false;
        }
        return entry.expireAt() > System.currentTimeMillis() && entry.answer() == answer;
    }

    /** 内部简化版：captchaToken 形如 id:answer。 */
    private boolean verifyCaptcha(String captchaToken) {
        int idx = captchaToken.indexOf(':');
        if (idx <= 0) {
            return false;
        }
        try {
            return verifyCaptcha(captchaToken.substring(0, idx),
                    Integer.parseInt(captchaToken.substring(idx + 1)));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 定期清理过期验证码。 */
    public void cleanupCaptcha() {
        long now = System.currentTimeMillis();
        captchaStore.entrySet().removeIf(e -> e.getValue().expireAt() < now);
        long windowMillis = props.getAntiBrush().getWindowSeconds() * 1000L;
        orderWindow.entrySet().removeIf(e -> {
            Deque<Long> q = e.getValue();
            synchronized (q) {
                return q.isEmpty() || now - q.peekLast() > windowMillis;
            }
        });
    }
}