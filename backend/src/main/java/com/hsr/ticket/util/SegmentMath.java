package com.hsr.ticket.util;

/**
 * 区间运算工具 —— 「同一座位不同区间可以重复卖」的判定核心。
 *
 * <p>区间统一采用<b>左闭右开</b> {@code [start, end)} 表示：
 * <ul>
 *   <li>北京→济南 记作 [0, 1)</li>
 *   <li>济南→南京 记作 [1, 2)</li>
 * </ul>
 * 两者首尾相接（1 == 1），不算重叠 —— 因此同一把椅子可以连续卖给两位乘客。
 *
 * <p>重叠判定：{@code aStart < bEnd && aEnd > bStart}
 */
public final class SegmentMath {

    private SegmentMath() {
    }

    /**
     * 两个区间是否重叠（相交）。
     */
    public static boolean overlaps(int aStart, int aEnd, int bStart, int bEnd) {
        validate(aStart, aEnd, bStart, bEnd);
        return aStart < bEnd && aEnd > bStart;
    }

    /**
     * 目标区间 [from, to) 是否被区间列表中的任意一段占用。
     */
    public static boolean anyOverlap(int from, int to, Iterable<int[]> segments) {
        if (segments == null) {
            return false;
        }
        for (int[] seg : segments) {
            if (overlaps(from, to, seg[0], seg[1])) {
                return true;
            }
        }
        return false;
    }

    /**
     * 首尾相接判定：a 的终点正好等于 b 的起点（合法复用）。
     */
    public static boolean adjacent(int aStart, int aEnd, int bStart, int bEnd) {
        validate(aStart, aEnd, bStart, bEnd);
        return aEnd == bStart || bEnd == aStart;
    }

    /** 区间覆盖的站间段数。 */
    public static int length(int start, int end) {
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("非法区间 [" + start + ", " + end + ")");
        }
        return end - start;
    }

    private static void validate(int aStart, int aEnd, int bStart, int bEnd) {
        if (aStart < 0 || bStart < 0) {
            throw new IllegalArgumentException("站序不能为负");
        }
        if (aEnd <= aStart || bEnd <= bStart) {
            throw new IllegalArgumentException(
                    "非法区间：要求 start < end，实际收到 ["
                            + aStart + ", " + aEnd + ") 与 [" + bStart + ", " + bEnd + ")");
        }
    }
}