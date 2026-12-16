package io.kestra.plugin.coreweave.vpcs;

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
    title = "Delete a CoreWeave VPC",
    description = """
        Deletes a CoreWeave Virtual Private Cloud (VPC) by ID.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Delete a CoreWeave VPC",
            full = true,
            code = """
                id: coreweave_delete_vpc
                namespace: company.team

                tasks:
                  - id: delete_vpc
                    type: io.kestra.plugin.coreweave.vpcs.Delete
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    vpcId: "vpc-00000000-0000-0000-0000-000000000000"
                """
        )
    }
)
public class Delete extends AbstractCoreWeaveTask implements RunnableTask<VoidOutput> {
    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "VPC ID",
        description = """
            The unique identifier of the VPC to delete.
            """
    )
    private Property<String> vpcId;

    @Override
    public VoidOutput run(RunContext runContext) throws Exception {
        String renderedId = runContext.render(this.vpcId).as(String.class).orElseThrow();
        try (CoreWeaveClient client = createClient(runContext)) {
            client.deleteVpc(renderedId);
            runContext.logger().info("Deleted CoreWeave VPC {}", renderedId);
            return null;
        }
    }
}
