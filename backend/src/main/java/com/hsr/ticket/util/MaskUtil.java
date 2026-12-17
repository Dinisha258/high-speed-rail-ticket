package com.hsr.ticket.util;

/**
 * 敏感信息脱敏工具。
 *
 * <p>身份证：330101199203041234 → 3301**********1234
 * <p>手机号：13800000002 → 138****0002
 */
public final class MaskUtil {

    private MaskUtil() {
    }

    public static String idCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return idCard;
        }
        int keep = 4;
        String head = idCard.substring(0, keep);
        String tail = idCard.substring(idCard.length() - 4);
        StringBuilder sb = new StringBuilder(head);
        for (int i = 0; i < idCard.length() - 8; i++) {
            sb.append('*');
        }
        return sb.append(tail).toString();
    }

    public static String phone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String name(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        return name.charAt(0) + "*".repeat(Math.max(1, name.length() - 1));
    }
}