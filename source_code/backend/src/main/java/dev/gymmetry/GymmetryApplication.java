package dev.gymmetry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GymmetryApplication {

    public static void main(String[] args) {
        // Start the Spring Boot web server
        SpringApplication.run(GymmetryApplication.class, args);
    }
}
