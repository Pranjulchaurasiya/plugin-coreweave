package io.kestra.plugin.coreweave.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.util.List;

/**
 * Data models matching the CoreWeave CKS (`coreweave.cks.v1beta1`) and Networking (`coreweave.networking.v1beta1`) APIs.
 */
public final class CoreWeaveModels {
    private CoreWeaveModels() {
    }

    @Getter
    @Builder
    @Jacksonized
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ClusterNetwork {
        @Schema(title = "Pod CIDR prefix name")
        private final String podCidrName;

        @Schema(title = "Service CIDR prefix name")
        private final String serviceCidrName;

        @Schema(title = "Internal load balancer CIDR prefix names")
        private final List<String> internalLbCidrNames;
    }

    @Getter
    @Builder
    @Jacksonized
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Cluster {
        @Schema(title = "Cluster ID")
        private final String id;

        @Schema(title = "Cluster name")
        private final String name;

        @Schema(title = "Region")
        private final String region;

        @Schema(title = "Availability zone")
        private final String zone;

        @Schema(title = "VPC ID")
        private final String vpcId;

        @Schema(title = "Kubernetes version")
        private final String version;

        @Schema(title = "Cluster status (e.g., STATUS_RUNNING)")
        private final String status;

        @Schema(title = "Kubernetes API server endpoint")
        private final String apiServerEndpoint;

        @Schema(title = "Whether the cluster API server is public")
        @JsonProperty("public")
        private final Boolean isPublic;

        @Schema(title = "Cluster network configuration")
        private final ClusterNetwork network;

        @Schema(title = "Creation timestamp")
        private final String createdAt;

        @Schema(title = "Last update timestamp")
        private final String updatedAt;
    }

    @Getter
    @Builder
    @Jacksonized
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class VpcPrefix {
        @Schema(title = "Prefix name")
        private final String name;

        @Schema(title = "CIDR block value (e.g., 10.96.0.0/16)")
        private final String value;

        @Schema(title = "Prefix type (e.g., POD, SERVICE)")
        private final String type;

        @Schema(title = "Prefix status")
        private final String status;
    }

    @Getter
    @Builder
    @Jacksonized
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Vpc {
        @Schema(title = "VPC ID")
        private final String id;

        @Schema(title = "VPC name")
        private final String name;

        @Schema(title = "Availability zone")
        private final String zone;

        @Schema(title = "VPC status (e.g., STATUS_CREATING, STATUS_READY, STATUS_DELETING)")
        private final String status;

        @Schema(title = "VPC CIDR prefixes")
        private final List<VpcPrefix> vpcPrefixes;

        @Schema(title = "Creation timestamp")
        private final String createdAt;

        @Schema(title = "Last update timestamp")
        private final String updatedAt;
    }

    @Getter
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CreateClusterRequest {
        private final String name;
        private final String zone;
        private final String vpcId;
        private final String version;

        @JsonProperty("public")
        private final Boolean isPublic;

        private final ClusterNetwork network;
    }

    @Getter
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CreateVpcRequest {
        private final String name;
        private final String zone;
        private final List<VpcPrefix> vpcPrefixes;
    }
}
