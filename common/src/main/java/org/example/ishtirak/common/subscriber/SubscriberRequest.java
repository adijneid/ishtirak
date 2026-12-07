package org.example.ishtirak.common.subscriber;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/subscribers and PUT /api/subscribers/{id} (request).
 *
 * @param fullName name of the subscriber (required, at most 80 characters)
 * @param phone    unique among subscribers, e.g. 03 123456 or +961 3 123456
 * @param address  optional, at most 150 characters; a blank value is stored as null
 * @param zoneId   id of an existing zone (required)
 */
public record SubscriberRequest(
        @NotBlank
        @Size(max = 80)
        String fullName,
        @NotBlank
        @Pattern(regexp = "^\\+?[0-9][0-9 -]{5,18}[0-9]$",
                message = "must be a phone number, e.g. 03 123456 or +961 3 123456")
        String phone,
        @Size(max = 150)
        String address,
        @NotNull(message = "choose a zone")
        Integer zoneId
) {
}
