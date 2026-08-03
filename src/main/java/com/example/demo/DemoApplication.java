package com.example.demo;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    /**
     * A single injected clock, so every "when did this happen" timestamp in the app comes from one
     * place. Makes the service layer trivially testable — tests can hand in a fixed Clock instead
     * of depending on the wall clock.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
