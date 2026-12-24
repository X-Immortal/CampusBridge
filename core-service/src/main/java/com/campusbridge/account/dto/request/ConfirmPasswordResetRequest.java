package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import com.campusbridge.account.validation.PasswordPolicy;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConfirmPasswordResetRequest(
        @NotBlank @Email @Size(min = 1, max = 120) String email,
        @NotBlank @Size(min = 43, max = 43) @Pattern(regexp = "^[A-Za-z0-9_-]{43}$") String resetToken,
        @NotBlank @Size(min = 8, max = 32) @Pattern(regexp = PasswordPolicy.PATTERN) String newPassword) {
    public ConfirmPasswordResetRequest {
        email = EmailAddresses.normalize(email);
    }
}
