package com.campusbridge.support;

import com.campusbridge.common.web.GlobalExceptionHandler;
import com.campusbridge.common.web.TraceIdFilter;
import com.campusbridge.config.JsonConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static com.campusbridge.support.TestIds.uid;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public abstract class ControllerTestSupport implements TestCaller {
    protected final ObjectMapper json = strictJson();
    protected MockMvc mvc;

    private static ObjectMapper strictJson() {
        var builder = Jackson2ObjectMapperBuilder.json();
        new JsonConfig().strictScalarTypes().customize(builder);
        return builder.build();
    }

    protected void setUpMvc(Object... controllers) {
        asVerified(uid(7));
        mvc = MockMvcBuilders.standaloneSetup(controllers)
                .setMessageConverters(new ResourceHttpMessageConverter(), new MappingJackson2HttpMessageConverter(json))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();
    }

    protected void assertInvalidPost(String path, String body, String field) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
    }
}
