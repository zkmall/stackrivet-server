package com.stackrivet.app;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * StackRivet boot entry point.
 * <p>
 * Scans across every {@code com.stackrivet.*} module so the modular monolith
 * assembles into a single fat jar. Mappers live under
 * {@code com.stackrivet.<module>.**.mapper}; the {@link MapperScan} annotation
 * registers them with MyBatis-Plus regardless of which sub-module they live in.
 */
@SpringBootApplication(scanBasePackages = "com.stackrivet")
@MapperScan(basePackages = "com.stackrivet.**.mapper")
public class StackRivetApplication {

    public static void main(String[] args) {
        SpringApplication.run(StackRivetApplication.class, args);
    }
}
