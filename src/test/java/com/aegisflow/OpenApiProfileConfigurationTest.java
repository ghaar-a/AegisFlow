
package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class OpenApiProfileConfigurationTest {

    private final YamlPropertySourceLoader loader =
            new YamlPropertySourceLoader();

    @Test
    void developmentProfileEnablesOpenApiDocumentation() throws IOException {
        PropertySource<?> properties = loadProfile("application-dev.yml");

        assertThat(properties.getProperty("springdoc.api-docs.enabled"))
                .isEqualTo(true);
        assertThat(properties.getProperty("springdoc.swagger-ui.enabled"))
                .isEqualTo(true);
    }

    @Test
    void productionProfileDisablesOpenApiDocumentation() throws IOException {
        PropertySource<?> properties = loadProfile("application-prod.yml");

        assertThat(properties.getProperty("springdoc.api-docs.enabled"))
                .isEqualTo(false);
        assertThat(properties.getProperty("springdoc.swagger-ui.enabled"))
                .isEqualTo(false);
    }

    private PropertySource<?> loadProfile(String filename) throws IOException {
        return loader.load(
                filename,
                new ClassPathResource(filename)
        ).getFirst();
    }
}
