package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.Nicknames;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record CreateVerificationRequest(
        @NotBlank @Size(min = 2, max = 20) @Pattern(regexp = Nicknames.FORMAT) String realName,
        @NotBlank @Size(min = 6, max = 20) @Pattern(regexp = "^[0-9]{6,20}$") String studentNumber,
        @NotBlank @Size(min = 1, max = 100) String school,
        @Size(max = 100) @Nullable String department) {
}
