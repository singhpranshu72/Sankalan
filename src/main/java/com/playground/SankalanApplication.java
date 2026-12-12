package com.playground;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SankalanApplication {

    public static void main(String[] args) {
        SpringApplication.run(SankalanApplication.class, args);
    }
}
