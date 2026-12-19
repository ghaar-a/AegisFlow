
package com.aegisflow.adapter.in.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SecurityProblemHandlerTest {

    private static final String REQUEST_URI = "/api/v1/releases";

    private JsonMapper jsonMapper;
    private SecurityProblemHandler handler;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        handler = new SecurityProblemHandler(jsonMapper);

        request = new MockHttpServletRequest();
        request.setRequestURI(REQUEST_URI);

        response = new MockHttpServletResponse();
    }

    @Test
    void authenticationFailureReturnsCompleteUnauthorizedProblem()
            throws Exception {

        handler.commence(
                request,
                response,
                new InsufficientAuthenticationException(
                        "Sensitive authentication implementation detail"
                )
        );

        assertThat(response.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED.value());

        assertProblemContentType();

        assertThat(response.getCharacterEncoding())
                .isEqualTo(StandardCharsets.UTF_8.name());
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE))
                .isEqualTo("Bearer");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("no-store");

        JsonNode problem = jsonMapper.readTree(
                response.getContentAsByteArray()
        );

        assertThat(problem.path("type").asString())
                .isEqualTo(
                        "urn:aegisflow:problem:authentication-required"
                );
        assertThat(problem.path("title").asString())
                .isEqualTo("Authentication required");
        assertThat(problem.path("status").asInt())
                .isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(problem.path("detail").asString())
                .isEqualTo(
                        "Valid authentication credentials are required."
                );
        assertThat(problem.path("instance").asString())
                .isEqualTo(REQUEST_URI);

        assertThat(response.getContentAsString())
                .doesNotContain(
                        "Sensitive authentication implementation detail"
                );
    }

    @Test
    void accessDeniedReturnsCompleteForbiddenProblem()
            throws Exception {

        handler.handle(
                request,
                response,
                new AccessDeniedException(
                        "Sensitive authorization implementation detail"
                )
        );

        assertThat(response.getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN.value());

        assertProblemContentType();

        assertThat(response.getCharacterEncoding())
                .isEqualTo(StandardCharsets.UTF_8.name());
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("no-store");
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE))
                .isNull();

        JsonNode problem = jsonMapper.readTree(
                response.getContentAsByteArray()
        );

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:access-denied");
        assertThat(problem.path("title").asString())
                .isEqualTo("Access denied");
        assertThat(problem.path("status").asInt())
                .isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(problem.path("detail").asString())
                .isEqualTo(
                        "You do not have permission to access this resource."
                );
        assertThat(problem.path("instance").asString())
                .isEqualTo(REQUEST_URI);

        assertThat(response.getContentAsString())
                .doesNotContain(
                        "Sensitive authorization implementation detail"
                );
    }

    private void assertProblemContentType() {
        MediaType contentType = MediaType.parseMediaType(
                response.getContentType()
        );

        assertThat(contentType.isCompatibleWith(
                MediaType.APPLICATION_PROBLEM_JSON
        )).isTrue();

        assertThat(contentType.getCharset())
                .isEqualTo(StandardCharsets.UTF_8);
    }
}
