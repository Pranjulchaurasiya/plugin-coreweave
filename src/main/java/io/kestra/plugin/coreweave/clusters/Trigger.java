package io.kestra.plugin.coreweave.clusters;

import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.conditions.ConditionContext;
import io.kestra.core.models.executions.Execution;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.triggers.AbstractTrigger;
import io.kestra.core.models.triggers.PollingTriggerInterface;
import io.kestra.core.models.triggers.TriggerContext;
import io.kestra.core.models.triggers.TriggerOutput;
import io.kestra.core.models.triggers.TriggerService;
import io.kestra.core.runners.RunContext;
import io.kestra.core.storages.kv.KVEntry;
import io.kestra.core.storages.kv.KVMetadata;
import io.kestra.core.storages.kv.KVStore;
import io.kestra.core.storages.kv.KVValue;
import io.kestra.core.storages.kv.KVValueAndMetadata;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.Cluster;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
@Schema(
    title = "Trigger on CoreWeave CKS cluster state",
    description = """
        Polls CoreWeave CKS clusters and triggers an execution when a cluster newly matches the configured target status.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "React when a cluster becomes ready",
            full = true,
            code = """
                id: coreweave_ready
                namespace: company.team

                tasks:
                  - id: handle
                    type: io.kestra.plugin.core.log.Log
                    message: "Cluster ready: {{ trigger.clusterId }}"

                triggers:
                  - id: on_ready
                    type: io.kestra.plugin.coreweave.clusters.Trigger
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    status: STATUS_RUNNING
                    interval: PT5M
                """
        )
    }
)
public class Trigger extends AbstractTrigger implements PollingTriggerInterface, TriggerOutput<Trigger.Output> {
    @Builder.Default
    private final Duration interval = Duration.ofMinutes(5);

    @NotNull
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @PluginProperty(group = "connection", secret = true)
    @Schema(
        title = "CoreWeave API token",
        description = """
            Bearer API access token created in the CoreWeave Cloud Console. Store as a Kestra secret (e.g., `{{ secret('COREWEAVE_API_TOKEN') }}`).
            """
    )
    private Property<String> apiToken;

    @Builder.Default
    @PluginProperty(group = "connection")
    @Schema(
        title = "CoreWeave API base URL",
        description = """
            Base URL for the CoreWeave REST API (`https://api.coreweave.com`). Must use HTTPS on `coreweave.com`.
            """
    )
    private Property<String> apiUrl = Property.ofValue(CoreWeaveClient.DEFAULT_API_URL);

    @NotNull
    @Builder.Default
    @PluginProperty(group = "main")
    @Schema(
        title = "Target cluster status",
        description = """
            Cluster status to watch for (e.g., `STATUS_RUNNING` or `READY`).
            """
    )
    private Property<String> status = Property.ofValue("STATUS_RUNNING");

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Zone filter",
        description = """
            Optional availability zone code to restrict watched clusters.
            """
    )
    private Property<String> zone;

    protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
        String renderedToken = runContext.render(this.apiToken).as(String.class)
            .orElseThrow(() -> new IllegalArgumentException("Missing required property 'apiToken'"));
        String renderedUrl = runContext.render(this.apiUrl).as(String.class).orElse(CoreWeaveClient.DEFAULT_API_URL);
        return new CoreWeaveClient(runContext, renderedUrl, renderedToken);
    }

    @Override
    public Optional<Execution> evaluate(ConditionContext conditionContext, TriggerContext context) throws Exception {
        RunContext runContext = conditionContext.getRunContext();
        String targetStatus = runContext.render(this.status).as(String.class).orElse("STATUS_RUNNING");
        String zoneFilter = this.zone != null ? runContext.render(this.zone).as(String.class).orElse(null) : null;

        List<Cluster> matching;
        try (CoreWeaveClient client = createClient(runContext)) {
            matching = client.listClusters().stream()
                .filter(c -> zoneFilter == null || zoneFilter.isBlank() || zoneFilter.equalsIgnoreCase(c.getZone()))
                .filter(c -> Create.matchesStatus(c.getStatus(), targetStatus))
                .toList();
        }

        String watermarkKey = "coreweave_clusters_"
            + URLEncoder.encode(context.getFlowId(), StandardCharsets.UTF_8) + "_"
            + URLEncoder.encode(this.getId(), StandardCharsets.UTF_8) + "_"
            + URLEncoder.encode(targetStatus, StandardCharsets.UTF_8);

        KVStore kv = runContext.namespaceKv(context.getNamespace());
        Set<String> previousIds = readWatermark(runContext, kv, watermarkKey);
        Set<String> currentIds = matching.stream()
            .map(Cluster::getId)
            .filter(id -> id != null && !id.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));

        List<Cluster> newlyMatched = matching.stream()
            .filter(c -> c.getId() != null && !previousIds.contains(c.getId()))
            .toList();

        if (!currentIds.equals(previousIds)) {
            kv.put(watermarkKey, new KVValueAndMetadata(new KVMetadata(null, (Duration) null), String.join(",", currentIds)));
        }

        if (newlyMatched.isEmpty()) {
            return Optional.empty();
        }

        Cluster first = newlyMatched.getFirst();
        runContext.logger().info("CoreWeave CKS cluster '{}' ({}) reached status {}", first.getName(), first.getId(), first.getStatus());

        Execution execution = TriggerService.generateExecution(
            this,
            conditionContext,
            context,
            Output.builder()
                .clusterId(first.getId())
                .name(first.getName())
                .status(first.getStatus())
                .clusters(newlyMatched)
                .build()
        );
        return Optional.of(execution);
    }

    private static Set<String> readWatermark(RunContext runContext, KVStore kv, String key) {
        try {
            Optional<KVEntry> entry = kv.get(key);
            if (entry.isEmpty()) {
                return Set.of();
            }
            Optional<KVValue> value = kv.getValue(key);
            if (value.isEmpty() || value.get().value() == null) {
                return Set.of();
            }
            String raw = value.get().value().toString().trim();
            if (raw.isEmpty()) {
                return Set.of();
            }
            return new LinkedHashSet<>(List.of(raw.split(",")));
        } catch (Exception e) {
            runContext.logger().warn("Failed to read CoreWeave trigger watermark '{}': {}", key, e.getMessage());
            return Set.of();
        }
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Primary matching cluster ID")
        private final String clusterId;

        @Schema(title = "Primary matching cluster name")
        private final String name;

        @Schema(title = "Primary matching cluster status")
        private final String status;

        @Schema(title = "Newly matched clusters")
        private final List<Cluster> clusters;
    }
}
