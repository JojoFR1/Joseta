package dev.jojofr.joseta.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TimeUtilsTest {
    @Test
    void parsesEveryUnitOfTheCommandDescriptions() {
        assertEquals(1, TimeUtils.parseTime("1s"));
        assertEquals(60, TimeUtils.parseTime("1m"));
        assertEquals(3600, TimeUtils.parseTime("1h"));
        assertEquals(3600, TimeUtils.parseTime("1H"));
        assertEquals(86_400, TimeUtils.parseTime("1j"));
        assertEquals(86_400, TimeUtils.parseTime("1d"));
        assertEquals(604_800, TimeUtils.parseTime("1S"));
        assertEquals(604_800, TimeUtils.parseTime("1w"));
        assertEquals(2_592_000, TimeUtils.parseTime("1M"));
        assertEquals(31_536_000, TimeUtils.parseTime("1A"));
        assertEquals(31_536_000, TimeUtils.parseTime("1Y"));
    }
    
    @Test
    void addsUnitsTogether() { assertEquals(5400, TimeUtils.parseTime("1h30m")); }
    
    @Test
    void readsInfinite() { assertEquals(-1, TimeUtils.parseTime("inf")); }
    
    @Test
    void formatIsReadBackToTheSameDuration() { assertEquals(694_861, TimeUtils.parseTime(TimeUtils.formatTime(694_861))); }
}
