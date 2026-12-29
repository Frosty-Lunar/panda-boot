package com.panda.framework.web;

import com.panda.framework.web.WebSecurityProperties;
import com.panda.framework.web.ClientIpResolver;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpResolverTest {

    @Test
    void ignoresForwardedHeadersForDirectRequestsByDefault() {
        MockHttpServletRequest request = request("192.0.2.10", "203.0.113.10, 10.0.0.5");

        assertEquals("192.0.2.10", resolver("").resolve(request));
    }

    @Test
    void resolvesFirstUntrustedAddressWhenPeerIsTrustedProxy() {
        MockHttpServletRequest request = request("10.0.0.2", "203.0.113.10, 10.0.0.1");

        assertEquals("203.0.113.10", resolver("10.0.0.0/24").resolve(request));
    }

    @Test
    void ignoresInvalidForwardedValuesAndFallsBackToTrustedPeer() {
        MockHttpServletRequest request = request("10.0.0.2", "unknown, example.com");

        assertEquals("10.0.0.2", resolver("10.0.0.2").resolve(request));
    }

    private static ClientIpResolver resolver(String trustedProxies) {
        WebSecurityProperties properties = new WebSecurityProperties();
        properties.setTrustedProxies(trustedProxies);
        return new ClientIpResolver(properties);
    }

    private static MockHttpServletRequest request(String remoteAddress, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddress);
        request.addHeader("X-Forwarded-For", forwardedFor);
        return request;
    }
}
