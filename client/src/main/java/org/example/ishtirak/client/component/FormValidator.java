package org.example.ishtirak.client.component;

import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.dto.FieldErrorResponse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates a form on the client before anything is sent to the server, with the same rules as the
 * Bean Validation annotations of the request DTOs. The user gets the answer at once and under the
 * right input; the server still validates everything again, because a client can never be trusted.
 * <p>
 * Usage: create one per submit, call the checks, then {@link #showOn(FormErrors)}:
 * <pre>
 * FormValidator check = new FormValidator();
 * check.required("name", nameField.getText(), "Type the name of the zone");
 * check.maxLength("name", nameField.getText(), 60);
 * if (!check.showOn(errors)) {
 *     return;
 * }
 * </pre>
 * Only the first problem of each field is kept, so a field shows one message at a time. The field
 * names are those of the DTO, the same names the server uses in its own field errors.
 */
public final class FormValidator {
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9][0-9 -]{5,18}[0-9]$");
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,40}");

    private final List<FieldErrorResponse> problems = new ArrayList<>();
    private final Set<String> failedFields = new HashSet<>();

    /**
     * Records a problem unless the field already has one.
     *
     * @param field   DTO name of the field
     * @param message what is wrong, in plain language
     */
    public void reject(String field, String message) {
        if (failedFields.add(field)) {
            problems.add(new FieldErrorResponse(field, message));
        }
    }

    /**
     * Checks that a text field is filled.
     *
     * @param field   DTO name of the field
     * @param value   text typed by the user
     * @param message shown when the text is empty or blank
     */
    public void required(String field, String value, String message) {
        if (value == null || value.isBlank()) {
            reject(field, message);
        }
    }

    /**
     * Checks that a value was chosen.
     *
     * @param field   DTO name of the field
     * @param value   chosen value (combo box, date picker)
     * @param message shown when nothing is chosen
     */
    public void chosen(String field, Object value, String message) {
        if (value == null) {
            reject(field, message);
        }
    }

    /**
     * Checks that a text is not longer than allowed.
     *
     * @param field DTO name of the field
     * @param value text typed by the user; null and empty pass
     * @param max   highest number of characters allowed
     */
    public void maxLength(String field, String value, int max) {
        if (value != null && value.length() > max) {
            reject(field, "Too long: at most " + max + " characters");
        }
    }

    /**
     * Checks that a mandatory phone number is filled and has the form of a phone number.
     *
     * @param field DTO name of the field
     * @param value phone number typed by the user; must look like 03 123456 or +961 3 123456
     */
    public void phone(String field, String value) {
        required(field, value, "Type the phone number");
        if (value != null && !PHONE.matcher(value).matches()) {
            reject(field, "Must be a phone number, e.g. 03 123456 or +961 3 123456");
        }
    }

    /**
     * Checks that a mandatory username is filled and only has allowed characters.
     *
     * @param field DTO name of the field
     * @param value username typed by the user; 3-40 lowercase letters, digits, '.', '-' or '_'
     */
    public void username(String field, String value) {
        required(field, value, "Type the username");
        if (value != null && !USERNAME.matcher(value).matches()) {
            reject(field, "Must be 3-40 lowercase letters, digits, '.', '-' or '_'");
        }
    }

    /**
     * Checks that a mandatory password is filled and has an accepted length.
     *
     * @param field DTO name of the field
     * @param value password typed by the user; 6 to 72 characters
     */
    public void password(String field, String value) {
        required(field, value, "Type the password");
        if (value != null && (value.length() < 6 || value.length() > 72)) {
            reject(field, "Must be 6 to 72 characters");
        }
    }

    /**
     * Checks that two fields hold the same text, e.g. a password and its repetition.
     *
     * @param field   DTO name of the second field
     * @param first   value of the first field
     * @param second  value of the field that must repeat it
     * @param message shown when the two differ
     */
    public void same(String field, String first, String second, String message) {
        if (first != null && !first.equals(second)) {
            reject(field, message);
        }
    }

    /**
     * Reads a mandatory number and checks its range and its number of decimals. Text that is not a
     * number is recorded as a problem of the field; no exception reaches the caller.
     *
     * @param field       DTO name of the field
     * @param text        text typed by the user ("1,250,000" and "1250000" are both accepted)
     * @param min         lowest value allowed
     * @param minAllowed  false if the value must be strictly greater than {@code min}
     * @param max         highest value allowed, or null for no upper limit
     * @param decimals    highest number of decimals allowed
     * @return the number, or null if the field has a problem (which is then recorded)
     */
    public BigDecimal number(String field, String text, BigDecimal min, boolean minAllowed, BigDecimal max, int decimals) {
        BigDecimal value;
        try {
            value = Format.decimal(text);
        } catch (NumberFormatException e) {
            reject(field, "Must be a number, e.g. " + (decimals == 0 ? "1,250,000" : "1250.5"));
            return null;
        }
        if (value == null) {
            reject(field, "Type a number");
            return null;
        }
        int comparedToMin = value.compareTo(min);
        if (comparedToMin < 0 || (comparedToMin == 0 && !minAllowed)) {
            reject(field, minAllowed ? "Must be " + min.toPlainString() + " or more"
                    : "Must be more than " + min.toPlainString());
            return null;
        }
        if (max != null && value.compareTo(max) > 0) {
            reject(field, "Must be " + max.toPlainString() + " or less");
            return null;
        }
        if (value.stripTrailingZeros().scale() > decimals) {
            reject(field, decimals == 0 ? "Must be a whole number" : "At most " + decimals + " decimal(s)");
            return null;
        }
        return value;
    }

    /**
     * Reads a mandatory whole amount of money greater than zero.
     *
     * @param field DTO name of the field
     * @param text  text typed by the user
     * @return the amount, or null if the field has a problem
     */
    public BigDecimal positiveAmount(String field, String text) {
        return number(field, text, BigDecimal.ZERO, false, null, 0);
    }

    /**
     * Tells whether every check made so far passed.
     *
     * @return true if no check failed
     */
    public boolean isValid() {
        return problems.isEmpty();
    }

    /**
     * Gives the problems recorded so far, as a copy that cannot be modified.
     *
     * @return the problems found, one per field, in the order of the checks
     */
    public List<FieldErrorResponse> problems() {
        return List.copyOf(problems);
    }

    /**
     * Gives the message to show when the form has room for one message only (the dialogs).
     *
     * @return the message of the first problem, or an empty text if the form is valid
     */
    public String firstMessage() {
        return problems.isEmpty() ? "" : problems.get(0).message();
    }

    /**
     * Shows the problems under their inputs.
     *
     * @param form the form's error labels
     * @return true if the form is valid and can be sent; false if problems were shown
     */
    public boolean showOn(FormErrors form) {
        if (problems.isEmpty()) {
            return true;
        }
        form.show(problems, "Please correct the highlighted fields.");
        return false;
    }
}
