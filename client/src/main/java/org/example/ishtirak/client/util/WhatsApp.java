package org.example.ishtirak.client.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Builds "click to chat" links for WhatsApp (https://wa.me/number?text=message). Opening such a link
 * starts WhatsApp with the chat of that number and the message already typed; nothing is sent until
 * the user presses Send. Pure functions, no JavaFX and no network.
 */
public final class WhatsApp {
    /** Country calling code of Lebanon, added to numbers written in the local form. */
    private static final String LEBANON = "961";

    /** Not instantiated: the class only has static methods. */
    private WhatsApp() {
    }

    /**
     * Turns a phone number as the operator types it into the international form WhatsApp expects:
     * digits only, starting with the country code.
     *
     * @param phone a phone number such as "03 123456", "70 999 111", "+961 3 123456" or "00961 3 123456"
     * @return the number in international form, e.g. "9613123456"
     * @throws IllegalArgumentException if the text holds no usable phone number
     */
    public static String internationalNumber(String phone) {
        String trimmed = phone == null ? "" : phone.trim();
        boolean international = trimmed.startsWith("+") || trimmed.startsWith("00");
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (trimmed.startsWith("00")) {
            digits = digits.substring(2);
        }
        if (digits.length() < 7) {
            throw new IllegalArgumentException("Not a phone number: " + phone);
        }
        if (international || digits.startsWith(LEBANON) && digits.length() > 8) {
            return digits;
        }
        // local form: the leading 0 of "03 123456" is not dialled after the country code
        return LEBANON + (digits.startsWith("0") ? digits.substring(1) : digits);
    }

    /**
     * Builds the link that opens a WhatsApp chat with a message ready to send.
     *
     * @param phone   phone number of the person to write to, in local or international form
     * @param message the text to put in the message box
     * @return the link, e.g. "https://wa.me/9613123456?text=Hello%20..."
     * @throws IllegalArgumentException if the phone number is not usable
     */
    public static String link(String phone, String message) {
        // URLEncoder writes a space as "+", which is right for forms; in a link it must be %20
        String text = URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + internationalNumber(phone) + "?text=" + text;
    }
}
