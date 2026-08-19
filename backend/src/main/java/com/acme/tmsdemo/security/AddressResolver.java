package com.acme.tmsdemo.security;

import java.net.InetAddress;
import java.util.List;

@FunctionalInterface
public interface AddressResolver {
    List<InetAddress> resolve(String host) throws Exception;
}
