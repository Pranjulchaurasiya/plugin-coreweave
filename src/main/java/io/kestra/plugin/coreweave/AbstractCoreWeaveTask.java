package io.kestra.plugin.coreweave;

import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.Task;
import io.kestra.core.runners.RunContext;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/**
 * Shared base task providing CoreWeave API token authentication and client construction.
 */
@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
public abstract class AbstractCoreWeaveTask extends Task {
    @NotNull
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @PluginProperty(group = "connection", secret = true)
    @Schema(
        title = "CoreWeave API token",
        description = """
            Bearer API access token created in the CoreWeave Cloud Console. Store as a Kestra secret (e.g., `{{ secret('COREWEAVE_API_TOKEN') }}`).
            """
    )
    private Property<String> apiToken;

    @Builder.Default
    @PluginProperty(group = "connection")
    @Schema(
        title = "CoreWeave API base URL",
        description = """
            Base URL for the CoreWeave REST API (`https://api.coreweave.com`). Must use HTTPS on `coreweave.com`.
            """
    )
    private Property<String> apiUrl = Property.ofValue(CoreWeaveClient.DEFAULT_API_URL);

    protected CoreWeaveClient createClient(RunContext runContext) throws IllegalVariableEvaluationException {
        var rToken = requireProperty(runContext, this.apiToken, "apiToken");
        var rUrl = runContext.render(this.apiUrl).as(String.class).orElse(CoreWeaveClient.DEFAULT_API_URL);
        return new CoreWeaveClient(runContext, rUrl, rToken);
    }

    protected static String requireProperty(RunContext runContext, Property<String> property, String propertyName)
        throws IllegalVariableEvaluationException {
        return runContext.render(property).as(String.class)
            .filter(value -> !value.isBlank())
            .orElseThrow(() -> new IllegalArgumentException("Missing required property '" + propertyName + "'"));
    }
}
