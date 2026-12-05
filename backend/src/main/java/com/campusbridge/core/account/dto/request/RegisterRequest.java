package com.campusbridge.core.account.dto.request;

import com.campusbridge.core.account.validation.Nicknames;
import com.campusbridge.core.account.validation.PasswordPolicy;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import jakarta.validation.constraints.Pattern;

public record RegisterRequest(@NotBlank @Email @Size(max = 120) String email,
                              @NotBlank @Pattern(regexp = PasswordPolicy.PATTERN) String password,
                              @NotBlank @Pattern(regexp = "[0-9]{6}") String code,
                              @Size(min = 1, max = 20) @Pattern(regexp = Nicknames.FORMAT) String nickname) {
    public RegisterRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
