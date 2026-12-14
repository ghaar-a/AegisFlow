package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class OpenApiIntegrationTest {

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void swaggerUiIsPubliclyAccessible() {
        EntityExchangeResult<String> result = restClient.get()
                .uri("/swagger-ui/index.html")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult();

        assertThat(result.getResponseBody()).isNotBlank();
    }

    @Test
    void openApiJsonIsPublicAndContainsExpectedMetadata() {
        EntityExchangeResult<String> result = restClient.get()
                .uri("/v3/api-docs")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult();

        String body = result.getResponseBody();
        assertThat(body).isNotBlank();

        JsonNode document = jsonMapper.readTree(body);

        assertThat(document.path("openapi").asString()).startsWith("3.");
        assertThat(document.path("info").path("title").asString())
                .isEqualTo("AegisFlow API");
        assertThat(document.path("info").path("version").asString())
                .isEqualTo("v1");
        assertThat(document.path("servers").get(0).path("url").asString())
                .isEqualTo("/api/v1");
        assertThat(document.path("components")
                .path("securitySchemes")
                .has("bearerAuth"))
                .isTrue();
        assertThat(document.path("paths").isObject()).isTrue();
        assertThat(document.path("paths").isEmpty()).isTrue();
    }

    @Test
    void openApiYamlIsPubliclyAccessible() {
        EntityExchangeResult<String> result = restClient.get()
                .uri("/v3/api-docs.yaml")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult();

        assertThat(result.getResponseBody())
                .contains("openapi: 3.")
                .contains("AegisFlow API")
                .contains("bearerAuth");
    }

    @Test
    void swaggerConfigurationIsPubliclyAccessible() {
        EntityExchangeResult<String> result = restClient.get()
                .uri("/v3/api-docs/swagger-config")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult();

        assertThat(result.getResponseBody()).isNotBlank();
    }

    @Test
    void routesOutsideDocumentationRequireAuthentication() {
        restClient.get()
                .uri("/internal-security-check")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED)
                .expectBody();
    }
}