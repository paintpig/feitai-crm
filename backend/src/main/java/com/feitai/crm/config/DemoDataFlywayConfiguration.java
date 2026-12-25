package com.feitai.crm.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.flywaydb.core.api.Location;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DemoDataFlywayConfiguration {

    private static final String DEMO_LOCATION = "classpath:db/demo";

    @Bean
    public FlywayConfigurationCustomizer demoDataFlywayCustomizer(
            @Value("${app.bootstrap.sample-data-enabled:false}") boolean sampleDataEnabled) {
        return configuration -> {
            if (!sampleDataEnabled) {
                return;
            }
            List<Location> locations =
                    new ArrayList<>(Arrays.asList(configuration.getLocations()));
            String descriptor = new Location(DEMO_LOCATION).getDescriptor();
            if (locations.stream().noneMatch(item -> descriptor.equals(item.getDescriptor()))) {
                locations.add(new Location(DEMO_LOCATION));
                configuration.locations(locations.toArray(new Location[0]));
            }
        };
    }
}
