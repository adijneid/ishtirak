package org.example.ishtirak.client.component;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The client-side form validation applies the same rules as the server's Bean Validation. */
class FormValidatorTest {

    @Test
    void aFilledFormIsValid() {
        FormValidator check = new FormValidator();
        check.required("fullName", "Georges Haddad", "Type the name");
        check.maxLength("fullName", "Georges Haddad", 80);
        check.phone("phone", "03 123456");
        check.chosen("zoneId", 4, "Choose a zone");

        assertTrue(check.isValid());
        assertEquals("", check.firstMessage());
    }

    @Test
    void requiredRejectsEmptyAndBlankText() {
        FormValidator check = new FormValidator();
        check.required("name", "   ", "Type the name of the zone");
        check.required("other", null, "Type something");

        assertFalse(check.isValid());
        assertEquals(2, check.problems().size());
        assertEquals("name", check.problems().get(0).field());
        assertEquals("Type the name of the zone", check.firstMessage());
    }

    @Test
    void onlyTheFirstProblemOfAFieldIsKept() {
        FormValidator check = new FormValidator();
        check.phone("phone", "");   // fails "required" and the pattern

        assertEquals(1, check.problems().size());
        assertEquals("Type the phone number", check.firstMessage());
    }

    @Test
    void phoneUsernameAndPasswordFollowTheServerRules() {
        FormValidator check = new FormValidator();
        check.phone("ok1", "+961 3 123456");
        check.username("ok2", "field.collector-2");
        check.password("ok3", "secret1");
        assertTrue(check.isValid());

        check.phone("phone", "abc");
        check.username("username", "Has Spaces");
        check.password("password", "12345");
        assertEquals(3, check.problems().size());
    }

    @Test
    void sameComparesTheRepeatedPassword() {
        FormValidator check = new FormValidator();
        check.same("repeat", "secret1", "secret2", "Does not match the new password");

        assertEquals("Does not match the new password", check.firstMessage());
    }

    @Test
    void positiveAmountAcceptsThousandsSeparatorsAndRejectsTheRest() {
        FormValidator check = new FormValidator();

        assertEquals(new BigDecimal("1500000"), check.positiveAmount("a", "1,500,000"));
        assertTrue(check.isValid());

        assertNull(check.positiveAmount("zero", "0"));
        assertNull(check.positiveAmount("text", "abc"));
        assertNull(check.positiveAmount("empty", ""));
        assertNull(check.positiveAmount("decimals", "10.5"));
        assertEquals(4, check.problems().size());
        assertEquals("Must be more than 0", check.problems().get(0).message());
        assertEquals("Must be a whole number", check.problems().get(3).message());
    }

    @Test
    void numberChecksRangeAndDecimals() {
        BigDecimal hundred = new BigDecimal("100");
        FormValidator check = new FormValidator();

        assertEquals(new BigDecimal("0"), check.number("uplift", "0", BigDecimal.ZERO, true, hundred, 1));
        assertEquals(new BigDecimal("12.5"), check.number("uplift2", "12.5", BigDecimal.ZERO, true, hundred, 1));
        assertEquals(new BigDecimal("10.0"), check.number("uplift3", "10.0", BigDecimal.ZERO, true, hundred, 0));
        assertTrue(check.isValid());

        assertNull(check.number("high", "100.5", BigDecimal.ZERO, true, hundred, 1));
        assertNull(check.number("low", "-1", BigDecimal.ZERO, true, hundred, 1));
        assertNull(check.number("fine", "12.55", BigDecimal.ZERO, true, hundred, 1));
        assertEquals("Must be 100 or less", check.problems().get(0).message());
        assertEquals("Must be 0 or more", check.problems().get(1).message());
        assertEquals("At most 1 decimal(s)", check.problems().get(2).message());
    }
}
