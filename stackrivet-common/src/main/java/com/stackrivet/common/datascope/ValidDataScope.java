package com.stackrivet.common.datascope;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bean-validation constraint: the annotated {@code data_scope} string must be one of the codes
 * defined by the {@link DataScope} enum — the single source of truth (see this enum's Javadoc).
 *
 * <p>Replaces hand-copied {@code @Pattern("self|dept|dept_tree|all")} regexes in request DTOs:
 * a regex copy drifts the moment a scope is added to the enum, whereas this constraint always
 * tracks {@link DataScope#values} (one default writing per
 * problem; do not duplicate a closed value set).
 *
 * <p>Null passes by default (pair with {@code @NotBlank} when the field is required); a present
 * value is validated via {@link DataScope#isValidCode(String)} so a typo is rejected rather than
 * silently fail-closed to {@code self}.
 */
@Documented
@Constraint(validatedBy = ValidDataScope.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDataScope {

    String message() default "dataScope must be a defined data-scope code";

    /** When {@code true} (default) a {@code null} value passes; pair with {@code @NotBlank} to require presence. */
    boolean allowNull() default true;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Validates a {@code data_scope} string against {@link DataScope#isValidCode(String)}. */
    class Validator implements ConstraintValidator<ValidDataScope, String> {

        private boolean allowNull;

        @Override
        public void initialize(ValidDataScope annotation) {
            this.allowNull = annotation.allowNull();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null) {
                return allowNull;
            }
            return DataScope.isValidCode(value);
        }
    }
}
