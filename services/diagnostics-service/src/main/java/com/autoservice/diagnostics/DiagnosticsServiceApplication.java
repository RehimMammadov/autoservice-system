package com.autoservice.diagnostics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DiagnosticsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiagnosticsServiceApplication.class, args);
    }
}
