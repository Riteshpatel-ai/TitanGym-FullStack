package com.titangym.ecommerce.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Shipping and contact details for checkout. Items and prices are never taken from the client:
 * they are read from the caller's cart on the server.
 */
public record CheckoutRequestDTO(
        @NotBlank(message = "Name is required") @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotBlank(message = "Email is required")
        @Size(max = 254, message = "Email must be at most 254 characters")
        @Email(regexp = ".+@.+\\..+", message = "Enter a valid email address")
        String email,

        @NotBlank(message = "Phone is required") @IndianMobile
        String phone,

        @NotBlank(message = "Address is required") @Size(max = 200, message = "Address must be at most 200 characters")
        String address,

        @NotBlank(message = "City is required") @Size(max = 60, message = "City must be at most 60 characters")
        String city,

        @NotBlank(message = "State is required") @Size(max = 60, message = "State must be at most 60 characters")
        String state,

        @NotBlank(message = "PIN code is required")
        @Pattern(regexp = "^[1-9]\\d{5}$", message = "Enter a valid 6-digit PIN code")
        String postal
) {

    private static final java.util.regex.Pattern MOBILE = java.util.regex.Pattern.compile("^[6-9]\\d{9}$");

    /**
     * Strips spaces and dashes, then an optional +91 / 91 country code or a leading 0.
     *
     * @return the 10-digit mobile number, or the stripped input if it has no recognised prefix
     */
    public String normalisedPhone() {
        return normalise(phone);
    }

    /** Personal data is never printed, so this record is safe to appear in logs or exception messages. */
    @Override
    public String toString() {
        return "CheckoutRequestDTO[redacted]";
    }

    static String normalise(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("[\\s-]", "");
        if (digits.startsWith("+91")) {
            digits = digits.substring(3);
        } else if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return digits;
    }

    /** Indian mobile number: 10 digits starting 6-9, with optional +91 or leading 0. */
    @Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = IndianMobileValidator.class)
    public @interface IndianMobile {
        String message() default "Enter a valid 10-digit Indian mobile number";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class IndianMobileValidator implements ConstraintValidator<IndianMobile, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null || value.isBlank()) {
                return true; // @NotBlank reports missing values
            }
            return MOBILE.matcher(normalise(value)).matches();
        }
    }
}
