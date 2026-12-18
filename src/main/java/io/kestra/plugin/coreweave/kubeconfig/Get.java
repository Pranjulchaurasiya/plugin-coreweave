package io.kestra.plugin.coreweave.kubeconfig;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.models.tasks.common.EncryptedString;
import io.kestra.core.runners.RunContext;
import io.kestra.core.serializers.JacksonMapper;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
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

        The kubeconfig embeds a bearer token (`token`, or `apiToken` by default). The `content` output is encrypted only when the Kestra instance has an encryption key (`kestra.encryption.secret-key`). Without one, Kestra stores it in plain text and the task logs a warning.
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

    @Override
    public Output run(RunContext runContext) throws Exception {
        var rClusterId = requireProperty(runContext, this.clusterId, "clusterId");
        var rToken = this.token != null
            ? runContext.render(this.token).as(String.class).orElse(null)
            : null;
        if (rToken == null || rToken.isBlank()) {
            rToken = requireProperty(runContext, this.getApiToken(), "apiToken");
        }
        var rCaData = this.certificateAuthorityData != null
            ? runContext.render(this.certificateAuthorityData).as(String.class).orElse(null)
            : null;

        try (var client = createClient(runContext)) {
            var cluster = client.getCluster(rClusterId);
            var endpoint = cluster.getApiServerEndpoint();
            if (endpoint == null || endpoint.isBlank()) {
                throw new IllegalStateException("Cluster " + rClusterId + " has no apiServerEndpoint yet (status=" + cluster.getStatus() + ")");
            }
            var server = endpoint.startsWith("http://") || endpoint.startsWith("https://")
                ? endpoint
                : "https://" + endpoint;
            var clusterName = cluster.getName() != null && !cluster.getName().isBlank()
                ? cluster.getName()
                : rClusterId;

            Map<String, Object> clusterEntry = new LinkedHashMap<>();
            clusterEntry.put("server", server);
            if (rCaData != null && !rCaData.isBlank()) {
                clusterEntry.put("certificate-authority-data", rCaData);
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
                "user", Map.of("token", rToken)
            )));

            var yamlContent = JacksonMapper.ofYaml().writeValueAsString(kubeconfig);
            var encryptedContent = EncryptedString.from(yamlContent, runContext);
            if (yamlContent.equals(encryptedContent.getValue())) {
                runContext.logger().warn(
                    "The kubeconfig for CoreWeave CKS cluster '{}' ({}) is stored in plain text, including its bearer token, because encryption is not configured on this Kestra instance. Set `kestra.encryption.secret-key` to encrypt the `content` output.",
                    clusterName, server
                );
            } else {
                runContext.logger().info("Generated encrypted kubeconfig for CoreWeave CKS cluster '{}' ({})", clusterName, server);
            }
            return Output.builder()
                .clusterName(clusterName)
                .server(server)
                .content(encryptedContent)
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
        @Schema(
            title = "Kubeconfig YAML content",
            description = "Encrypted when the Kestra instance has `kestra.encryption.secret-key` set, plain text otherwise."
        )
        private final EncryptedString content;
    }
}
