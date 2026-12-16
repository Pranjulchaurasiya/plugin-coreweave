package io.kestra.plugin.coreweave.clusters;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.Cluster;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Getter
@NoArgsConstructor
@Schema(
    title = "List CoreWeave CKS clusters",
    description = """
        Lists all CoreWeave Kubernetes Service (CKS) clusters in the account, optionally filtered by availability zone.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "List CKS clusters",
            full = true,
            code = """
                id: coreweave_list_clusters
                namespace: company.team

                tasks:
                  - id: list_clusters
                    type: io.kestra.plugin.coreweave.clusters.List
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"

                  - id: log_results
                    type: io.kestra.plugin.core.log.Log
                    message: "Found {{ outputs.list_clusters.size }} clusters"
                """
        )
    }
)
public class List extends AbstractCoreWeaveTask implements RunnableTask<List.Output> {
    @PluginProperty(group = "advanced")
    @Schema(
        title = "Zone filter",
        description = """
            Optional availability zone code to filter returned clusters.
            """
    )
    private Property<String> zone;

    @Override
    public Output run(RunContext runContext) throws Exception {
        String zoneFilter = this.zone != null ? runContext.render(this.zone).as(String.class).orElse(null) : null;
        try (CoreWeaveClient client = createClient(runContext)) {
            java.util.List<Cluster> clusters = client.listClusters();
            if (zoneFilter != null && !zoneFilter.isBlank()) {
                clusters = clusters.stream()
                    .filter(c -> zoneFilter.equalsIgnoreCase(c.getZone()))
                    .toList();
            }
            return Output.builder()
                .clusters(clusters)
                .size(clusters.size())
                .build();
        }
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "CKS clusters")
        private final java.util.List<Cluster> clusters;

        @Schema(title = "Total number of clusters returned")
        private final Integer size;
    }
}
