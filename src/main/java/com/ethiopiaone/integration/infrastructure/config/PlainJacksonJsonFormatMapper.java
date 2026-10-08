package com.ethiopiaone.integration.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.hibernate.type.format.AbstractJsonFormatMapper;
import org.hibernate.type.format.jackson.JacksonJsonFormatMapper;

import java.lang.reflect.Type;

/**
 * The {@code FormatMapper} Hibernate uses for every {@code jsonb} column,
 * built on an {@link ObjectMapper} that does <em>not</em> auto-discover modules.
 *
 * <p>Hibernate resolves this strategy by class name
 * ({@code hibernate.type.json_format_mapper}) and instantiates it reflectively
 * through {@code Class.newInstance()}, so it must be a public type with a
 * public no-arg constructor, and it cannot be a Spring bean. See
 * {@link HibernateJsonFormatConfig} for why the default mapper is not usable
 * here and why this class exists instead of a plain {@code JacksonJsonFormatMapper}
 * (which is {@code final}).</p>
 */
public class PlainJacksonJsonFormatMapper extends AbstractJsonFormatMapper {

    private final JacksonJsonFormatMapper delegate = new JacksonJsonFormatMapper(plainMapper());

    public PlainJacksonJsonFormatMapper() {
        // public no-arg constructor: required by Hibernate's strategy selector.
    }

    /**
     * Deliberately <em>not</em> {@code findAndRegisterModules()}: that is what
     * pulls in {@code jackson-module-scala} and turns nested JSON objects into
     * Scala collections.
     */
    private static ObjectMapper plainMapper() {
        return JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .build();
    }

    @Override
    protected <T> T fromString(CharSequence json, Type type) {
        return delegate.fromString(json, type);
    }

    @Override
    protected <T> String toString(T value, Type type) {
        return delegate.toString(value, type);
    }
}