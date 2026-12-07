package org.example.ishtirak.client.util;

import org.example.ishtirak.client.service.InvoiceService;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The WhatsApp bill: phone numbers in international form, the text of the message, and the link. */
class WhatsAppTest {

    private static InvoiceResponse invoice(InvoiceStatus status, String paid, String balance) {
        return new InvoiceResponse(46, 7, "Georges Haddad", "Zgharta Center", YearMonth.of(2026, 10), "MTR-ZG-0001",
                new BigDecimal("120.5"), new BigDecimal("3750000"), new BigDecimal(paid), new BigDecimal(balance),
                status, null, null);
    }

    @Test
    void lebaneseNumbersGetTheCountryCodeAndLoseTheLeadingZero() {
        assertEquals("9613123456", WhatsApp.internationalNumber("03 123456"));
        assertEquals("96170999111", WhatsApp.internationalNumber("70 999 111"));
        assertEquals("96171555605", WhatsApp.internationalNumber("71-555-605"));
    }

    @Test
    void numbersAlreadyInInternationalFormAreKept() {
        assertEquals("9613123456", WhatsApp.internationalNumber("+961 3 123456"));
        assertEquals("9613123456", WhatsApp.internationalNumber("00961 3 123456"));
        assertEquals("9613123456", WhatsApp.internationalNumber("961 3 123456"));
        assertEquals("33612345678", WhatsApp.internationalNumber("+33 6 12 34 56 78"));
    }

    @Test
    void textThatIsNotAPhoneNumberIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> WhatsApp.internationalNumber("-"));
        assertThrows(IllegalArgumentException.class, () -> WhatsApp.internationalNumber(null));
        assertThrows(IllegalArgumentException.class, () -> WhatsApp.internationalNumber("12345"));
    }

    @Test
    void anUnpaidBillSaysWhatIsStillToPay() {
        String message = InvoiceService.billMessage(invoice(InvoiceStatus.UNPAID, "0", "3750000"));

        assertEquals("Hello Georges Haddad,\n"
                + "Your generator bill for October 2026 (meter MTR-ZG-0001):\n"
                + "Consumption: 120.5 kWh\n"
                + "Amount due: 3,750,000 LBP\n"
                + "Still to pay: 3,750,000 LBP\n"
                + "Thank you.", message);
    }

    @Test
    void aPartlyPaidBillAlsoSaysWhatWasPaid() {
        String message = InvoiceService.billMessage(invoice(InvoiceStatus.PARTIAL, "1000000", "2750000"));

        assertTrue(message.contains("Paid so far: 1,000,000 LBP\nStill to pay: 2,750,000 LBP"), message);
    }

    @Test
    void aPaidBillSaysSoAndAsksForNothing() {
        String message = InvoiceService.billMessage(invoice(InvoiceStatus.PAID, "3750000", "0"));

        assertTrue(message.endsWith("This bill is paid in full. Thank you."), message);
        assertFalse(message.contains("Still to pay"), message);
    }

    @Test
    void theLinkCarriesTheNumberAndTheEncodedMessage() {
        InvoiceResponse bill = invoice(InvoiceStatus.UNPAID, "0", "3750000");

        String link = InvoiceService.whatsAppLink(bill, "03 111 201");

        assertTrue(link.startsWith("https://wa.me/9613111201?text=Hello%20Georges%20Haddad%2C%0A"), link);
        assertFalse(link.contains(" "), "a link has no raw space");
        assertFalse(link.substring(link.indexOf("?text=")).contains("+"), "spaces are %20, not +");
        // decoding the text gives the message back exactly
        assertEquals(InvoiceService.billMessage(bill),
                URLDecoder.decode(link.substring(link.indexOf("?text=") + 6), StandardCharsets.UTF_8));
    }
}
