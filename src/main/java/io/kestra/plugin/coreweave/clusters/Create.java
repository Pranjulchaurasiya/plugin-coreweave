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
import io.kestra.plugin.coreweave.models.CoreWeaveModels.ClusterNetwork;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.CreateClusterRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.time.Duration;
import java.time.Instant;

@SuperBuilder
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Getter
@NoArgsConstructor
@Schema(
    title = "Create a CoreWeave CKS cluster",
    description = """
        Creates a CoreWeave Kubernetes Service (CKS) cluster and optionally polls until it reaches the target status.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Create a CKS cluster and wait until ready",
            full = true,
            code = """
                id: coreweave_create_cluster
                namespace: company.team

                tasks:
                  - id: create_cluster
                    type: io.kestra.plugin.coreweave.clusters.Create
                    apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
                    name: train-{{ execution.id }}
                    zone: US-EAST-04A
                    vpcId: vpc-00000000-0000-0000-0000-000000000000
                    kubernetesVersion: v1.31
                    waitForStatus: STATUS_RUNNING
                """
        )
    }
)
public class Create extends AbstractCoreWeaveTask implements RunnableTask<Create.Output> {
    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "Cluster name",
        description = """
            The customer-defined name of the CKS cluster.
            """
    )
    private Property<String> name;

    @NotNull
    @PluginProperty(group = "main")
    @Schema(
        title = "Availability zone",
        description = """
            The CoreWeave availability zone where the cluster will be deployed (e.g., `US-EAST-04A`).
            """
    )
    private Property<String> zone;

    @PluginProperty(group = "main")
    @Schema(
        title = "VPC ID",
        description = """
            The VPC ID in the same zone to attach to the cluster.
            """
    )
    private Property<String> vpcId;

    @PluginProperty(group = "main")
    @Schema(
        title = "Kubernetes version",
        description = """
            Target Kubernetes version for the CKS control plane (e.g., `v1.31`).
            """
    )
    private Property<String> kubernetesVersion;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Public API server",
        description = """
            Whether the Kubernetes API server endpoint is publicly reachable.
            """
    )
    private Property<Boolean> isPublic;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Pod CIDR",
        description = """
            Optional Pod CIDR block for cluster networking (e.g., `10.244.0.0/16`).
            """
    )
    private Property<String> podCidr;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Service CIDR",
        description = """
            Optional Service CIDR block for cluster networking (e.g., `10.96.0.0/16`).
            """
    )
    private Property<String> serviceCidr;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Wait for status",
        description = """
            Optional target cluster status to poll for before completing (e.g., `STATUS_RUNNING` or `READY`).
            """
    )
    private Property<String> waitForStatus;

    @Builder.Default
    @PluginProperty(group = "advanced")
    @Schema(
        title = "Poll interval",
        description = """
            Interval between status checks when `waitForStatus` is set.
            """
    )
    private Property<Duration> pollInterval = Property.ofValue(Duration.ofSeconds(10));

    @Builder.Default
    @PluginProperty(group = "advanced")
    @Schema(
        title = "Wait timeout",
        description = """
            Maximum duration to wait for `waitForStatus` before failing.
            """
    )
    private Property<Duration> timeout = Property.ofValue(Duration.ofMinutes(15));

    @Override
    public Output run(RunContext runContext) throws Exception {
        String renderedName = runContext.render(this.name).as(String.class).orElseThrow();
        String renderedZone = runContext.render(this.zone).as(String.class).orElseThrow();
        String renderedVpcId = this.vpcId != null ? runContext.render(this.vpcId).as(String.class).orElse(null) : null;
        String renderedVersion = this.kubernetesVersion != null ? runContext.render(this.kubernetesVersion).as(String.class).orElse(null) : null;
        Boolean renderedPublic = this.isPublic != null ? runContext.render(this.isPublic).as(Boolean.class).orElse(null) : null;
        String renderedPodCidr = this.podCidr != null ? runContext.render(this.podCidr).as(String.class).orElse(null) : null;
        String renderedServiceCidr = this.serviceCidr != null ? runContext.render(this.serviceCidr).as(String.class).orElse(null) : null;
        String targetStatus = this.waitForStatus != null ? runContext.render(this.waitForStatus).as(String.class).orElse(null) : null;

        ClusterNetwork network = (renderedPodCidr != null || renderedServiceCidr != null)
            ? ClusterNetwork.builder().podCidr(renderedPodCidr).serviceCidr(renderedServiceCidr).build()
            : null;

        CreateClusterRequest request = CreateClusterRequest.builder()
            .name(renderedName)
            .zone(renderedZone)
            .vpcId(renderedVpcId)
            .version(renderedVersion)
            .isPublic(renderedPublic)
            .network(network)
            .build();

        try (CoreWeaveClient client = createClient(runContext)) {
            Cluster cluster = client.createCluster(request);
            String clusterId = cluster.getId();

            if (clusterId != null && targetStatus != null && !targetStatus.isBlank()) {
                Duration interval = runContext.render(this.pollInterval).as(Duration.class).orElse(Duration.ofSeconds(10));
                Duration maxWait = runContext.render(this.timeout).as(Duration.class).orElse(Duration.ofMinutes(15));
                Instant deadline = Instant.now().plus(maxWait);

                while (!matchesStatus(cluster != null ? cluster.getStatus() : null, targetStatus)) {
                    String currentStatus = cluster != null ? cluster.getStatus() : null;
                    if (isTerminalFailureStatus(currentStatus)) {
                        throw new IllegalStateException("Cluster " + clusterId + " entered terminal status '" + currentStatus + "' while waiting for " + targetStatus);
                    }
                    long remainingMs = Duration.between(Instant.now(), deadline).toMillis();
                    if (remainingMs <= 0) {
                        throw new IllegalStateException("Timed out waiting for cluster " + clusterId + " to reach status " + targetStatus);
                    }
                    try {
                        Thread.sleep(Math.min(Math.max(50L, interval.toMillis()), remainingMs));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Interrupted while waiting for cluster " + clusterId, ie);
                    }
                    try {
                        cluster = client.getCluster(clusterId);
                    } catch (CoreWeaveClient.ResourceNotFoundException notYetFound) {
                        if (Instant.now().isAfter(deadline)) {
                            throw notYetFound;
                        }
                    }
                }
            }

            runContext.logger().info("Created CoreWeave CKS cluster '{}' ({})", renderedName, clusterId);
            return Output.builder()
                .id(clusterId)
                .status(cluster != null ? cluster.getStatus() : null)
                .apiServerEndpoint(cluster != null ? cluster.getApiServerEndpoint() : null)
                .cluster(cluster)
                .build();
        }
    }

    static boolean matchesStatus(String actual, String target) {
        if (actual == null || target == null) {
            return false;
        }
        String a = normalizeStatus(actual);
        String t = normalizeStatus(target);
        if (a.equals(t)) {
            return true;
        }
        return ("READY".equals(t) && "RUNNING".equals(a)) || ("RUNNING".equals(t) && "READY".equals(a));
    }

    private static String normalizeStatus(String status) {
        String upper = status.trim().toUpperCase();
        return upper.startsWith("STATUS_") ? upper.substring("STATUS_".length()) : upper;
    }

    private static boolean isTerminalFailureStatus(String status) {
        if (status == null) {
            return false;
        }
        String norm = normalizeStatus(status);
        return "ERROR".equals(norm) || "FAILED".equals(norm) || "DELETING".equals(norm) || "DELETED".equals(norm);
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Created cluster ID")
        private final String id;

        @Schema(title = "Current cluster status")
        private final String status;

        @Schema(title = "Kubernetes API server endpoint")
        private final String apiServerEndpoint;

        @Schema(title = "Full cluster details")
        private final Cluster cluster;
    }
}
