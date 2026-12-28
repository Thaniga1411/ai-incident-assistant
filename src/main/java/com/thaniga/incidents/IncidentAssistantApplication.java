package com.thaniga.incidents;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class IncidentAssistantApplication {
    public static void main(String[] args) {
        SpringApplication.run(IncidentAssistantApplication.class, args);
    }
}
