package com.panda.common.util;

import com.panda.common.util.HttpUtils;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HttpUtilsTest {

    @Test
    void replaceUrlQueryOverwritesOnlyTargetParameterAndKeepsOthers() {
        String result = HttpUtils.replaceUrlQuery(
                "https://example.test/callback?state=kept&code=old#frag",
                "code",
                "new-code"
        );

        UriComponents uri = UriComponentsBuilder.fromUriString(result).build();
        MultiValueMap<String, String> queryParams = uri.getQueryParams();
        assertEquals(List.of("new-code"), queryParams.get("code"));
        assertEquals(List.of("kept"), queryParams.get("state"));
        assertEquals("frag", uri.getFragment());
    }

    @Test
    void obtainBasicAuthorizationUsesDecodedAuthorizationHeaderBeforeParameters() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Basic " + basicToken("header-client", "header-secret"));
        request.addParameter("client_id", "param-client");
        request.addParameter("client_secret", "param-secret");

        assertArrayEquals(
                new String[]{"header-client", "header-secret"},
                HttpUtils.obtainBasicAuthorization(request)
        );
    }

    @Test
    void obtainBasicAuthorizationFallsBackToClientParameters() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("client_id", "param-client");
        request.addParameter("client_secret", "param-secret");

        assertArrayEquals(
                new String[]{"param-client", "param-secret"},
                HttpUtils.obtainBasicAuthorization(request)
        );
    }

    @Test
    void obtainBasicAuthorizationRejectsIncompleteCredentials() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("client_id", "param-client");

        assertNull(HttpUtils.obtainBasicAuthorization(request));
    }

    private static String basicToken(String clientId, String clientSecret) {
        return Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
    }
}
