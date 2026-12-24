package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.EmailAddresses;
import com.campusbridge.account.validation.Nicknames;
import com.campusbridge.account.validation.PasswordPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "邮箱注册请求")
public record RegisterRequest(
        @NotBlank @Email @Size(min = 1, max = 120) String email,
        @NotBlank @Size(min = 8, max = 32) @Pattern(regexp = PasswordPolicy.PATTERN) String password,
        @NotBlank @Size(min = 6, max = 6) @Pattern(regexp = "^[0-9]{6}$") String code,
        @Size(min = 1, max = 20) @Pattern(regexp = Nicknames.FORMAT) String nickname) {
    public RegisterRequest {
        email = EmailAddresses.normalize(email);
    }
}
