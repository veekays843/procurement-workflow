package io.github.veekays843.procurement;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(title = "Procurement Workflow API", version = "0.1.0",
                description = "Requisitions, multi-level approvals and purchase orders. "
                        + "Get a token from POST /api/auth/token (HTTP Basic), then authorise with it."),
        security = @SecurityRequirement(name = "bearer"))
@SecurityScheme(name = "bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@SecurityScheme(name = "basic", type = SecuritySchemeType.HTTP, scheme = "basic")
public class ProcurementWorkflowApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProcurementWorkflowApplication.class, args);
    }
}
