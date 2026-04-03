package com.example.auditlogging.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring Boot Audit Logging API")
                        .version("1.0.0")
                        .description("""
                                Industry-standard audit logging demo using Spring Data JPA Auditing.
                                
                                **How to use:**
                                Pass the `X-User-Name` header on write operations (POST / PUT / PATCH / DELETE)
                                to identify who is making the change.  The value is automatically recorded
                                in both the entity's `createdBy`/`updatedBy` fields and the dedicated
                                `audit_logs` table.
                                
                                Explore the **H2 Console** at `/h2-console` (JDBC URL: `jdbc:h2:mem:auditdb`, user: `sa`).
                                """)
                        .contact(new Contact()
                                .name("Audit Logging Demo")
                                .email("demo@example.com"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")));
    }

    /**
     * Adds the X-User-Name header as a global parameter on every operation
     * so it is visible (and fillable) in Swagger UI without repeating it on
     * each controller method.
     */
    @Bean
    public OperationCustomizer globalHeaderCustomizer() {
        return (operation, handlerMethod) -> {
            operation.addParametersItem(new Parameter()
                    .in("header")
                    .name("X-User-Name")
                    .description("Username of the person making the request (audit actor)")
                    .required(false)
                    .schema(new StringSchema().example("admin")));
            return operation;
        };
    }
}
