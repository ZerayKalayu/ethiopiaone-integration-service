package com.ethiopiaone.integration.infrastructure.config;

import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Stops {@code jackson-module-scala} from hijacking Hibernate's JSONB mapper.
 *
 * <p>Hibernate 6's default {@code JacksonJsonFormatMapper} builds its
 * {@code ObjectMapper} with {@code findAndRegisterModules()}, which scans
 * {@code META-INF/services/com.fasterxml.jackson.databind.Module}. Because
 * {@code org.camunda.feel:feel-engine} (the FEEL expression engine behind the
 * custom DMN kernel, deliberately retained after the Camunda/Zeebe removal)
 * drags in {@code jackson-module-scala_2.13} plus {@code scala-library}, that
 * scan registers the Scala module. Its effect is easy to under-estimate: only
 * <em>nested</em> objects are affected, so the column's own root value still
 * deserializes to a {@code java.util.LinkedHashMap} and a shallow
 * {@code (Map<String, Object>)} cast appears to work. One level deeper, however,
 * {@code fields.get("properties")} comes back as a
 * {@code scala.collection.immutable.Map} and the natural cast throws
 * {@code ClassCastException}.</p>
 *
 * <p>Measured on this classpath (see the session note): with
 * {@code findAndRegisterModules()}, root = {@code LinkedHashMap}, nested
 * {@code properties} = {@code scala.collection.immutable.Map$Map2}; with a plain
 * {@code JsonMapper}, root and nested are both {@code LinkedHashMap} and JSON
 * arrays are {@code ArrayList}.</p>
 *
 * <p>Two things this configuration deliberately is not:</p>
 * <ul>
 *   <li><b>Not a Spring bean of the mapper.</b> Hibernate resolves the
 *       {@code FormatMapper} strategy by <em>class name</em> from
 *       {@code MappingSettings.JSON_FORMAT_MAPPER} and instantiates it with
 *       {@code Class.newInstance()}. A {@code JacksonJsonFormatMapper} bean is
 *       therefore never consulted, and publishing one only looks like it works.</li>
 *   <li><b>Not the {@code JacksonJsonFormatMapper} subclass.</b> That class is
 *       {@code final}, so the only way to hand Hibernate a different
 *       {@code ObjectMapper} is to extend {@code AbstractJsonFormatMapper} and
 *       delegate — which is what {@link PlainJacksonJsonFormatMapper} does.</li>
 * </ul>
 *
 * <p>Spring MVC's own {@code ObjectMapper} is untouched
 * ({@code JacksonConfig.objectMapper()} still owns web binding); this only
 * affects columns Hibernate reads and writes itself.</p>
 */
@Configuration
public class HibernateJsonFormatConfig {

    /**
     * Replaces the auto-configured {@code FormatMapper} for every
     * {@code @JdbcTypeCode(SqlTypes.JSON)} / {@code JsonType} column.
     *
     * <p>{@code putIfAbsent} so a profile or test that has already chosen a
     * mapper keeps its choice.</p>
     */
    @Bean
    public HibernatePropertiesCustomizer hibernateJsonFormatMapperCustomizer() {
        return properties -> properties.putIfAbsent(
                "hibernate.type.json_format_mapper",
                (Class<?>) PlainJacksonJsonFormatMapper.class
        );
    }
}