package com.stackrivet.common.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the enum-backed status validation that replaces the hand-copied regexes in DTOs. */
class ValidStatusTest {

    @ValidStatus
    String anyStatus; // default: active / disabled / locked

    @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
    String binaryStatus; // active / disabled only (role/menu/dept/post/dict)

    @ValidStatus(allowNull = false)
    String requiredStatus;

    private ValidStatus.Validator validatorFor(String field) throws Exception {
        ValidStatus ann = ValidStatusTest.class.getDeclaredField(field).getAnnotation(ValidStatus.class);
        ValidStatus.Validator v = new ValidStatus.Validator();
        v.initialize(ann);
        return v;
    }

    @Test
    @DisplayName("EntityStatus.isValidCode / isActive")
    void enumHelpers() {
        assertTrue(EntityStatus.isValidCode("active"));
        assertTrue(EntityStatus.isValidCode("disabled"));
        assertTrue(EntityStatus.isValidCode("locked"));
        assertFalse(EntityStatus.isValidCode("Active"));
        assertFalse(EntityStatus.isValidCode("paused"));
        assertFalse(EntityStatus.isValidCode(null));
        assertTrue(EntityStatus.isActive("active"));
        assertFalse(EntityStatus.isActive("disabled"));
        assertFalse(EntityStatus.isActive(null));
    }

    @Test
    @DisplayName("validator honours the allowed subset and allowNull")
    void validatorSubsets() throws Exception {
        ValidStatus.Validator any = validatorFor("anyStatus");
        assertTrue(any.isValid("locked", null));
        assertTrue(any.isValid(null, null)); // allowNull default true
        assertFalse(any.isValid("paused", null));

        ValidStatus.Validator binary = validatorFor("binaryStatus");
        assertTrue(binary.isValid("active", null));
        assertTrue(binary.isValid("disabled", null));
        assertFalse(binary.isValid("locked", null)); // locked is user-only — rejected here

        ValidStatus.Validator required = validatorFor("requiredStatus");
        assertFalse(required.isValid(null, null)); // allowNull = false
        assertTrue(required.isValid("active", null));
    }
}
