package com.campusbridge.core.account.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import jakarta.validation.constraints.Pattern;

public record EmailCodeRequest(@NotBlank @Email @Size(max = 120) String email,
                               @NotBlank @Pattern(regexp = "[0-9]{6}") String code) {
    public EmailCodeRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
