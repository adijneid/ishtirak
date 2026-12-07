package org.example.ishtirak.client.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** How the client shows and reads amounts, quantities and dates. Pure functions, no JavaFX. */
public final class Format {
    private static final NumberFormat WHOLE = NumberFormat.getIntegerInstance(Locale.US);
    private static final NumberFormat ONE_DECIMAL = NumberFormat.getNumberInstance(Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    static {
        ONE_DECIMAL.setMinimumFractionDigits(1);
        ONE_DECIMAL.setMaximumFractionDigits(1);
    }

    /** Not instantiated: the class only has static methods. */
    private Format() {
    }

    /**
     * @param amount amount in Lebanese pounds, or null
     * @return e.g. "1,250,000 LBP"; empty for null
     */
    public static String lbp(BigDecimal amount) {
        return amount == null ? "" : WHOLE.format(amount) + " LBP";
    }

    /**
     * @param value whole number, or null
     * @return the number with thousands separators, e.g. "1,250,000"; empty for null
     */
    public static String number(BigDecimal value) {
        return value == null ? "" : WHOLE.format(value);
    }

    /**
     * @param value meter reading or consumption in kWh, or null
     * @return the value with one decimal, e.g. "1,250.5"; empty for null
     */
    public static String kwh(BigDecimal value) {
        return value == null ? "" : ONE_DECIMAL.format(value);
    }

    /**
     * @param month billing month, or null
     * @return e.g. "August 2026"; empty for null
     */
    public static String month(YearMonth month) {
        return month == null ? "" : month.format(MONTH);
    }

    /**
     * @param moment date and time, or null
     * @return e.g. "2026-08-31 14:05"; empty for null
     */
    public static String dateTime(LocalDateTime moment) {
        return moment == null ? "" : moment.format(DATE_TIME);
    }

    /**
     * @param text any text, or null
     * @return the text with its first letter in upper case; empty for null
     */
    public static String capitalize(String text) {
        return text == null || text.isEmpty() ? "" : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /**
     * @param constant name of an enum constant such as "PARTIAL", or null
     * @return the name as a label, e.g. "Partial"; empty for null
     */
    public static String label(Enum<?> constant) {
        return constant == null ? "" : capitalize(constant.name().toLowerCase(Locale.ROOT));
    }

    /**
     * Reads a number typed by the user; accepts "1,250,000" as well as "1250000".
     *
     * @param text content of an input field, or null
     * @return the number, or null for an empty field
     * @throws NumberFormatException if the text is not a number
     */
    public static BigDecimal decimal(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return new BigDecimal(text.trim().replace(",", "").replace(" ", ""));
    }
}
