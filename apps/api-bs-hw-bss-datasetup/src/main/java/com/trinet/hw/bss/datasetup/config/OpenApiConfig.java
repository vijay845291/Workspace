package com.trinet.hw.bss.datasetup.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI header for Swagger UI; the local header authentication is declared so "Authorize" sends both headers. */
@Configuration
public class OpenApiConfig {

    private static final String USER_ID = "X-User-Id";
    private static final String USER_ROLE = "X-User-Role";

    @Bean
    OpenAPI bssOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("BSS Data Setup API")
                        .version("v1")
                        .description("Yearly BSS benefit-plan data setup: renewal windows, setup workflow, plan-year configuration, "
                                + "validation and the live offering. Errors are RFC 7807 problems."))
                .components(new Components()
                        .addSecuritySchemes(USER_ID, header(USER_ID, "Caller's user id"))
                        .addSecuritySchemes(USER_ROLE, header(USER_ROLE, "ADMIN, CDM, BUSINESS, VIEWER or SERVICE")))
                .addSecurityItem(new SecurityRequirement().addList(USER_ID).addList(USER_ROLE));
    }

    private static SecurityScheme header(String name, String description) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(name).description(description);
    }
}
