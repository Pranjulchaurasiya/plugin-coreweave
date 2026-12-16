## CoreWeave Kubernetes Service (CKS)

Kestra's CoreWeave plugin allows you to provision and manage CoreWeave Kubernetes Service (CKS) clusters, Virtual Private Clouds (VPCs), and kubeconfigs directly from your Kestra flows.

### Authentication

Provide a CoreWeave user-scoped API access token via `apiToken` (recommended via Kestra secrets: `{{ secret('COREWEAVE_API_TOKEN') }}`).

### Available Capabilities

- **Clusters (`io.kestra.plugin.coreweave.clusters`):** Create (`Create` with optional `waitForStatus`), inspect (`Get`, `List`), `Delete`, and react to cluster state transitions (`Trigger`).
- **VPCs (`io.kestra.plugin.coreweave.vpcs`):** Create, list, and delete Virtual Private Clouds.
- **Kubeconfig (`io.kestra.plugin.coreweave.kubeconfig`):** Generate a standard Kubernetes kubeconfig YAML (`Get`) for `io.kestra.plugin.kubernetes` tasks.
