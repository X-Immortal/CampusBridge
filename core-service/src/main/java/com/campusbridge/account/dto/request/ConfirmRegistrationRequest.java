package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import com.campusbridge.account.validation.Nicknames;
import com.campusbridge.account.validation.PasswordPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.CodePointLength;
import org.jspecify.annotations.Nullable;

public record ConfirmRegistrationRequest(
        @NotBlank @Email @Size(min = 1, max = 120) String email,
        @NotBlank @Size(min = 43, max = 43) @Pattern(regexp = "^[A-Za-z0-9_-]{43}$") String registrationToken,
        @NotBlank @Size(min = 8, max = 32) @Pattern(regexp = PasswordPolicy.PATTERN) String password,
        @Schema(minLength = 1, maxLength = Nicknames.MAX_LENGTH, description = "昵称长度按 Unicode 码点计算")
        @Pattern(regexp = Nicknames.FORMAT)
        @CodePointLength(min = 1, max = Nicknames.MAX_LENGTH) @Nullable String nickname) {
    public ConfirmRegistrationRequest {
        email = EmailAddresses.normalize(email);
    }
}
