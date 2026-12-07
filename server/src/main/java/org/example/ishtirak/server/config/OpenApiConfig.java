package org.example.ishtirak.server.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Describes the REST API for springdoc-openapi. The generated document is served at /v3/api-docs
 * and the interactive Swagger UI at /swagger-ui.html; both are public, the API itself is not.
 * To try a protected service in the UI: call POST /api/auth/login, copy the token of the answer,
 * press "Authorize" and paste it.
 */
@Configuration
public class OpenApiConfig {
    private static final String BEARER = "bearer-jwt";

    /**
     * @return the general information of the API and the JWT bearer scheme required by every
     *         service except the login
     */
    @Bean
    public OpenAPI ishtirakOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Ishtirak API")
                        .version("1.0")
                        .description("""
                                REST API of Ishtirak, the billing system of a neighbourhood generator operator.

                                **Authentication.** Call `POST /api/auth/login`, then send the token of the answer \
                                with every request: `Authorization: Bearer <token>`. Roles: ADMIN and COLLECTOR.

                                **Errors.** Every error has the same JSON body: \
                                `{status, code, message, fieldErrors[], timestamp}`. \
                                400 `VALIDATION_ERROR` (with `fieldErrors`), 401 `UNAUTHORIZED` / `INVALID_TOKEN` / \
                                `TOKEN_EXPIRED` / `INVALID_CREDENTIALS`, 403 `FORBIDDEN` / `ACCOUNT_DISABLED`, \
                                404 `NOT_FOUND`, 409 with a business code such as `OVERPAYMENT`.

                                **gRPC.** The read-only lists, the reports and the billing run are also offered \
                                over gRPC on port 9090 (see the .proto files of the common module)."""))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("The token returned by POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
