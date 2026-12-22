package dev.stageflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point. {@code @SpringBootApplication} = {@code @Configuration}
 * + {@code @EnableAutoConfiguration} + {@code @ComponentScan} of this package and sub-packages.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class StageFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(StageFlowApplication.class, args);
    }
}
