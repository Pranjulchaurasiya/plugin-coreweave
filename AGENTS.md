# Kestra CoreWeave Plugin

## Project Overview

This repository provides Kestra tasks and triggers under `io.kestra.plugin.coreweave` for managing CoreWeave Kubernetes Service (CKS) clusters, VPCs, and kubeconfig generation.

## Sub-plugins

- `clusters` (`Create`, `Get`, `List`, `Delete`, `Trigger`)
- `vpcs` (`Create`, `List`, `Delete`)
- `kubeconfig` (`Get`)
- `models` (`CoreWeaveModels`)

## Key Classes

- `io.kestra.plugin.coreweave.AbstractCoreWeaveTask` — shared base task with `apiToken` (secret), `apiUrl`, and client factory.
- `io.kestra.plugin.coreweave.CoreWeaveClient` — HTTP client for CoreWeave `v1beta1` CKS and Networking REST APIs backed by `io.kestra.core.http.client.HttpClient`.
- `io.kestra.plugin.coreweave.clusters.Trigger` — polling trigger (`PollingTriggerInterface`) for CKS cluster state transitions.

## Development & Verification

Run documentation lint, unit tests (WireMock offline), and shadow JAR packaging:

```bash
./gradlew lintPluginDocs test shadowJar --console=plain
```
