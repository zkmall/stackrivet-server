package com.stackrivet.common.status;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.HashSet;
import java.util.Set;

/**
 * Bean-validation constraint: the annotated {@code status} string must be one of the
 * {@link EntityStatus} codes in {@link #allowed()} — the single source of truth. Replaces
 * hand-copied {@code @Pattern("active|disabled[|locked]")} regexes; the per-entity allowed
 * subset is declared type-safely (e.g. {@code @ValidStatus(allowed = {ACTIVE, DISABLED})})
 * so it can never drift from the enum.
 *
 * <p>Null passes by default (pair with {@code @NotBlank} when required).
 */
@Documented
@Constraint(validatedBy = ValidStatus.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidStatus {

    String message() default "status must be a defined entity-status code";

    /** The status codes this field accepts. Defaults to all of them. */
    EntityStatus[] allowed() default {EntityStatus.ACTIVE, EntityStatus.DISABLED, EntityStatus.LOCKED};

    /** When {@code true} (default) a {@code null} value passes; pair with {@code @NotBlank} to require presence. */
    boolean allowNull() default true;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Validates a {@code status} string against the configured {@link EntityStatus} subset. */
    class Validator implements ConstraintValidator<ValidStatus, String> {

        private Set<String> allowedCodes;
        private boolean allowNull;

        @Override
        public void initialize(ValidStatus annotation) {
            this.allowNull = annotation.allowNull();
            this.allowedCodes = new HashSet<>();
            for (EntityStatus s : annotation.allowed()) {
                allowedCodes.add(s.code());
            }
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null) {
                return allowNull;
            }
            return allowedCodes.contains(value);
        }
    }
}
