package com.acme.tmsdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TmsDemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(TmsDemoApplication.class, args);
    }
}
