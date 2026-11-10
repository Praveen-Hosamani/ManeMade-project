package com.manemade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {
        "com.manemade.config",
        "com.manemade.controller",
        "com.manemade.model",
        "com.manemade.repository",
        "com.manemade.service"
})
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

}
