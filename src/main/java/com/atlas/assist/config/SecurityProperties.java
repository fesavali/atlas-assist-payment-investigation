package com.atlas.assist.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "atlas.security")
public record SecurityProperties(List<TokenEntry> tokens) {

    public record TokenEntry(String token, String tenantId) {
    }

    public SecurityProperties {
        tokens = tokens == null ? List.of() : List.copyOf(tokens);
    }
}
