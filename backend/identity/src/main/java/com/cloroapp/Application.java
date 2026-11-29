package com.cloroapp;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@SecurityScheme(name = "session", type = SecuritySchemeType.HTTP, scheme = "bearer")
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
