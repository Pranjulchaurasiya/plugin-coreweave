# Kestra CoreWeave Plugin

## What

- Provides plugin components under `io.kestra.plugin.coreweave` for CoreWeave Kubernetes Service (CKS) clusters, VPC networking, and kubeconfig generation.
- Includes tasks in `clusters` (`Create`, `Get`, `List`, `Delete`), `vpcs` (`Create`, `List`, `Delete`), `kubeconfig` (`Get`), and the `clusters.Trigger` polling trigger.

## Why

- **What user problem does this solve?** Data and ML infrastructure teams running GPU workloads on CoreWeave need to automate CKS cluster provisioning, VPC setup, and Kubernetes credential retrieval inside event-driven workflows.
- **Why would a team adopt this plugin in a workflow?** It lets Kestra flows create clusters, wait for readiness, generate encrypted kubeconfig outputs for `plugin-kubernetes`, and tear down resources without custom shell scripts.
- **What operational/business outcome does it enable?** Repeatable, auditable GPU cluster lifecycle orchestration with built-in secret masking and idempotent trigger state tracking.

## How

### Architecture

Single-module plugin. Source packages under `io.kestra.plugin.coreweave`:

- `clusters`
- `vpcs`
- `kubeconfig`
- `models`

Infrastructure dependencies (Docker Compose services):

- `app`

### Key Plugin Classes

- `io.kestra.plugin.coreweave.CoreWeaveClient`
- `io.kestra.plugin.coreweave.AbstractCoreWeaveTask`
- `io.kestra.plugin.coreweave.models.ClusterStatus`
- `io.kestra.plugin.coreweave.models.CoreWeaveModels`
- `io.kestra.plugin.coreweave.clusters.Create`
- `io.kestra.plugin.coreweave.clusters.Get`
- `io.kestra.plugin.coreweave.clusters.List`
- `io.kestra.plugin.coreweave.clusters.Delete`
- `io.kestra.plugin.coreweave.clusters.Trigger`
- `io.kestra.plugin.coreweave.vpcs.Create`
- `io.kestra.plugin.coreweave.vpcs.List`
- `io.kestra.plugin.coreweave.vpcs.Delete`
- `io.kestra.plugin.coreweave.kubeconfig.Get`

### Project Structure

```
plugin-coreweave/
├── src/main/java/io/kestra/plugin/coreweave/
│   ├── AbstractCoreWeaveTask.java
│   ├── CoreWeaveClient.java
│   ├── clusters/
│   ├── kubeconfig/
│   ├── models/
│   └── vpcs/
├── src/test/java/io/kestra/plugin/coreweave/
├── build.gradle
└── README.md
```

## Local rules

- Base the wording on the implemented packages and classes, not on template README text.
- Enforce HTTPS on `coreweave.com` in `CoreWeaveClient` by default; override `createClient(RunContext)` only in test subclasses.
- Keep kubeconfig output encrypted via `EncryptedString`.

## References

- https://kestra.io/docs/plugin-developer-guide
- https://kestra.io/docs/plugin-developer-guide/contribution-guidelines

## Agents

- Verify changes with `./gradlew lintPluginDocs test shadowJar --rerun-tasks --console=plain`.
