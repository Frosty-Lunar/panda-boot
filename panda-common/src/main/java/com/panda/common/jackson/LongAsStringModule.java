package com.panda.common.jackson;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.jsontype.TypeSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.io.Serial;

/**
 * Long 恒字符串序列化，避免 JS 精度丢失并保证前端类型稳定
 */
public class LongAsStringModule extends SimpleModule {

    @Serial
    private static final long serialVersionUID = -4168037594159276647L;

    public LongAsStringModule() {
        ValueSerializer<Long> serializer = new ValueSerializer<>() {
            @Override
            public void serialize(Long value, JsonGenerator gen, SerializationContext serializers) throws JacksonException {
                gen.writeString(value.toString());
            }

            @Override
            public void serializeWithType(Long value, JsonGenerator gen, SerializationContext serializers,
                    TypeSerializer typeSer) throws JacksonException {
                serialize(value, gen, serializers);
            }
        };

        ValueDeserializer<Long> deserializer = new ValueDeserializer<>() {
            @Override
            public Long deserialize(JsonParser p, DeserializationContext deserializationContext) throws JacksonException {
                String value = p.getValueAsString();
                try {
                    return Long.parseLong(value);
                } catch (NumberFormatException e) {
                    throw InvalidFormatException.from(p, "Invalid numeric value: " + value, value, Long.class);
                }
            }
        };

        addSerializer(Long.class, serializer);
        addSerializer(Long.TYPE, serializer);
        addDeserializer(Long.class, deserializer);
        addDeserializer(Long.TYPE, deserializer);
    }
}
