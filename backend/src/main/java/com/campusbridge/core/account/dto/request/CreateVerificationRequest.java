package com.campusbridge.core.account.dto.request;

import com.campusbridge.core.account.validation.Nicknames;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateVerificationRequest(
        @NotBlank @Size(min = 2, max = 20) @Pattern(regexp = Nicknames.FORMAT) String realName,
        @NotBlank @Pattern(regexp = "[0-9]{6,20}") String studentNumber,
        @NotBlank @Size(max = 100) String school,
        @Size(max = 100) String department) {
}
