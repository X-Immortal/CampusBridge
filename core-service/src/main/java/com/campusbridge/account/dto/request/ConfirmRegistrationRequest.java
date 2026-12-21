package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.Nicknames;
import com.campusbridge.account.validation.PasswordPolicy;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConfirmRegistrationRequest(
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String registrationToken,
        @NotBlank @Pattern(regexp = PasswordPolicy.PATTERN) String password,
        @Size(min = 1, max = 20) @Pattern(regexp = Nicknames.FORMAT) String nickname) {
}
