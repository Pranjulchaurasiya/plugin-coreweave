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
import jakarta.validation.constraints.NotNull;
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
    title = "Get a CoreWeave CKS cluster",
    description = """
        Retrieves details for a CoreWeave Kubernetes Service (CKS) cluster by ID.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Get details of a CKS cluster",
            full = true,
            code = """
                id: coreweave_get_cluster
                namespace: company.team

                tasks:
                  - id: get_cluster
                    type: io.kestra.plugin.coreweave.clusters.Get
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    clusterId: "1063bce6-6e5b-4b0a-b73a-7e6106b2a77c"
                """
        )
    }
)
public class Get extends AbstractCoreWeaveTask implements RunnableTask<Get.Output> {
    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "Cluster ID",
        description = """
            The unique identifier of the CKS cluster.
            """
    )
    private Property<String> clusterId;

    @Override
    public Output run(RunContext runContext) throws Exception {
        String renderedId = runContext.render(this.clusterId).as(String.class).orElseThrow();
        try (CoreWeaveClient client = createClient(runContext)) {
            Cluster cluster = client.getCluster(renderedId);
            return Output.builder()
                .id(cluster.getId())
                .status(cluster.getStatus())
                .apiServerEndpoint(cluster.getApiServerEndpoint())
                .cluster(cluster)
                .build();
        }
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Cluster ID")
        private final String id;

        @Schema(title = "Cluster status")
        private final String status;

        @Schema(title = "Kubernetes API server endpoint")
        private final String apiServerEndpoint;

        @Schema(title = "Full cluster details")
        private final Cluster cluster;
    }
}
