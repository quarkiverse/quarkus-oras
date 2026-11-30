package io.quarkiverse.oras.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.oras.runtime.Registries;
import io.quarkiverse.oras.runtime.RegistriesConfiguration;
import io.quarkiverse.oras.runtime.RegistryConfiguration;
import io.quarkus.test.QuarkusExtensionTest;
import land.oras.ContainerRef;
import land.oras.Registry;
import land.oras.utils.ExtractionLimits;

class RegistryExtendedConfigurationTest {

    @Inject
    RegistriesConfiguration registriesConfiguration;

    @Inject
    Registries registries;

    @RegisterExtension
    static final QuarkusExtensionTest config = new QuarkusExtensionTest()
            .withConfigurationResource("registry-extended.properties");

    @Test
    void shouldMapConfiguration() {
        RegistryConfiguration configuration = registriesConfiguration.names().get("locked");
        assertEquals(true, configuration.transportLocked().orElseThrow());
        assertEquals(List.of(Path.of("src/test/resources/registries.conf")), configuration.registriesConf().orElseThrow());
        assertEquals(1024L, configuration.extractionLimits().maxBytes().orElseThrow());
        assertEquals(10L, configuration.extractionLimits().maxEntries().orElseThrow());

        RegistryConfiguration unlocked = registriesConfiguration.names().get("unlocked");
        assertFalse(unlocked.transportLocked().isPresent());
        assertFalse(unlocked.extractionLimits().maxBytes().isPresent());
        assertFalse(unlocked.extractionLimits().maxEntries().isPresent());
    }

    @Test
    void shouldLoadRegistriesConf() {
        Registry registry = registries.getRegistry("unlocked");
        assertTrue(registry.getRegistriesConf().hasAlias("myalias"), "Alias from registries.conf should be loaded");
    }

    @Test
    void shouldLockTransport() {
        ContainerRef ref = ContainerRef.parse("localhost:5000/library/alpine:latest");
        assertTrue(ref.isInsecure(registries.getRegistry("unlocked")),
                "Insecure flag from registries.conf should apply when transport is not locked");
        assertFalse(ref.isInsecure(registries.getRegistry("locked")),
                "Insecure flag from registries.conf should be ignored when transport is locked");
    }

    @Test
    void shouldApplyExtractionLimits() throws Exception {
        ExtractionLimits limits = extractionLimits(registries.getRegistry("locked"));
        assertEquals(1024L, limits.getMaxBytes());
        assertEquals(10L, limits.getMaxEntries());

        ExtractionLimits defaults = extractionLimits(registries.getRegistry("unlocked"));
        assertEquals(ExtractionLimits.DEFAULT_MAX_BYTES, defaults.getMaxBytes());
        assertEquals(ExtractionLimits.DEFAULT_MAX_ENTRIES, defaults.getMaxEntries());
    }

    // No public accessor on Registry
    private static ExtractionLimits extractionLimits(Registry registry) throws Exception {
        Field field = Registry.class.getDeclaredField("extractionLimits");
        field.setAccessible(true);
        return (ExtractionLimits) field.get(registry);
    }

}
