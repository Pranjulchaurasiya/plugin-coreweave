package io.kestra.plugin.coreweave.vpcs;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.Vpc;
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
    title = "List CoreWeave VPCs",
    description = """
        Lists all Virtual Private Clouds (VPCs) in the CoreWeave account.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "List CoreWeave VPCs",
            full = true,
            code = """
                id: coreweave_list_vpcs
                namespace: company.team

                tasks:
                  - id: list_vpcs
                    type: io.kestra.plugin.coreweave.vpcs.List
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                """
        )
    }
)
public class List extends AbstractCoreWeaveTask implements RunnableTask<List.Output> {
    @Override
    public Output run(RunContext runContext) throws Exception {
        try (CoreWeaveClient client = createClient(runContext)) {
            java.util.List<Vpc> vpcs = client.listVpcs();
            return Output.builder()
                .vpcs(vpcs)
                .size(vpcs.size())
                .build();
        }
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "CoreWeave VPCs")
        private final java.util.List<Vpc> vpcs;

        @Schema(title = "Total number of VPCs returned")
        private final Integer size;
    }
}
