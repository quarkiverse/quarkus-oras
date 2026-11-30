package io.quarkiverse.oras.runtime;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigGroup;
import land.oras.utils.ExtractionLimits;

@ConfigGroup
public interface ExtractionLimitsConfiguration {

    /**
     * Maximum number of bytes that can be extracted from an archive.
     * Defaults to the ORAS SDK default (10 GiB)
     *
     * @return The max bytes
     */
    Optional<Long> maxBytes();

    /**
     * Maximum number of entries that can be extracted from an archive.
     * Defaults to the ORAS SDK default (1,000,000)
     *
     * @return The max entries
     */
    Optional<Long> maxEntries();

    /**
     * Convert the configuration to ORAS extraction limits
     *
     * @param configuration The configuration
     * @return The extraction limits or empty if nothing is configured
     */
    static Optional<ExtractionLimits> toExtractionLimits(ExtractionLimitsConfiguration configuration) {
        if (configuration.maxBytes().isEmpty() && configuration.maxEntries().isEmpty()) {
            return Optional.empty();
        }
        ExtractionLimits limits = ExtractionLimits.DEFAULT;
        if (configuration.maxBytes().isPresent()) {
            limits = limits.withMaxBytes(configuration.maxBytes().get());
        }
        if (configuration.maxEntries().isPresent()) {
            limits = limits.withMaxEntries(configuration.maxEntries().get());
        }
        return Optional.of(limits);
    }
}
