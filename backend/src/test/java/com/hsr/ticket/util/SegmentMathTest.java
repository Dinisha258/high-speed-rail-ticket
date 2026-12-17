package com.hsr.ticket.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 区间冲突判定测试 —— 区间复用的数学基础。
 *
 * <p>车次途经站：北京 0 / 济南 1 / 南京 2 / 上海 3。
 */
@DisplayName("区间重叠判定")
class SegmentMathTest {

    @Test
    @DisplayName("首尾相接不算冲突：北京→济南 与 济南→南京 可以同座")
    void adjacentSegmentsDoNotConflict() {
        // [0,1) 北京→济南 与 [1,2) 济南→南京
        assertFalse(SegmentMath.overlaps(0, 1, 1, 2));
        assertTrue(SegmentMath.adjacent(0, 1, 1, 2));
    }

    @Test
    @DisplayName("完全重叠：同一区间不能再卖第二次")
    void identicalSegmentsConflict() {
        assertTrue(SegmentMath.overlaps(0, 2, 0, 2));
    }

    @Test
    @DisplayName("部分重叠：北京→南京 与 济南→上海 冲突")
    void partiallyOverlappingConflict() {
        // [0,2) 与 [1,3)
        assertTrue(SegmentMath.overlaps(0, 2, 1, 3));
        // [1,2) 与 [0,3)
        assertTrue(SegmentMath.overlaps(1, 2, 0, 3));
    }

    @Test
    @DisplayName("完全包含：北京→上海 会覆盖其中每一段")
    void containingSegmentConflicts() {
        assertTrue(SegmentMath.overlaps(0, 3, 1, 2));
        assertTrue(SegmentMath.overlaps(1, 2, 0, 3));
    }

    @Test
    @DisplayName("完全分离：不相邻的两段互不影响")
    void disjointSegmentsDoNotConflict() {
        assertFalse(SegmentMath.overlaps(0, 1, 2, 3));
        assertFalse(SegmentMath.adjacent(0, 1, 2, 3));
    }

    @Test
    @DisplayName("与区间列表比对：命中任意一段即冲突")
    void anyOverlapWithList() {
        int[][] sold = {{0, 1}, {2, 3}};
        assertFalse(SegmentMath.anyOverlap(1, 2, java.util.Arrays.asList(sold)));
        assertTrue(SegmentMath.anyOverlap(1, 3, java.util.Arrays.asList(sold)));
        assertTrue(SegmentMath.anyOverlap(0, 3, java.util.Arrays.asList(sold)));
    }

    @Test
    @DisplayName("三段拼接铺满全程：每段都已被售，但段与段之间不重叠")
    void threeSegmentsFillWholeJourney() {
        int[][] sold = {{0, 1}, {1, 2}, {2, 3}};
        java.util.List<int[]> list = java.util.Arrays.asList(sold);

        // 每一段本身都已被卖出，再卖同样的区间就是冲突
        assertTrue(SegmentMath.anyOverlap(0, 1, list));
        assertTrue(SegmentMath.anyOverlap(1, 2, list));
        assertTrue(SegmentMath.anyOverlap(2, 3, list));
        // 整段全程自然也没有空隙
        assertTrue(SegmentMath.anyOverlap(0, 3, list));

        // 但相邻两段之间只是首尾相接，并不重叠 —— 这正是同一把椅子能卖给三位乘客的原因
        assertFalse(SegmentMath.overlaps(0, 1, 1, 2));
        assertFalse(SegmentMath.overlaps(1, 2, 2, 3));
        assertTrue(SegmentMath.adjacent(0, 1, 1, 2));
    }

    @Test
    @DisplayName("非法区间直接报错，避免脏数据")
    void invalidSegmentThrows() {
        assertThrows(IllegalArgumentException.class, () -> SegmentMath.overlaps(2, 2, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> SegmentMath.overlaps(3, 1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> SegmentMath.length(-1, 2));
        assertEquals(2, SegmentMath.length(1, 3));
    }
}