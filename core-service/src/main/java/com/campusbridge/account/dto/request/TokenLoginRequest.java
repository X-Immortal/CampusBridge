package com.campusbridge.account.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record TokenLoginRequest(@NotBlank @Email @Size(max = 120) String email,
                                @NotBlank @Size(max = 72) String password,
                                String refreshToken) {
    public TokenLoginRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
