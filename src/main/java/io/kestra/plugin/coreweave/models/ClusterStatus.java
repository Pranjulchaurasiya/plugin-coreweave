package io.kestra.plugin.coreweave.models;

import java.util.Locale;
import java.util.Optional;

/**
 * Known lifecycle statuses for CoreWeave Kubernetes Service (CKS) clusters.
 */
public enum ClusterStatus {
    RUNNING,
    CREATING,
    UPDATING,
    DELETING,
    FAILED;

    /**
     * Parses a raw CoreWeave API cluster status string (for example {@code STATUS_RUNNING} or {@code RUNNING}).
     */
    public static Optional<ClusterStatus> fromApiStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return Optional.empty();
        }
        var normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("STATUS_")) {
            normalized = normalized.substring("STATUS_".length());
        }
        if ("READY".equals(normalized)) {
            normalized = "RUNNING";
        }
        try {
            return Optional.of(ClusterStatus.valueOf(normalized));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
