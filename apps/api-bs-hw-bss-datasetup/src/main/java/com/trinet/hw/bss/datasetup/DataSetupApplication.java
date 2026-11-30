package com.trinet.hw.bss.datasetup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** BSS Data Setup API — yearly benefit plan setup workflow (BSS Data Setup TDD). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DataSetupApplication {
    public static void main(String[] args) {
        SpringApplication.run(DataSetupApplication.class, args);
    }
}
