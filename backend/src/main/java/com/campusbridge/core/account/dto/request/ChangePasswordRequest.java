package com.campusbridge.core.account.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangePasswordRequest(@NotBlank String oldPassword,
                                    @NotBlank @Pattern(regexp = PasswordPolicy.PATTERN) String newPassword) {
}
