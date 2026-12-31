package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record TokenLoginRequest(@NotBlank @Email @Size(min = 1, max = 120) String email,
                                @NotBlank @Size(min = 1, max = 72) String password,
                                @Nullable String refreshToken) {
    public TokenLoginRequest {
        email = EmailAddresses.normalize(email);
    }
}
