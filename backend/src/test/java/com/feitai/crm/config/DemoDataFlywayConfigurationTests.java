package com.feitai.crm.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.flywaydb.core.api.Location;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;

class DemoDataFlywayConfigurationTests {

    private final DemoDataFlywayConfiguration configuration =
            new DemoDataFlywayConfiguration();

    @Test
    void productionLocationsExcludeDemoData() {
        FluentConfiguration flyway = new FluentConfiguration()
                .locations("classpath:db/migration");

        configuration.demoDataFlywayCustomizer(false).customize(flyway);

        Set<String> descriptors = descriptors(flyway);
        assertTrue(descriptors.contains("classpath:db/migration"));
        assertFalse(descriptors.contains("classpath:db/demo"));
    }

    @Test
    void developmentLocationsIncludeDemoDataWithoutDuplicates() {
        FluentConfiguration flyway = new FluentConfiguration()
                .locations("classpath:db/migration");
        FlywayConfigurationCustomizer customizer =
                configuration.demoDataFlywayCustomizer(true);

        customizer.customize(flyway);
        customizer.customize(flyway);

        Set<String> descriptors = descriptors(flyway);
        assertTrue(descriptors.contains("classpath:db/migration"));
        assertTrue(descriptors.contains("classpath:db/demo"));
        assertTrue(
                Arrays.stream(flyway.getLocations())
                        .filter(location -> "classpath:db/demo".equals(location.getDescriptor()))
                        .count()
                        == 1);
    }

    private Set<String> descriptors(FluentConfiguration flyway) {
        return Arrays.stream(flyway.getLocations())
                .map(Location::getDescriptor)
                .collect(Collectors.toSet());
    }
}
