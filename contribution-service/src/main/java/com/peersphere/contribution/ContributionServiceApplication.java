package com.peersphere.contribution;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ContributionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContributionServiceApplication.class, args);
    }
}
