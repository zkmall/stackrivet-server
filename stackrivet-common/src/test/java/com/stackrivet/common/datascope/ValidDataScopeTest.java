package com.stackrivet.common.datascope;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the enum-backed data-scope validation that replaces the hand-copied regex in role DTOs. */
class ValidDataScopeTest {

    @ValidDataScope
    String nullableField;

    @ValidDataScope(allowNull = false)
    String requiredField;

    private ValidDataScope.Validator validatorFor(String field) throws Exception {
        ValidDataScope ann = ValidDataScopeTest.class.getDeclaredField(field).getAnnotation(ValidDataScope.class);
        ValidDataScope.Validator v = new ValidDataScope.Validator();
        v.initialize(ann);
        return v;
    }

    @Test
    @DisplayName("isValidCode accepts every defined code and rejects unknown / wrong-case / blank / null")
    void isValidCode() {
        assertTrue(DataScope.isValidCode("self"));
        assertTrue(DataScope.isValidCode("dept"));
        assertTrue(DataScope.isValidCode("dept_tree"));
        assertTrue(DataScope.isValidCode("all"));
        assertFalse(DataScope.isValidCode("All"));
        assertFalse(DataScope.isValidCode("everything"));
        assertFalse(DataScope.isValidCode(""));
        assertFalse(DataScope.isValidCode(null));
    }

    @Test
    @DisplayName("validator accepts defined codes, rejects unknown, and honours allowNull")
    void validator() throws Exception {
        ValidDataScope.Validator nullable = validatorFor("nullableField");
        assertTrue(nullable.isValid("dept_tree", null));
        assertFalse(nullable.isValid("bogus", null));
        assertTrue(nullable.isValid(null, null)); // allowNull defaults to true

        ValidDataScope.Validator required = validatorFor("requiredField");
        assertFalse(required.isValid(null, null)); // allowNull = false
        assertTrue(required.isValid("all", null));
    }
}
