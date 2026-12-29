package com.panda.common.util;

import com.panda.common.util.ValidationUtils;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationUtilsTest {

    @Test
    void isMobileAcceptsValidMainlandNumbersAndRejectsInvalidPrefixes() {
        assertTrue(ValidationUtils.isMobile("13800138000"));
        assertTrue(ValidationUtils.isMobile("+8613800138000"));

        assertFalse(ValidationUtils.isMobile("12800138000"));
        assertFalse(ValidationUtils.isMobile("1380013800"));
        assertFalse(ValidationUtils.isMobile(" "));
    }

    @Test
    void isUrlAcceptsSupportedAbsoluteUrlsAndRejectsNonUrls() {
        assertTrue(ValidationUtils.isURL("https://example.com/path?name=panda"));
        assertTrue(ValidationUtils.isURL("ftp://files.example.com/pub"));

        assertFalse(ValidationUtils.isURL("example.com/path"));
        assertFalse(ValidationUtils.isURL("mailto:ops@example.com"));
        assertFalse(ValidationUtils.isURL(""));
    }

    @Test
    void isXmlNcNameAcceptsNameCharactersButRejectsIllegalStartsAndSeparators() {
        assertTrue(ValidationUtils.isXmlNCName("_valid-name.1$"));
        assertTrue(ValidationUtils.isXmlNCName("elementName"));

        assertFalse(ValidationUtils.isXmlNCName("1invalid"));
        assertFalse(ValidationUtils.isXmlNCName("has space"));
        assertFalse(ValidationUtils.isXmlNCName(":withColon"));
    }

    @Test
    void validateThrowsConstraintViolationExceptionWithFailingBeanFields() {
        RegistrationForm invalidForm = new RegistrationForm("", 17);

        ConstraintViolationException exception = assertThrows(
                ConstraintViolationException.class,
                () -> ValidationUtils.validate(invalidForm)
        );

        Set<String> paths = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
        assertEquals(Set.of("name", "age"), paths);
    }

    private record RegistrationForm(
            @NotBlank String name,
            @Min(18) int age
    ) {
    }
}
