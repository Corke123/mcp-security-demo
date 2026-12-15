package com.productdock.conferenceapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ConferenceAppApplication {

    static void main(String[] args) {
        SpringApplication.run(ConferenceAppApplication.class, args);
    }

}
