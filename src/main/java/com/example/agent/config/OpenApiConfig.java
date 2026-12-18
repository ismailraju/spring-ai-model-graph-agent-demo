package com.example.agent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI agentOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring AI ModelGraphAgent Demo API")
                        .version("v1")
                        .description("Demo API for a typed graph-based payment-support agent. "
                                + "It demonstrates classification, conditional routing, tool execution, "
                                + "human-in-the-loop approval, checkpointing, and resume."));
    }
}
