package io.kestra.plugin.coreweave.clusters;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.models.tasks.VoidOutput;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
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
    title = "Delete a CoreWeave CKS cluster",
    description = """
        Deletes a CoreWeave Kubernetes Service (CKS) cluster by ID.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Delete a CKS cluster",
            full = true,
            code = """
                id: coreweave_delete_cluster
                namespace: company.team

                tasks:
                  - id: delete_cluster
                    type: io.kestra.plugin.coreweave.clusters.Delete
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    clusterId: "1063bce6-6e5b-4b0a-b73a-7e6106b2a77c"
                """
        )
    }
)
public class Delete extends AbstractCoreWeaveTask implements RunnableTask<VoidOutput> {
    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "Cluster ID",
        description = """
            The unique identifier of the CKS cluster to delete.
            """
    )
    private Property<String> clusterId;

    @Override
    public VoidOutput run(RunContext runContext) throws Exception {
        String renderedId = runContext.render(this.clusterId).as(String.class).orElseThrow();
        try (CoreWeaveClient client = createClient(runContext)) {
            client.deleteCluster(renderedId);
            runContext.logger().info("Deleted CoreWeave CKS cluster {}", renderedId);
            return null;
        }
    }
}
