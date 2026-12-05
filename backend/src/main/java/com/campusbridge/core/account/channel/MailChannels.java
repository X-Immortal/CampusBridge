package com.campusbridge.core.account.channel;

import com.campusbridge.core.common.spi.EmailSender;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.client.RestClient;

@Configuration
@Slf4j
public class MailChannels {
    @Bean
    @ConditionalOnProperty(name = "campusbridge.mail.channel", havingValue = "http", matchIfMissing = true)
    EmailSender httpMail(@Value("${campusbridge.mail.api-base:}") String base,
                         @Value("${campusbridge.mail.api-key:}") String key) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        var client = RestClient.builder().baseUrl(base).requestFactory(factory).build();
        return (address, subject, text) -> {
            if (base.isBlank() || key.isBlank()) {
                throw new IllegalStateException("邮件 API 未配置");
            }
            JsonNode body = client.post().uri("/mail/send").headers(h -> h.setBearerAuth(key))
                    .header("Idempotency-Key", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("to", address, "subject", subject, "text", text)).retrieve().body(JsonNode.class);
            if (body == null || body.path("id").asText().isBlank()
                    || !java.util.Set.of("queued", "submitted").contains(body.path("status").asText())) {
                throw new IllegalStateException("邮件未受理");
            }
        };
    }

    @Bean
    @ConditionalOnProperty(name = "campusbridge.mail.channel", havingValue = "smtp")
    EmailSender smtpMail(JavaMailSender mail, @Value("${spring.mail.username}") String from) {
        return (address, subject, text) -> {
            var message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(address);
            message.setSubject(subject);
            message.setText(text);
            mail.send(message);
        };
    }

    @Bean
    @ConditionalOnProperty(name = "campusbridge.mail.channel", havingValue = "log")
    EmailSender logMail() {
        return (address, subject, text) -> log.info("本地验证邮件 recipient={} subject={} text={}", address, subject, text);
    }
}
