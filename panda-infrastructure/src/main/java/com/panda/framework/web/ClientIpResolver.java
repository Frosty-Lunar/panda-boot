package com.panda.framework.web;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 可信代理场景下的客户端 IP 解析器。
 */
@Component
@RequiredArgsConstructor
public class ClientIpResolver {

    private static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";
    private static final Pattern IP_LITERAL_PATTERN = Pattern.compile("[0-9A-Fa-f:.]+");

    private final WebSecurityProperties webSecurityProperties;

    /**
     * 默认使用 TCP 对端地址；仅当对端属于可信反向代理时，才从 X-Forwarded-For 链中获取客户端地址。
     */
    public String resolve(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        if (!isTrustedProxy(remoteAddress)) {
            return remoteAddress;
        }
        List<String> forwardedAddresses = parseForwardedAddresses(request.getHeader(FORWARDED_FOR_HEADER));
        for (int index = forwardedAddresses.size() - 1; index >= 0; index--) {
            String address = forwardedAddresses.get(index);
            if (!isTrustedProxy(address)) {
                return address;
            }
        }
        return remoteAddress;
    }

    private List<String> parseForwardedAddresses(String header) {
        if (StrUtil.isBlank(header)) {
            return List.of();
        }
        List<String> addresses = new ArrayList<>();
        for (String value : header.split(",")) {
            String address = StrUtil.trimToNull(value);
            if (address != null && parseIpLiteral(address) != null) {
                addresses.add(address);
            }
        }
        return addresses;
    }

    private boolean isTrustedProxy(String address) {
        byte[] addressBytes = parseIpLiteral(address);
        if (addressBytes == null) {
            return false;
        }
        for (String configuredProxy : StrUtil.splitTrim(webSecurityProperties.getTrustedProxies(), ',')) {
            if (matchesCidr(addressBytes, configuredProxy)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesCidr(byte[] addressBytes, String configuredProxy) {
        String[] parts = configuredProxy.split("/", -1);
        if (parts.length > 2) {
            return false;
        }
        byte[] networkBytes = parseIpLiteral(parts[0]);
        if (networkBytes == null || networkBytes.length != addressBytes.length) {
            return false;
        }
        int maxPrefixLength = networkBytes.length * Byte.SIZE;
        int prefixLength = maxPrefixLength;
        if (parts.length == 2) {
            try {
                prefixLength = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
                return false;
            }
            if (prefixLength < 0 || prefixLength > maxPrefixLength) {
                return false;
            }
        }
        int fullBytes = prefixLength / Byte.SIZE;
        int remainingBits = prefixLength % Byte.SIZE;
        if (!Arrays.equals(Arrays.copyOf(addressBytes, fullBytes), Arrays.copyOf(networkBytes, fullBytes))) {
            return false;
        }
        if (remainingBits == 0) {
            return true;
        }
        int mask = 0xFF << (Byte.SIZE - remainingBits);
        return (addressBytes[fullBytes] & mask) == (networkBytes[fullBytes] & mask);
    }

    private byte[] parseIpLiteral(String value) {
        String address = StrUtil.trimToNull(value);
        if (address == null || !IP_LITERAL_PATTERN.matcher(address).matches()) {
            return null;
        }
        try {
            return InetAddress.getByName(address).getAddress();
        } catch (UnknownHostException ignored) {
            return null;
        }
    }
}
