package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank String oldPassword,
        @NotBlank @Size(min = 8, max = 32) @Pattern(regexp = PasswordPolicy.PATTERN) String newPassword) {
}
