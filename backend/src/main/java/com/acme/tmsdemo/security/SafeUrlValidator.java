package com.acme.tmsdemo.security;

import java.net.InetAddress;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class SafeUrlValidator {
    private final AddressResolver resolver;
    private final boolean allowHttp;

    public SafeUrlValidator(boolean allowHttp) {
        this(host -> Arrays.asList(InetAddress.getAllByName(host)), allowHttp);
    }

    public SafeUrlValidator(AddressResolver resolver, boolean allowHttp) {
        this.resolver = resolver;
        this.allowHttp = allowHttp;
    }

    public URI validate(String value) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("https") || (allowHttp && scheme.equals("http")))) {
                throw new IllegalArgumentException(allowHttp ? "只允许 HTTP(S) 地址" : "只允许 HTTPS 地址");
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new IllegalArgumentException("URL 缺少有效主机名");
            }
            String normalized = host.toLowerCase(Locale.ROOT);
            if (normalized.equals("localhost") || normalized.endsWith(".local")
                || normalized.endsWith(".internal") || normalized.endsWith(".cluster.local")) {
                throw new IllegalArgumentException("不允许访问内部域名");
            }
            List<InetAddress> addresses = resolver.resolve(host);
            if (addresses.isEmpty() || addresses.stream().anyMatch(SafeUrlValidator::notPublic)) {
                throw new IllegalArgumentException("不允许访问非公网地址");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("无法解析目标地址", exception);
        }
    }

    private static boolean notPublic(InetAddress address) {
        byte[] bytes = address.getAddress();
        boolean uniqueLocalV6 = bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
        return address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
            || address.isSiteLocalAddress() || address.isMulticastAddress() || uniqueLocalV6;
    }
}
