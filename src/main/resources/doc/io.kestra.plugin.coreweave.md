# How to use the CoreWeave plugin

Use the CoreWeave plugin to provision and manage CoreWeave Kubernetes Service (CKS) clusters, VPC networking, and kubeconfig credentials through the [CoreWeave CKS and Networking API](https://docs.coreweave.com/products/cks).

## Authentication

All tasks and triggers authenticate with a CoreWeave bearer API token via `apiToken`. Store the token as a [Kestra secret](https://kestra.io/docs/concepts/secret) and optionally share it across tasks using [plugin defaults](https://kestra.io/docs/workflow-components/plugin-defaults):

```yaml
pluginDefaults:
  - type: io.kestra.plugin.coreweave
    values:
      apiToken: "{{ secret('COREWEAVE_API_TOKEN') }}"
```

By default, requests target `https://api.coreweave.com` (`apiUrl` must use `https` on `coreweave.com`).

## Tasks

### CKS Clusters (`io.kestra.plugin.coreweave.clusters`)

- **`Create`**: Provisions a CKS cluster (`name`, `zone` required; optional `vpcId`, `kubernetesVersion`, `isPublic`, `podCidrName`, `serviceCidrName`, `internalLbCidrNames`, `waitForStatus`, `pollInterval`, `waitTimeout`).
- **`Get`**: Fetches cluster details (`clusterId` required) and outputs `id`, `status`, `apiServerEndpoint`, and `cluster`.
- **`List`**: Lists CKS clusters across pages (`nextPageToken`), optionally filtered by `zone`.
- **`Delete`**: Deletes a CKS cluster (`clusterId` required).

### VPC Networking (`io.kestra.plugin.coreweave.vpcs`)

- **`Create`**: Creates a VPC (`name`, `zone` required; optional `vpcPrefixes`).
- **`List`**: Lists VPCs across pages (`nextPageToken`).
- **`Delete`**: Deletes a VPC (`vpcId` required).

### Kubeconfig (`io.kestra.plugin.coreweave.kubeconfig`)

- **`Get`**: Builds a kubeconfig YAML for a cluster (`clusterId` required; optional `token`, `certificateAuthorityData`) and returns `clusterName`, `server`, and a `content` output (`EncryptedString`). `content` is encrypted only when the instance sets `kestra.encryption.secret-key`; otherwise it is stored in plain text, bearer token included, and the task logs a warning.

## Triggers

- **`io.kestra.plugin.coreweave.clusters.Trigger`**: Polls CKS clusters on `interval` and triggers when a cluster newly enters the configured `status` (`ClusterStatus`, default `RUNNING`; optional `zone` filter). Outputs `clusterId`, `name`, `status`, and `clusters`.
  - On the first evaluation, the trigger records currently matching cluster IDs as a baseline in the namespace KV store without firing. Subsequent evaluations fire only for newly matching clusters.

## Gotchas

- **Kubeconfig bearer token security**: `kubeconfig.Get` embeds the bearer token (`token` or `apiToken`) inside the generated kubeconfig and returns `outputs.<taskId>.content` as an `EncryptedString`. Pass it directly to `plugin-kubernetes` tasks as `kubeconfig: "{{ outputs.kubeconfig.content }}"` rather than logging it.
- **Cluster status values**: `waitForStatus` on `clusters.Create` and `status` on `clusters.Trigger` accept `ClusterStatus` enum values (`RUNNING`, `CREATING`, `UPDATING`, `DELETING`, `FAILED`), which automatically map from CoreWeave API `STATUS_*` values.
