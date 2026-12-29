package com.panda.common.jackson;

import com.panda.common.jackson.LongAsStringModule;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LongAsStringModuleTest {

    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new LongAsStringModule())
            .build();

    @Test
    void serializesLongAsStringAcrossRanges() {
        assertEquals("\"0\"", mapper.writeValueAsString(0L));
        assertEquals("\"-5\"", mapper.writeValueAsString(-5L));
        assertEquals("\"100\"", mapper.writeValueAsString(100L));
        assertEquals("\"2147483648\"", mapper.writeValueAsString((long) Integer.MAX_VALUE + 1));
        assertEquals("\"" + Long.MAX_VALUE + "\"", mapper.writeValueAsString(Long.MAX_VALUE));
    }

    @Test
    void serializesPrimitiveLongAsString() {
        assertEquals("\"42\"", mapper.writeValueAsString(42L));
    }

    @Test
    void deserializesStringAndNumberToLong() {
        assertEquals(123L, mapper.readValue("\"123\"", Long.class));
        assertEquals(123L, mapper.readValue("123", Long.class));
        assertEquals(-8L, mapper.readValue("\"-8\"", Long.class));
    }

    @Test
    void rejectsNonNumericString() {
        assertThrows(InvalidFormatException.class, () -> mapper.readValue("\"abc\"", Long.class));
    }
}
