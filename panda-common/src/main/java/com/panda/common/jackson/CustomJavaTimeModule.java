package com.panda.common.jackson;

import cn.hutool.core.date.DatePattern;
import tools.jackson.databind.cfg.PackageVersion;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.ext.javatime.ser.LocalTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * JAVA 8 时间默认序列化处理
 */
public class CustomJavaTimeModule extends SimpleModule {

    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DatePattern.NORM_DATETIME_PATTERN);
    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern(DatePattern.NORM_DATE_PATTERN);
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern(DatePattern.NORM_TIME_PATTERN);

    @Serial
    private static final long serialVersionUID = 4275011080066438360L;

    public CustomJavaTimeModule() {
        super(PackageVersion.VERSION);

        addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DATE_TIME_FORMATTER));
        addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DATE_TIME_FORMATTER));

        addSerializer(LocalDate.class, new LocalDateSerializer(DATE_FORMATTER));
        addDeserializer(LocalDate.class, new LocalDateDeserializer(DATE_FORMATTER));

        addSerializer(LocalTime.class, new LocalTimeSerializer(TIME_FORMATTER));
        addDeserializer(LocalTime.class, new LocalTimeDeserializer(TIME_FORMATTER));
    }
}
