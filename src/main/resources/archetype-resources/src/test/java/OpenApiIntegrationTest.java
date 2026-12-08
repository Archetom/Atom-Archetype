#set( $dollar = '$' )
package ${package};

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
class OpenApiIntegrationTest extends BaseIntegrationTest {

    @Test
    void openApiPublishesApplicationTitleAndActiveTestSecuritySchemes() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}.info.title").value("${artifactId}-test API"))
                .andExpect(jsonPath("${dollar}.components.securitySchemes.devUserId.name").value("X-Dev-User-Id"))
                .andExpect(jsonPath("${dollar}.components.securitySchemes.devTenantId.name").value("X-Dev-Tenant-Id"));
    }
}
