package com.placemate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point. @SpringBootApplication = @Configuration + @EnableAutoConfiguration + @ComponentScan.
 * It scans this package (com.placemate) and all sub-packages for @Component, @Service, @Entity ... classes.
 */
@SpringBootApplication
public class PlaceMateApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlaceMateApplication.class, args);
    }
}
