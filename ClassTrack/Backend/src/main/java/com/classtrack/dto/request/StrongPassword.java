package com.classtrack.dto.request;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = StrongPassword.Validator.class)
public @interface StrongPassword {
    String message() default "Use at least 8 characters, including uppercase, lowercase, a digit and punctuation (maximum 72 UTF-8 bytes).";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<StrongPassword, String> {
        private static final Pattern POLICY = Pattern.compile("(?s)(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*\\p{Punct}).{8,}");
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value != null && value.getBytes(StandardCharsets.UTF_8).length <= 72 && POLICY.matcher(value).matches();
        }
    }
}
