package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TokenLoginRequest(@NotBlank @Email @Size(max = 120) String email,
                                @NotBlank @Size(max = 72) String password,
                                String refreshToken) {
    public TokenLoginRequest {
        email = EmailAddresses.normalize(email);
    }
}
