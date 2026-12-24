package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailCodeRequest(
        @NotBlank @Email @Size(min = 1, max = 120) String email,
        @NotBlank @Size(min = 6, max = 6) @Pattern(regexp = "^[0-9]{6}$") String code) {
    public EmailCodeRequest {
        email = EmailAddresses.normalize(email);
    }
}
