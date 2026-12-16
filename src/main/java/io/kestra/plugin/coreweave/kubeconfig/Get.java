package io.kestra.plugin.coreweave.kubeconfig;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.core.serializers.JacksonMapper;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SuperBuilder
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Getter
@NoArgsConstructor
@Schema(
    title = "Generate a kubeconfig for a CoreWeave CKS cluster",
    description = """
        Fetches the cluster API server endpoint from CoreWeave CKS and builds a standard kubeconfig YAML ready to pass to `plugin-kubernetes` tasks.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Generate kubeconfig for a CKS cluster",
            full = true,
            code = """
                id: coreweave_kubeconfig
                namespace: company.team

                tasks:
                  - id: kubeconfig
                    type: io.kestra.plugin.coreweave.kubeconfig.Get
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

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @PluginProperty(group = "connection", secret = true)
    @Schema(
        title = "Kubernetes bearer token override",
        description = """
            Optional bearer token to embed in the kubeconfig. Defaults to `apiToken` (CoreWeave Managed Auth).
            """
    )
    private Property<String> token;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Certificate authority data",
        description = """
            Optional base64-encoded TLS certificate authority data for the cluster.
            """
    )
    private Property<String> certificateAuthorityData;

    @Builder.Default
    @PluginProperty(group = "advanced")
    @Schema(
        title = "Insecure skip TLS verify",
        description = """
            When true, sets `insecure-skip-tls-verify: true` in the generated kubeconfig cluster entry.
            """
    )
    private Property<Boolean> insecureSkipTlsVerify = Property.ofValue(false);

    @Override
    public Output run(RunContext runContext) throws Exception {
        String renderedClusterId = runContext.render(this.clusterId).as(String.class).orElseThrow();
        String renderedToken = this.token != null
            ? runContext.render(this.token).as(String.class).orElse(null)
            : null;
        if (renderedToken == null || renderedToken.isBlank()) {
            renderedToken = runContext.render(this.getApiToken()).as(String.class).orElseThrow();
        }
        String caData = this.certificateAuthorityData != null
            ? runContext.render(this.certificateAuthorityData).as(String.class).orElse(null)
            : null;
        boolean skipTls = runContext.render(this.insecureSkipTlsVerify).as(Boolean.class).orElse(false);

        try (CoreWeaveClient client = createClient(runContext)) {
            Cluster cluster = client.getCluster(renderedClusterId);
            String endpoint = cluster.getApiServerEndpoint();
            if (endpoint == null || endpoint.isBlank()) {
                throw new IllegalStateException("Cluster " + renderedClusterId + " has no apiServerEndpoint yet (status=" + cluster.getStatus() + ")");
            }
            String server = endpoint.startsWith("http://") || endpoint.startsWith("https://")
                ? endpoint
                : "https://" + endpoint;
            String clusterName = cluster.getName() != null && !cluster.getName().isBlank()
                ? cluster.getName()
                : renderedClusterId;

            Map<String, Object> clusterEntry = new LinkedHashMap<>();
            clusterEntry.put("server", server);
            if (caData != null && !caData.isBlank()) {
                clusterEntry.put("certificate-authority-data", caData);
            } else if (skipTls) {
                clusterEntry.put("insecure-skip-tls-verify", true);
            }

            Map<String, Object> kubeconfig = new LinkedHashMap<>();
            kubeconfig.put("apiVersion", "v1");
            kubeconfig.put("kind", "Config");
            kubeconfig.put("clusters", List.of(Map.of("name", clusterName, "cluster", clusterEntry)));
            kubeconfig.put("contexts", List.of(Map.of(
                "name", clusterName,
                "context", Map.of("cluster", clusterName, "user", "coreweave")
            )));
            kubeconfig.put("current-context", clusterName);
            kubeconfig.put("users", List.of(Map.of(
                "name", "coreweave",
                "user", Map.of("token", renderedToken)
            )));

            String yamlContent = JacksonMapper.ofYaml().writeValueAsString(kubeconfig);
            runContext.logger().info("Generated kubeconfig for CoreWeave CKS cluster '{}' ({})", clusterName, server);
            return Output.builder()
                .clusterName(clusterName)
                .server(server)
                .content(yamlContent)
                .build();
        }
    }

    @Builder
    @Getter
    @ToString
    @EqualsAndHashCode
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Cluster name in the kubeconfig")
        private final String clusterName;

        @Schema(title = "Kubernetes API server URL")
        private final String server;

        @ToString.Exclude
        @EqualsAndHashCode.Exclude
        @Schema(title = "Generated kubeconfig YAML content")
        private final String content;
    }
}
