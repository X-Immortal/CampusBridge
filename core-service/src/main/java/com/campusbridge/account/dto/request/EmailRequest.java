package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailRequest(@NotBlank @Email @Size(min = 1, max = 120) String email) {
    public EmailRequest {
        email = EmailAddresses.normalize(email);
    }
}
