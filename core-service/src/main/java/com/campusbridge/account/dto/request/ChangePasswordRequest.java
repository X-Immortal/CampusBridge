package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangePasswordRequest(@NotBlank String oldPassword,
                                    @NotBlank @Pattern(regexp = PasswordPolicy.PATTERN) String newPassword) {
}
