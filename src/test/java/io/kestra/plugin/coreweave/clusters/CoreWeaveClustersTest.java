package io.kestra.plugin.coreweave.clusters;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;
import io.kestra.core.runners.RunContextFactory;
import io.kestra.core.utils.TestsUtils;
import io.kestra.plugin.coreweave.CoreWeaveClient;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@KestraTest
@WireMockTest
class CoreWeaveClustersTest {
    @Inject
    private RunContextFactory runContextFactory;

    private String apiUrl;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wmRuntimeInfo) {
        this.apiUrl = wmRuntimeInfo.getHttpBaseUrl();
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestCreate extends Create {
        @Override
        protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
            return new CoreWeaveClient(
                runContext,
                runContext.render(this.getApiUrl()).as(String.class).orElseThrow(),
                runContext.render(this.getApiToken()).as(String.class).orElseThrow(),
                true
            );
        }
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestGet extends Get {
        @Override
        protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
            return new CoreWeaveClient(
                runContext,
                runContext.render(this.getApiUrl()).as(String.class).orElseThrow(),
                runContext.render(this.getApiToken()).as(String.class).orElseThrow(),
                true
            );
        }
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestList extends List {
        @Override
        protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
            return new CoreWeaveClient(
                runContext,
                runContext.render(this.getApiUrl()).as(String.class).orElseThrow(),
                runContext.render(this.getApiToken()).as(String.class).orElseThrow(),
                true
            );
        }
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestDelete extends Delete {
        @Override
        protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
            return new CoreWeaveClient(
                runContext,
                runContext.render(this.getApiUrl()).as(String.class).orElseThrow(),
                runContext.render(this.getApiToken()).as(String.class).orElseThrow(),
                true
            );
        }
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestTrigger extends Trigger {
        @Override
        protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
            return new CoreWeaveClient(
                runContext,
                runContext.render(this.getApiUrl()).as(String.class).orElseThrow(),
                runContext.render(this.getApiToken()).as(String.class).orElseThrow(),
                true
            );
        }
    }

    @Test
    void testCreateAndWaitForReady() throws Exception {
        stubFor(post(urlEqualTo("/v1beta1/cks/clusters"))
            .withHeader("Authorization", equalTo("Bearer test-cw-token"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "cluster": {
                        "id": "1063bce6-6e5b-4b0a-b73a-7e6106b2a77c",
                        "name": "train-cluster",
                        "zone": "US-EAST-04A",
                        "version": "v1.31",
                        "status": "STATUS_CREATING"
                      }
                    }
                    """)));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/1063bce6-6e5b-4b0a-b73a-7e6106b2a77c"))
            .inScenario("ClusterReady")
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(aResponse().withStatus(404).withBody("{\"message\": \"not yet visible\"}"))
            .willSetStateTo("RUNNING"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/1063bce6-6e5b-4b0a-b73a-7e6106b2a77c"))
            .inScenario("ClusterReady")
            .whenScenarioStateIs("RUNNING")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "cluster": {
                        "id": "1063bce6-6e5b-4b0a-b73a-7e6106b2a77c",
                        "name": "train-cluster",
                        "zone": "US-EAST-04A",
                        "version": "v1.31",
                        "status": "STATUS_RUNNING",
                        "apiServerEndpoint": "abc123.k8s.us-east-04a.coreweave.com"
                      }
                    }
                    """)));

        var task = TestCreate.builder()
            .id("create_cluster")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .name(Property.ofValue("train-cluster"))
            .zone(Property.ofValue("US-EAST-04A"))
            .kubernetesVersion(Property.ofValue("v1.31"))
            .waitForStatus(Property.ofValue("READY"))
            .pollInterval(Property.ofValue(Duration.ofMillis(50)))
            .timeout(Property.ofValue(Duration.ofSeconds(5)))
            .build();

        var output = task.run(runContextFactory.of());
        assertThat(output.getId(), is("1063bce6-6e5b-4b0a-b73a-7e6106b2a77c"));
        assertThat(output.getStatus(), is("STATUS_RUNNING"));
        assertThat(output.getApiServerEndpoint(), is("abc123.k8s.us-east-04a.coreweave.com"));
    }

    @Test
    void testCreateAbortsOnErrorAndTimesOut() {
        stubFor(post(urlEqualTo("/v1beta1/cks/clusters"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"cluster\": {\"id\": \"c-err\", \"name\": \"err\", \"status\": \"STATUS_FAILED\"}}")));

        var failTask = TestCreate.builder()
            .id("create_fail")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .name(Property.ofValue("err"))
            .zone(Property.ofValue("US-EAST-04A"))
            .waitForStatus(Property.ofValue("STATUS_RUNNING"))
            .pollInterval(Property.ofValue(Duration.ofMillis(50)))
            .timeout(Property.ofValue(Duration.ofSeconds(2)))
            .build();

        var failEx = assertThrows(IllegalStateException.class, () -> failTask.run(runContextFactory.of()));
        assertThat(failEx.getMessage(), containsString("terminal status"));

        stubFor(post(urlEqualTo("/v1beta1/cks/clusters"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"cluster\": {\"id\": \"c-slow\", \"name\": \"slow\", \"status\": \"STATUS_CREATING\"}}")));
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/c-slow"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"cluster\": {\"id\": \"c-slow\", \"status\": \"STATUS_CREATING\"}}")));

        var timeoutTask = TestCreate.builder()
            .id("create_timeout")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .name(Property.ofValue("slow"))
            .zone(Property.ofValue("US-EAST-04A"))
            .waitForStatus(Property.ofValue("STATUS_RUNNING"))
            .pollInterval(Property.ofValue(Duration.ofMillis(50)))
            .timeout(Property.ofValue(Duration.ofMillis(150)))
            .build();

        var timeoutEx = assertThrows(IllegalStateException.class, () -> timeoutTask.run(runContextFactory.of()));
        assertThat(timeoutEx.getMessage(), containsString("Timed out"));
    }

    @Test
    void testGetListAndDeleteClusters() throws Exception {
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/c-1"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "cluster": {
                        "id": "c-1",
                        "name": "gpu-1",
                        "zone": "US-EAST-04A",
                        "status": "STATUS_RUNNING",
                        "apiServerEndpoint": "c1.k8s.coreweave.com"
                      }
                    }
                    """)));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "items": [
                        {"id": "c-1", "name": "gpu-1", "zone": "US-EAST-04A", "status": "STATUS_RUNNING"},
                        {"id": "c-2", "name": "gpu-2", "zone": "US-WEST-01A", "status": "STATUS_RUNNING"}
                      ]
                    }
                    """)));

        stubFor(delete(urlEqualTo("/v1beta1/cks/clusters/c-1"))
            .willReturn(aResponse().withStatus(200).withBody("{}")));

        var runContext = runContextFactory.of();

        var got = TestGet.builder()
            .id("get")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("c-1"))
            .build()
            .run(runContext);
        assertThat(got.getApiServerEndpoint(), is("c1.k8s.coreweave.com"));

        var listedAll = TestList.builder()
            .id("list_all")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .build()
            .run(runContext);
        assertThat(listedAll.getSize(), is(2));

        var listedFiltered = TestList.builder()
            .id("list_east")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .zone(Property.ofValue("US-EAST-04A"))
            .build()
            .run(runContext);
        assertThat(listedFiltered.getSize(), is(1));
        assertThat(listedFiltered.getClusters().getFirst().getId(), is("c-1"));

        TestDelete.builder()
            .id("del")
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("c-1"))
            .build()
            .run(runContext);
        verify(deleteRequestedFor(urlEqualTo("/v1beta1/cks/clusters/c-1")));
    }

    @Test
    void testTriggerFiresOnReadyAndDeduplicatesAndReTriggersOnReappear() throws Exception {
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .inScenario("TriggerState")
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"items\": [{\"id\": \"c-1\", \"name\": \"gpu-1\", \"zone\": \"US-EAST-04A\", \"status\": \"STATUS_CREATING\"}]}"))
            .willSetStateTo("READY"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .inScenario("TriggerState")
            .whenScenarioStateIs("READY")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"items\": [{\"id\": \"c-1\", \"name\": \"gpu-1\", \"zone\": \"US-EAST-04A\", \"status\": \"STATUS_RUNNING\"}]}"))
            .willSetStateTo("READY_AGAIN"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .inScenario("TriggerState")
            .whenScenarioStateIs("READY_AGAIN")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"items\": [{\"id\": \"c-1\", \"name\": \"gpu-1\", \"zone\": \"US-EAST-04A\", \"status\": \"STATUS_RUNNING\"}]}"))
            .willSetStateTo("DROPPED"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .inScenario("TriggerState")
            .whenScenarioStateIs("DROPPED")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"items\": []}"))
            .willSetStateTo("REAPPEARED"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters"))
            .inScenario("TriggerState")
            .whenScenarioStateIs("REAPPEARED")
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"items\": [{\"id\": \"c-1\", \"name\": \"gpu-1\", \"zone\": \"US-EAST-04A\", \"status\": \"STATUS_RUNNING\"}]}")));

        var trigger = TestTrigger.builder()
            .id("on_ready")
            .type(TestTrigger.class.getName())
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .status(Property.ofValue("READY"))
            .zone(Property.ofValue("US-EAST-04A"))
            .build();

        var ctx = TestsUtils.mockTrigger(runContextFactory, trigger);
        assertTrue(trigger.evaluate(ctx.getKey(), ctx.getValue()).isEmpty());

        var first = trigger.evaluate(ctx.getKey(), ctx.getValue());
        assertTrue(first.isPresent());
        assertThat(first.get().getTrigger().getVariables().get("clusterId"), is("c-1"));

        // Unchanged -> deduplicated
        assertTrue(trigger.evaluate(ctx.getKey(), ctx.getValue()).isEmpty());
        // Dropped -> watermark cleared
        assertTrue(trigger.evaluate(ctx.getKey(), ctx.getValue()).isEmpty());
        // Reappeared -> fires again
        assertTrue(trigger.evaluate(ctx.getKey(), ctx.getValue()).isPresent());
    }

    @Test
    void testHttpErrorDecodingPathTraversalApiUrlValidationAndSecretRedaction() {
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/unauth"))
            .willReturn(aResponse().withStatus(401).withBody("{\"message\": \"Invalid token\"}")));
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/conflict"))
            .willReturn(aResponse().withStatus(409).withBody("{\"message\": \"Cluster busy\"}")));
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/err500"))
            .willReturn(aResponse().withStatus(500).withBody("{\"message\": \"Internal failure\"}")));

        var runContext = runContextFactory.of();

        var ex401 = assertThrows(IllegalStateException.class, () -> TestGet.builder()
            .id("g401").apiToken(Property.ofValue("secret-tok")).apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("unauth")).build().run(runContext));
        assertThat(ex401.getMessage(), allOf(containsString("HTTP 401"), containsString("Invalid token"), not(containsString("[B@"))));

        var ex409 = assertThrows(IllegalStateException.class, () -> TestGet.builder()
            .id("g409").apiToken(Property.ofValue("secret-tok")).apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("conflict")).build().run(runContext));
        assertThat(ex409.getMessage(), allOf(containsString("HTTP 409"), containsString("Cluster busy")));

        var ex500 = assertThrows(RuntimeException.class, () -> TestGet.builder()
            .id("g500").apiToken(Property.ofValue("secret-tok")).apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("err500")).build().run(runContext));
        assertThat(ex500.getMessage(), allOf(containsString("HTTP 500"), containsString("Internal failure")));

        for (String badId : java.util.List.of("../etc", "a/b", " ")) {
            assertThrows(IllegalArgumentException.class, () -> TestGet.builder()
                .id("bad").apiToken(Property.ofValue("secret-tok")).apiUrl(Property.ofValue(apiUrl))
                .clusterId(Property.ofValue(badId)).build().run(runContext));
        }

        // Production default rejects non-HTTPS or non-coreweave.com apiUrl (SSRF protection)
        assertThrows(IllegalArgumentException.class, () -> Get.builder()
            .id("ssrf").apiToken(Property.ofValue("secret-tok")).apiUrl(Property.ofValue("https://evil.example.com"))
            .clusterId(Property.ofValue("c-1")).build().run(runContext));

        var task = Get.builder().id("sec").apiToken(Property.ofValue("my-super-secret-cw-token")).clusterId(Property.ofValue("c-1")).build();
        assertThat(task.toString(), not(containsString("my-super-secret-cw-token")));

        var trigger = Trigger.builder().id("tsec").apiToken(Property.ofValue("my-trigger-secret-cw-token")).build();
        assertThat(trigger.toString(), not(containsString("my-trigger-secret-cw-token")));
    }
}
