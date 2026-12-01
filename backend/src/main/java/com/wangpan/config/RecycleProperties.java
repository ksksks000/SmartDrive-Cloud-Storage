package com.wangpan.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "wangpan.recycle")
public class RecycleProperties {

    private int retentionDays = 30;
}
