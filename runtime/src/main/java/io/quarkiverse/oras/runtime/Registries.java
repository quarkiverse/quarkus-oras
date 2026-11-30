package io.quarkiverse.oras.runtime;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.arc.Arc;
import land.oras.Registry;
import land.oras.auth.RegistriesConf;
import land.oras.policy.ContainersPolicy;

@Singleton
public class Registries {

    /**
     * Logger
     */
    private static final Logger LOG = LoggerFactory.getLogger(Registries.class);

    /**
     * Runtime configuration
     */
    private final RegistriesConfiguration registriesConfiguration;

    /**
     * Runtime configuration
     */
    private final RegistriesBuildConfiguration registriesBuildConfiguration;

    /**
     * Optional MeterRegistry for metrics - will be null if quarkus-micrometer is not present
     */
    @Inject
    Instance<MeterRegistry> meterRegistry;

    /**
     * Registries
     */
    private final ConcurrentMap<String, Registry> registries = new ConcurrentHashMap<>();

    public Registries(
            RegistriesBuildConfiguration registriesBuildConfiguration, RegistriesConfiguration registriesConfiguration) {
        this.registriesBuildConfiguration = registriesBuildConfiguration;
        this.registriesConfiguration = registriesConfiguration;
    }

    public static Registry fromName(String registryName) {
        return Arc.container().instance(Registries.class).get().getRegistry(registryName);
    }

    public Registry getRegistry(String registryName) {
        return registries.computeIfAbsent(registryName, this::createRegistry);
    }

    public Registry createRegistry(String registryName) {
        RegistryConfiguration configuration = getConfiguration(registryName);

        // Create a builder with defaults
        Registry.Builder builder = Registry.Builder.builder();

        // Default to true
        if (configuration.defaults().orElse(true)) {
            builder.defaults();
        }

        // Set the host if present
        if (configuration.host().isPresent()) {
            builder.withRegistry(configuration.host().get());
        }

        // Parallelism
        if (configuration.parallelism().isPresent()) {
            builder.withParallelism(configuration.parallelism().get());
        }

        // Policy
        if (configuration.policy().isPresent()) {
            builder.withPolicy(ContainersPolicy.newPolicy(configuration.policy().get()));
        }

        // Max tags
        if (configuration.maxPages().isPresent()) {
            builder.withTagListMaxPages(configuration.maxPages().get());
            builder.withReferrerListMaxPages(configuration.maxPages().get());
        }

        // Max retries
        if (configuration.maxRetries().isPresent()) {
            builder.withMaxRetries(configuration.maxRetries().get());
        }

        // Set authentication
        if (configuration.username().isPresent() && configuration.password().isPresent()) {
            builder.defaults(configuration.username().get(), configuration.password().get());
        } else if (configuration.token().isPresent()) {
            builder.withAuthToken(configuration.token().get());
        }

        if (!configuration.secure()) {
            builder.insecure();
        }

        // Set CA file if present
        if (configuration.caFile().isPresent()) {
            builder.withCaFile(configuration.caFile().get());
        }

        // Set CA bundle if present
        if (configuration.caBundle().isPresent()) {
            builder.withCaContent(configuration.caBundle().get());
        }

        // Lock transport to ignore registries.conf insecure flag
        if (configuration.transportLocked().isPresent()) {
            builder.withTransportLocked(configuration.transportLocked().get());
        }

        // Replace the registries.conf loaded by defaults
        if (configuration.registriesConf().isPresent()) {
            builder.withRegistriesConf(RegistriesConf.newConf(configuration.registriesConf().get()));
        }

        // Extraction limits
        ExtractionLimitsConfiguration.toExtractionLimits(configuration.extractionLimits())
                .ifPresent(builder::withExtractionLimits);

        // Set MeterRegistry if available (optional dependency)
        if (meterRegistry != null && !meterRegistry.isUnsatisfied()) {
            LOG.debug("Setting MeterRegistry for registry '{}'", registryName);
            builder.withMeterRegistry(meterRegistry.get());
        } else {
            LOG.debug("MeterRegistry not available for registry '{}' - continuing without metrics", registryName);
        }

        return builder.build();
    }

    private RegistryConfiguration getConfiguration(String registryName) {

        LOG.debug("Getting registry configuration for '{}'", registryName);
        registriesBuildConfiguration.getRegistries().forEach((key, value) -> {
            LOG.debug("Registry '{}' enabled '{}'", key, value.enabled());
        });

        if (!registriesBuildConfiguration.getRegistries().containsKey(registryName)) {
            throw new IllegalArgumentException("No Registry named '" + registryName + "' exists");
        }

        RegistryConfiguration configuration = registriesConfiguration.names().get(registryName);

        if (configuration == null) {
            throw new IllegalArgumentException("No registry configuration found for '" + registryName + "'");
        }
        return configuration;
    }
}
