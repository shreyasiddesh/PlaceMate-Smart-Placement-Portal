package com.placemate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The static frontend is public (it contains no data) while the API stays protected. ENVIRONMENT: H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class FrontendServingTest {

    private static final List<String> PAGES = List.of("/index.html", "/student.html", "/recruiter.html", "/admin.html");

    @Autowired
    MockMvc mockMvc;

    private String body(String path) throws Exception {
        return mockMvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void rootAndAllPagesAndAssetsAreServedWithoutLogin() throws Exception {
        // Spring answers "/" by forwarding to the welcome page (MockMvc reports the forward instead of following it)
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        for (String page : PAGES) {
            assertThat(body(page)).contains("<title>PlaceMate");
        }
        assertThat(body("/css/style.css")).contains(".btn");
        for (String script : List.of("/js/api.js", "/js/index.js", "/js/student.js", "/js/recruiter.js", "/js/admin.js")) {
            assertThat(body(script)).isNotBlank();
        }
    }

    @Test
    void pagesObeyTheContentSecurityPolicyNoInlineScriptsStylesOrHandlers() throws Exception {
        for (String page : PAGES) {
            String html = body(page);
            assertThat(html).as(page).contains("Content-Security-Policy");
            assertThat(html).as(page + " inline script").doesNotContainPattern("<script(?![^>]*\\bsrc=)[^>]*>");
            assertThat(html).as(page + " inline style attribute").doesNotContainPattern("\\sstyle\\s*=");
            assertThat(html).as(page + " inline style tag").doesNotContain("<style");
            assertThat(html).as(page + " inline event handler").doesNotContainPattern("\\son[a-z]+\\s*=");
        }
    }

    @Test
    void theJavaScriptNeverWritesUserDataWithInnerHtml() throws Exception {
        for (String script : List.of("/js/api.js", "/js/index.js", "/js/student.js", "/js/recruiter.js", "/js/admin.js")) {
            assertThat(body(script)).as(script).doesNotContain("innerHTML").doesNotContain("document.write").doesNotContain("eval(");
        }
    }

    @Test
    void theApiIsStillProtected() throws Exception {
        mockMvc.perform(get("/api/jobs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/applications")).andExpect(status().isUnauthorized());
    }
}
