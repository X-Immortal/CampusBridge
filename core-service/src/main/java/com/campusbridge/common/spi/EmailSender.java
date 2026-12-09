package com.campusbridge.common.spi;

public interface EmailSender {
    void send(String recipient, String subject, String text);
}
