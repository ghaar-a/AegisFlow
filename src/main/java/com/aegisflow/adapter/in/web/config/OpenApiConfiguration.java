
package com.aegisflow.adapter.in.web.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;

import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(
        info = @Info(
                title = "AegisFlow API",
                version = "v1",
                description = """
                        API for application security posture management,
                        vulnerability analysis, risk assessment and security
                        policy enforcement.
                        """
        ),
        servers = {
                @Server(
                        url = "/api/v1",
                        description = "AegisFlow API v1"
                )
        }
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "JWT access token issued by the configured identity provider."
)
public class OpenApiConfiguration {
}
