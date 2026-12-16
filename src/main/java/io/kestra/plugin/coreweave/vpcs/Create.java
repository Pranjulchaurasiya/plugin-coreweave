package io.kestra.plugin.coreweave.vpcs;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.CreateVpcRequest;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.Vpc;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.VpcPrefix;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.List;

@SuperBuilder
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Getter
@NoArgsConstructor
@Schema(
    title = "Create a CoreWeave VPC",
    description = """
        Creates a Virtual Private Cloud (VPC) in the specified CoreWeave availability zone.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Create a CoreWeave VPC",
            full = true,
            code = """
                id: coreweave_create_vpc
                namespace: company.team

                tasks:
                  - id: create_vpc
                    type: io.kestra.plugin.coreweave.vpcs.Create
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    name: ml-vpc
                    zone: US-EAST-04A
                """
        )
    }
)
public class Create extends AbstractCoreWeaveTask implements RunnableTask<Create.Output> {
    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "VPC name",
        description = """
            Name of the CoreWeave VPC.
            """
    )
    private Property<String> name;

    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "Availability zone",
        description = """
            CoreWeave availability zone where the VPC will reside (e.g., `US-EAST-04A`).
            """
    )
    private Property<String> zone;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "VPC prefixes",
        description = """
            Optional list of CIDR prefixes for the VPC.
            """
    )
    private Property<List<VpcPrefix>> vpcPrefixes;

    @Override
    public Output run(RunContext runContext) throws Exception {
        String renderedName = runContext.render(this.name).as(String.class).orElseThrow();
        String renderedZone = runContext.render(this.zone).as(String.class).orElseThrow();
        List<VpcPrefix> renderedPrefixes = this.vpcPrefixes != null
            ? runContext.render(this.vpcPrefixes).asList(VpcPrefix.class)
            : null;

        try (CoreWeaveClient client = createClient(runContext)) {
            Vpc vpc = client.createVpc(
                CreateVpcRequest.builder()
                    .name(renderedName)
                    .zone(renderedZone)
                    .vpcPrefixes(renderedPrefixes != null && !renderedPrefixes.isEmpty() ? renderedPrefixes : null)
                    .build()
            );
            runContext.logger().info("Created CoreWeave VPC '{}' ({})", vpc.getName(), vpc.getId());
            return Output.builder()
                .id(vpc.getId())
                .status(vpc.getStatus())
                .vpc(vpc)
                .build();
        }
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Created VPC ID")
        private final String id;

        @Schema(title = "VPC status")
        private final String status;

        @Schema(title = "Created VPC details")
        private final Vpc vpc;
    }
}
