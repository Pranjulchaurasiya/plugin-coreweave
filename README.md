# Kestra CoreWeave Plugin

Kestra plugin for managing **CoreWeave Kubernetes Service (CKS)** clusters, VPCs, and kubeconfig generation from workflows.

## Sub-plugins

- **`clusters`** (`Create`, `Get`, `List`, `Delete`, `Trigger`)
- **`vpcs`** (`Create`, `List`, `Delete`)
- **`kubeconfig`** (`Get`) — generates a standard kubeconfig YAML for `io.kestra.plugin.kubernetes` tasks

## Build & Test

```bash
./gradlew lintPluginDocs test shadowJar --console=plain
```
