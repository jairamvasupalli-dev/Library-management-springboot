package com.example.library.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger metadata. UI served at {@code /swagger-ui.html}.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Library Management API",
                version = "1.0.0",
                description = "REST API to manage a book catalog and member borrowing.",
                contact = @Contact(name = "Library Team")
        )
)
public class OpenApiConfig {
}
