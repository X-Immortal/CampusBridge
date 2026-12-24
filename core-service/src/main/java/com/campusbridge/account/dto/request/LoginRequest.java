package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(@NotBlank @Email @Size(min = 1, max = 120) String email,
                           @NotBlank @Size(min = 1, max = 72) String password) {
    public LoginRequest {
        email = EmailAddresses.normalize(email);
    }
}
