package io.kestra.plugin.coreweave;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;
import io.kestra.core.runners.RunContextFactory;
import io.kestra.core.utils.IdUtils;
import io.kestra.plugin.coreweave.models.CoreWeaveModels.VpcPrefix;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@KestraTest
@WireMockTest
class CoreWeaveVpcsAndKubeconfigTest {
    @Inject
    private RunContextFactory runContextFactory;

    private String apiUrl;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wmRuntimeInfo) {
        this.apiUrl = wmRuntimeInfo.getHttpBaseUrl();
    }

    @SuperBuilder
    @NoArgsConstructor
    public static class TestVpcCreate extends io.kestra.plugin.coreweave.vpcs.Create {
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
    public static class TestVpcList extends io.kestra.plugin.coreweave.vpcs.List {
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
    public static class TestVpcDelete extends io.kestra.plugin.coreweave.vpcs.Delete {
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
    public static class TestKubeconfigGet extends io.kestra.plugin.coreweave.kubeconfig.Get {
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
    void testVpcsCreateListAndDelete() throws Exception {
        stubFor(post(urlEqualTo("/v1beta1/networking/vpcs"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "vpc": {
                        "id": "vpc-123",
                        "name": "ml-vpc",
                        "zone": "US-EAST-04A",
                        "status": "STATUS_READY",
                        "vpcPrefixes": [{"name": "pods", "value": "10.244.0.0/16", "type": "POD"}]
                      }
                    }
                    """)));

        stubFor(get(urlEqualTo("/v1beta1/networking/vpcs"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "vpcs": [
                        {"id": "vpc-123", "name": "ml-vpc", "zone": "US-EAST-04A", "status": "STATUS_READY"}
                      ]
                    }
                    """)));

        stubFor(delete(urlEqualTo("/v1beta1/networking/vpcs/vpc-123"))
            .willReturn(aResponse().withStatus(200).withBody("{}")));

        var runContext = runContextFactory.of();

        var created = TestVpcCreate.builder()
            .id(IdUtils.create())
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .name(Property.ofValue("ml-vpc"))
            .zone(Property.ofValue("US-EAST-04A"))
            .vpcPrefixes(Property.ofValue(List.of(VpcPrefix.builder().name("pods").value("10.244.0.0/16").type("POD").build())))
            .build()
            .run(runContext);
        assertThat(created.getId(), is("vpc-123"));
        assertThat(created.getStatus(), is("STATUS_READY"));

        var listed = TestVpcList.builder()
            .id(IdUtils.create())
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .build()
            .run(runContext);
        assertThat(listed.getSize(), is(1));

        TestVpcDelete.builder()
            .id(IdUtils.create())
            .apiToken(Property.ofValue("test-cw-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .vpcId(Property.ofValue("vpc-123"))
            .build()
            .run(runContext);
        verify(deleteRequestedFor(urlEqualTo("/v1beta1/networking/vpcs/vpc-123")));
    }

    @Test
    void testKubeconfigGetGeneratesValidYamlAndRedactsToString() throws Exception {
        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/c-ready"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                      "cluster": {
                        "id": "c-ready",
                        "name": "train-gpu",
                        "status": "STATUS_RUNNING",
                        "apiServerEndpoint": "abc123.k8s.us-east-04a.coreweave.com"
                      }
                    }
                    """)));

        var runContext = runContextFactory.of();
        var out = TestKubeconfigGet.builder()
            .id(IdUtils.create())
            .apiToken(Property.ofValue("secret-cw-kube-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("c-ready"))
            .build()
            .run(runContext);

        assertThat(out.getClusterName(), is("train-gpu"));
        assertThat(out.getServer(), is("https://abc123.k8s.us-east-04a.coreweave.com"));
        assertThat(out.getContent(), is(notNullValue()));
        assertThat(out.toString(), not(containsString("secret-cw-kube-token")));

        var decryptedYaml = runContext.decrypt(out.getContent().getValue());
        assertThat(decryptedYaml, containsString("kind: Config"));
        assertThat(decryptedYaml, containsString("https://abc123.k8s.us-east-04a.coreweave.com"));
        assertThat(decryptedYaml, containsString("secret-cw-kube-token"));

        stubFor(get(urlEqualTo("/v1beta1/cks/clusters/c-pending"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"cluster\": {\"id\": \"c-pending\", \"status\": \"STATUS_CREATING\"}}")));

        assertThrows(IllegalStateException.class, () -> TestKubeconfigGet.builder()
            .id(IdUtils.create())
            .apiToken(Property.ofValue("secret-cw-kube-token"))
            .apiUrl(Property.ofValue(apiUrl))
            .clusterId(Property.ofValue("c-pending"))
            .build()
            .run(runContext));
    }
}
