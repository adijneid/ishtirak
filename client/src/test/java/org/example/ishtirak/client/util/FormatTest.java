package org.example.ishtirak.client.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class FormatTest {
    @Test
    void formatsLebanesePounds() {
        assertEquals("18,265,832 LBP", Format.lbp(new BigDecimal("18265832")));
        assertEquals("130.5", Format.kwh(new BigDecimal("130.5")));
        assertEquals("August 2026", Format.month(YearMonth.of(2026, 8)));
    }

    @Test
    void parsesAmountsTypedWithSeparators() {
        assertEquals(0, new BigDecimal("1500000").compareTo(Format.decimal("1,500,000")));
        assertNull(Format.decimal("  "));
        assertThrows(NumberFormatException.class, () -> Format.decimal("abc"));
    }
}
