package com.gradesystem.grade.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Spring Boot 4 使用 Jackson 3，统一日期与日期时间的 JSON 格式。 */
@Configuration
public class JacksonConfig {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Bean
    JsonMapperBuilderCustomizer gradeTimeCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("grade-time-format");
            module.addSerializer(LocalDateTime.class, new DateTimeSerializer());
            module.addSerializer(LocalDate.class, new DateSerializer());
            // MyBatis 查询结果中的 DATE / DATETIME 列可能以 java.sql.Date / java.sql.Timestamp 返回
            module.addSerializer(java.sql.Date.class, new SqlDateSerializer());
            module.addSerializer(Timestamp.class, new SqlTimestampSerializer());
            module.addDeserializer(LocalDateTime.class, new DateTimeDeserializer());
            module.addDeserializer(LocalDate.class, new DateDeserializer());
            builder.addModule(module);
        };
    }

    static final class DateTimeSerializer extends StdSerializer<LocalDateTime> {
        DateTimeSerializer() { super(LocalDateTime.class); }
        @Override public void serialize(LocalDateTime value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
            gen.writeString(DATE_TIME.format(value));
        }
    }
    static final class DateSerializer extends StdSerializer<LocalDate> {
        DateSerializer() { super(LocalDate.class); }
        @Override public void serialize(LocalDate value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
            gen.writeString(DATE.format(value));
        }
    }
    static final class SqlDateSerializer extends StdSerializer<java.sql.Date> {
        SqlDateSerializer() { super(java.sql.Date.class); }
        @Override public void serialize(java.sql.Date value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
            gen.writeString(DATE.format(value.toLocalDate()));
        }
    }
    static final class SqlTimestampSerializer extends StdSerializer<Timestamp> {
        SqlTimestampSerializer() { super(Timestamp.class); }
        @Override public void serialize(Timestamp value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
            gen.writeString(DATE_TIME.format(value.toLocalDateTime()));
        }
    }
    static final class DateTimeDeserializer extends ValueDeserializer<LocalDateTime> {
        @Override public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
            String text = p.getString();
            if (text == null || text.isBlank()) return null;
            try { return LocalDateTime.parse(text.trim(), DATE_TIME); }
            catch (DateTimeParseException e1) {
                try { return LocalDateTime.parse(text.trim()); }
                catch (DateTimeParseException e2) { throw new JacksonException("日期时间格式应为 yyyy-MM-dd HH:mm:ss") { }; }
            }
        }
    }
    static final class DateDeserializer extends ValueDeserializer<LocalDate> {
        @Override public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
            String text = p.getString();
            if (text == null || text.isBlank()) return null;
            try { return LocalDate.parse(text.trim(), DATE); }
            catch (DateTimeParseException e1) {
                try { return LocalDate.parse(text.trim()); }
                catch (DateTimeParseException e2) { throw new JacksonException("日期格式应为 yyyy-MM-dd") { }; }
            }
        }
    }
}