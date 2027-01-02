package com.campusbridge.config;

import com.campusbridge.chat.dto.MessageInput;
import com.campusbridge.chat.dto.MessagePart;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class JsonConfig {
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer strictScalarTypes() {
        return builder -> builder.mixIn(MessagePart.class, MessagePart.JsonTypes.class)
                .mixIn(MessageInput.class, MessageInput.JsonTypes.class)
                .featuresToEnable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .featuresToDisable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
    }
}
