package com.portalcontador;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PortalContadorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PortalContadorApplication.class, args);
    }
}
