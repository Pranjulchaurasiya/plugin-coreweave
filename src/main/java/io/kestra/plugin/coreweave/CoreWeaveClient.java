package io.kestra.plugin.coreweave;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.http.HttpRequest;
import io.kestra.core.http.HttpResponse;
import io.kestra.core.http.client.HttpClient;
import io.kestra.core.http.client.HttpClientException;
import io.kestra.core.http.client.HttpClientResponseException;
import io.kestra.core.http.client.configurations.HttpConfiguration;
import io.kestra.core.runners.RunContext;
import io.kestra.core.serializers.JacksonMapper;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.*;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * HTTP client for CoreWeave CKS and Networking REST APIs (`v1beta1`), backed by Kestra's {@link HttpClient}.
 */
public class CoreWeaveClient implements Closeable {
    public static final String DEFAULT_API_URL = "https://api.coreweave.com";

    private static final ObjectMapper MAPPER = JacksonMapper.ofJson();

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String apiToken;

    public CoreWeaveClient(RunContext runContext, String apiUrl, String apiToken) throws IllegalVariableEvaluationException {
        this(runContext, apiUrl, apiToken, false);
    }

    public CoreWeaveClient(RunContext runContext, String apiUrl, String apiToken, boolean allowCustomUrl) throws IllegalVariableEvaluationException {
        if (apiToken == null || apiToken.isBlank()) {
            throw new IllegalArgumentException("CoreWeave apiToken must not be blank");
        }
        String normalized = (apiUrl == null || apiUrl.isBlank() ? DEFAULT_API_URL : apiUrl.trim())
            .replaceAll("/+$", "");
        if (!allowCustomUrl) {
            validateApiUrl(normalized);
        }
        this.baseUrl = normalized;
        this.apiToken = apiToken;
        this.httpClient = HttpClient.builder()
            .runContext(runContext)
            .configuration(HttpConfiguration.builder().build())
            .build();
    }

    private static void validateApiUrl(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid CoreWeave apiUrl: " + url, e);
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(scheme) || host == null
            || (!"coreweave.com".equalsIgnoreCase(host) && !host.toLowerCase().endsWith(".coreweave.com"))) {
            throw new IllegalArgumentException(
                "CoreWeave apiUrl must use https on coreweave.com (got: " + url + ")"
            );
        }
    }

    public Cluster createCluster(CreateClusterRequest request) throws IOException, HttpClientException, IllegalVariableEvaluationException {
        JsonNode root = executeJson("POST", "/v1beta1/cks/clusters", request);
        JsonNode node = unwrapObject(root, "cluster");
        return MAPPER.treeToValue(node, Cluster.class);
    }

    public Cluster getCluster(String clusterId) throws IOException, HttpClientException, IllegalVariableEvaluationException {
        JsonNode root = executeJson("GET", "/v1beta1/cks/clusters/" + encodePathSegment(clusterId, "clusterId"), null);
        JsonNode node = unwrapObject(root, "cluster");
        return MAPPER.treeToValue(node, Cluster.class);
    }

    public List<Cluster> listClusters() throws IOException, HttpClientException, IllegalVariableEvaluationException {
        var all = new ArrayList<Cluster>();
        String pageToken = null;
        do {
            var path = pageToken == null
                ? "/v1beta1/cks/clusters"
                : "/v1beta1/cks/clusters?pageToken=" + URLEncoder.encode(pageToken, StandardCharsets.UTF_8);
            var root = executeJson("GET", path, null);
            var array = unwrapArray(root, "items", "clusters");
            List<Cluster> page = MAPPER.convertValue(array, new TypeReference<>() {});
            all.addAll(page);
            pageToken = extractNextPageToken(root, pageToken);
        } while (pageToken != null);
        return all;
    }

    public void deleteCluster(String clusterId) throws IOException, HttpClientException, IllegalVariableEvaluationException {
        executeJson("DELETE", "/v1beta1/cks/clusters/" + encodePathSegment(clusterId, "clusterId"), null);
    }

    public Vpc createVpc(CreateVpcRequest request) throws IOException, HttpClientException, IllegalVariableEvaluationException {
        var root = executeJson("POST", "/v1beta1/networking/vpcs", request);
        var node = unwrapObject(root, "vpc");
        return MAPPER.treeToValue(node, Vpc.class);
    }

    public List<Vpc> listVpcs() throws IOException, HttpClientException, IllegalVariableEvaluationException {
        var all = new ArrayList<Vpc>();
        String pageToken = null;
        do {
            var path = pageToken == null
                ? "/v1beta1/networking/vpcs"
                : "/v1beta1/networking/vpcs?pageToken=" + URLEncoder.encode(pageToken, StandardCharsets.UTF_8);
            var root = executeJson("GET", path, null);
            var array = unwrapArray(root, "items", "vpcs");
            List<Vpc> page = MAPPER.convertValue(array, new TypeReference<>() {});
            all.addAll(page);
            pageToken = extractNextPageToken(root, pageToken);
        } while (pageToken != null);
        return all;
    }

    private static String extractNextPageToken(JsonNode root, String previousToken) {
        if (root == null || !root.hasNonNull("nextPageToken")) {
            return null;
        }
        var next = root.get("nextPageToken").asText("");
        if (next.isBlank() || next.equals(previousToken)) {
            return null;
        }
        return next;
    }

    public void deleteVpc(String vpcId) throws IOException, HttpClientException, IllegalVariableEvaluationException {
        executeJson("DELETE", "/v1beta1/networking/vpcs/" + encodePathSegment(vpcId, "vpcId"), null);
    }

    private JsonNode unwrapObject(JsonNode root, String wrapperKey) {
        if (root == null || root.isMissingNode() || root.isNull()) {
            throw new IllegalStateException("Unexpected empty CoreWeave API response");
        }
        if (root.has(wrapperKey) && !root.get(wrapperKey).isNull()) {
            return root.get(wrapperKey);
        }
        if (root.isObject() && root.isEmpty()) {
            throw new IllegalStateException("Unexpected empty CoreWeave API response object");
        }
        return root;
    }

    private JsonNode unwrapArray(JsonNode root, String primaryKey, String secondaryKey) {
        if (root == null || root.isMissingNode() || root.isNull()) {
            return MAPPER.createArrayNode();
        }
        if (root.isArray()) {
            return root;
        }
        if (root.has(primaryKey) && root.get(primaryKey).isArray()) {
            return root.get(primaryKey);
        }
        if (root.has(secondaryKey) && root.get(secondaryKey).isArray()) {
            return root.get(secondaryKey);
        }
        return MAPPER.createArrayNode();
    }

    private JsonNode executeJson(String method, String path, Object body)
        throws IOException, HttpClientException, IllegalVariableEvaluationException {
        HttpRequest.HttpRequestBuilder builder = HttpRequest.builder()
            .method(method)
            .uri(URI.create(baseUrl + path))
            .addHeader("Authorization", "Bearer " + apiToken)
            .addHeader("Accept", "application/json");

        if (body != null) {
            byte[] jsonBytes = MAPPER.writeValueAsBytes(body);
            builder.addHeader("Content-Type", "application/json");
            builder.body(HttpRequest.ByteArrayRequestBody.builder().content(jsonBytes).build());
        }

        try {
            HttpResponse<String> response = httpClient.request(builder.build(), String.class);
            String rawBody = response.getBody();
            if (rawBody == null || rawBody.isBlank()) {
                return MAPPER.createObjectNode();
            }
            return MAPPER.readTree(rawBody);
        } catch (HttpClientResponseException e) {
            throw translateHttpException(e);
        }
    }

    private RuntimeException translateHttpException(HttpClientResponseException e) {
        var response = e.getResponse();
        int statusCode = response != null && response.getStatus() != null ? response.getStatus().getCode() : 0;
        String errorBody = switch (response != null ? response.getBody() : null) {
            case byte[] bytes -> new String(bytes, StandardCharsets.UTF_8);
            case Object obj -> obj.toString();
            case null -> "";
        };

        if (statusCode == 401 || statusCode == 403) {
            return new IllegalStateException(
                "CoreWeave authentication/authorization failed (HTTP " + statusCode + "). Response: " + errorBody, e
            );
        }
        if (statusCode == 404) {
            return new ResourceNotFoundException(
                "CoreWeave resource not found (HTTP 404). Response: " + errorBody, e
            );
        }
        if (statusCode == 400) {
            return new IllegalArgumentException(
                "CoreWeave invalid request (HTTP 400). Response: " + errorBody, e
            );
        }
        if (statusCode == 409) {
            return new IllegalStateException(
                "CoreWeave conflict (HTTP 409). Response: " + errorBody, e
            );
        }
        return new RuntimeException(
            "CoreWeave HTTP error (HTTP " + statusCode + "): " + e.getMessage()
                + (errorBody.isEmpty() ? "" : " | Response Body: " + errorBody),
            e
        );
    }

    private static String encodePathSegment(String value, String fieldName) {
        if (value == null || value.isBlank() || value.contains("..") || value.contains("/") || value.contains("\\")) {
            throw new IllegalArgumentException("Invalid " + fieldName + ": must be a non-blank single path segment");
        }
        return URLEncoder.encode(value.trim(), StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static class ResourceNotFoundException extends IllegalArgumentException {
        public ResourceNotFoundException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    @Override
    public void close() throws IOException {
        if (httpClient != null) {
            httpClient.close();
        }
    }
}
