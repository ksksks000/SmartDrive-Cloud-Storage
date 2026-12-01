package com.wangpan.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "wangpan.jwt")
public class JwtProperties {

    private String secret;
    private long accessExpireMinutes;
    private long refreshExpireDays;
}

