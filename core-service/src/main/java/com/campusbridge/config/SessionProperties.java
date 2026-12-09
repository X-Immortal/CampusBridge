package com.campusbridge.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties("campusbridge.session")
public class SessionProperties {
    private boolean cookieSecure = true;
}
