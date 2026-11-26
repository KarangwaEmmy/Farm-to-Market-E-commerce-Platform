package com.farmtomarket.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI farmToMarketOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Farm-to-Market API")
                        .description("""
                                RESTful API of the Farm-to-Market agricultural e-commerce and
                                supply chain platform. It connects farmers directly with buyers and
                                covers authentication, farmer verification, farms and crops, product
                                catalogue, listings with volume-based pricing, inventory with
                                transactional reservations, multi-seller checkout, order fulfilment,
                                shipments, notifications and reporting.

                                Use the Authentication folder to log in and then click Authorize
                                with the returned bearer access token.
                                """)
                        .version("1.0.0")
                        .contact(new Contact().name("Farm-to-Market Platform").email("support@farmtomarket.rw"))
                        .license(new License().name("Educational use")))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the access token returned by /api/v1/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
