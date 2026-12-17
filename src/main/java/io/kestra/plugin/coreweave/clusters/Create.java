package io.kestra.plugin.coreweave.clusters;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.coreweave.AbstractCoreWeaveTask;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import io.kestra.plugin.coreweave.models.ClusterStatus;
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
                    waitForStatus: RUNNING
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
        title = "Pod CIDR prefix name",
        description = """
            Optional name of the VPC prefix to use for Pod networking.
            """
    )
    private Property<String> podCidrName;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Service CIDR prefix name",
        description = """
            Optional name of the VPC prefix to use for Kubernetes Service networking.
            """
    )
    private Property<String> serviceCidrName;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Internal load balancer CIDR prefix names",
        description = """
            Optional list of VPC prefix names assigned to internal load balancers.
            """
    )
    private Property<java.util.List<String>> internalLbCidrNames;

    @PluginProperty(group = "advanced")
    @Schema(
        title = "Wait for status",
        description = """
            Optional target cluster status to poll for before completing (for example `RUNNING`).
            """
    )
    private Property<ClusterStatus> waitForStatus;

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
    private Property<Duration> waitTimeout = Property.ofValue(Duration.ofMinutes(15));

    @Override
    public Output run(RunContext runContext) throws Exception {
        var rName = requireProperty(runContext, this.name, "name");
        var rZone = requireProperty(runContext, this.zone, "zone");
        var rVpcId = this.vpcId != null ? runContext.render(this.vpcId).as(String.class).orElse(null) : null;
        var rVersion = this.kubernetesVersion != null ? runContext.render(this.kubernetesVersion).as(String.class).orElse(null) : null;
        var rPublic = this.isPublic != null ? runContext.render(this.isPublic).as(Boolean.class).orElse(null) : null;
        var rPodCidrName = this.podCidrName != null ? runContext.render(this.podCidrName).as(String.class).orElse(null) : null;
        var rServiceCidrName = this.serviceCidrName != null ? runContext.render(this.serviceCidrName).as(String.class).orElse(null) : null;
        var rInternalLbCidrNames = this.internalLbCidrNames != null
            ? runContext.render(this.internalLbCidrNames).asList(String.class)
            : null;
        var rWaitForStatus = this.waitForStatus != null ? runContext.render(this.waitForStatus).as(ClusterStatus.class).orElse(null) : null;

        var hasNetwork = (rPodCidrName != null && !rPodCidrName.isBlank())
            || (rServiceCidrName != null && !rServiceCidrName.isBlank())
            || (rInternalLbCidrNames != null && !rInternalLbCidrNames.isEmpty());
        var network = hasNetwork
            ? ClusterNetwork.builder()
                .podCidrName(rPodCidrName)
                .serviceCidrName(rServiceCidrName)
                .internalLbCidrNames(rInternalLbCidrNames != null && !rInternalLbCidrNames.isEmpty() ? rInternalLbCidrNames : null)
                .build()
            : null;

        var request = CreateClusterRequest.builder()
            .name(rName)
            .zone(rZone)
            .vpcId(rVpcId)
            .version(rVersion)
            .isPublic(rPublic)
            .network(network)
            .build();

        try (var client = createClient(runContext)) {
            var cluster = client.createCluster(request);
            var clusterId = cluster.getId();

            if (clusterId != null && rWaitForStatus != null) {
                var interval = runContext.render(this.pollInterval).as(Duration.class).orElse(Duration.ofSeconds(10));
                var maxWait = runContext.render(this.waitTimeout).as(Duration.class).orElse(Duration.ofMinutes(15));
                var deadline = Instant.now().plus(maxWait);

                while (!matchesStatus(cluster != null ? cluster.getStatus() : null, rWaitForStatus)) {
                    var currentStatus = cluster != null ? cluster.getStatus() : null;
                    if (isTerminalFailureStatus(currentStatus, rWaitForStatus)) {
                        throw new IllegalStateException("Cluster " + clusterId + " entered terminal status '" + currentStatus + "' while waiting for " + rWaitForStatus);
                    }
                    long remainingMs = Duration.between(Instant.now(), deadline).toMillis();
                    if (remainingMs <= 0) {
                        throw new IllegalStateException("Timed out waiting for cluster " + clusterId + " to reach status " + rWaitForStatus);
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

            runContext.logger().info("Created CoreWeave CKS cluster '{}' ({})", rName, clusterId);
            return Output.builder()
                .id(clusterId)
                .status(cluster != null ? cluster.getStatus() : null)
                .apiServerEndpoint(cluster != null ? cluster.getApiServerEndpoint() : null)
                .cluster(cluster)
                .build();
        }
    }

    static boolean matchesStatus(String actual, ClusterStatus target) {
        if (actual == null || target == null) {
            return false;
        }
        return ClusterStatus.fromApiStatus(actual).map(s -> s == target).orElse(false);
    }

    private static boolean isTerminalFailureStatus(String status, ClusterStatus target) {
        if (status == null) {
            return false;
        }
        var parsed = ClusterStatus.fromApiStatus(status);
        if (parsed.isPresent()) {
            var s = parsed.get();
            return s != target && (s == ClusterStatus.FAILED || s == ClusterStatus.DELETING);
        }
        var norm = status.trim().toUpperCase();
        return norm.endsWith("ERROR") || norm.endsWith("DELETED");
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
