package dev.jojofr.joseta.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class EnvTest {
    private static String value(String line) { return Env.parse(List.of(line), false).get("JOSETA_TEST"); }
    
    @Test
    void readsPlainAndQuotedValues() {
        assertEquals("abc", value("JOSETA_TEST=abc"));
        assertEquals("abc", value("JOSETA_TEST = abc # a comment"));
        assertEquals("a b#c=d", value("JOSETA_TEST=\"a b#c=d\" # a comment"));
        assertEquals("it\"s", value("JOSETA_TEST='it\"s'"));
        assertEquals("", value("JOSETA_TEST=\"\""));
    }
    
    @Test
    void ignoresCommentsAndEmptyLines() {
        Env env = Env.parse(List.of("# JOSETA_TEST=no", "", "JOSETA_TEST=yes"), false);
        assertEquals("yes", env.get("JOSETA_TEST"));
        assertNull(env.get("JOSETA_MISSING"));
    }
    
    @Test
    void debugModeReadsTheDevKeys() {
        List<String> lines = List.of("JOSETA_TEST=prod", "JOSETA_TEST_DEV=dev");
        assertEquals("prod", Env.parse(lines, false).get("JOSETA_TEST"));
        assertEquals("dev", Env.parse(lines, true).get("JOSETA_TEST"));
    }
    
    @Test
    void rejectsMalformedLines() {
        assertThrows(IllegalArgumentException.class, () -> value("JOSETA_TEST"));
        assertThrows(IllegalArgumentException.class, () -> value("JOSETA_TEST=\"abc"));
    }
}
