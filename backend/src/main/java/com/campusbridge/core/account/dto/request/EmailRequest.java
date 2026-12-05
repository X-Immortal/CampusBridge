package com.campusbridge.core.account.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record EmailRequest(@NotBlank @Email @Size(max = 120) String email) {
    public EmailRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
