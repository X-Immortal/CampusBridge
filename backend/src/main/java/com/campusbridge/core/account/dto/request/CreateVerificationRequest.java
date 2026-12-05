package com.campusbridge.core.account.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateVerificationRequest {
    @NotBlank @Size(min = 2, max = 20) @Pattern(regexp = Nicknames.FORMAT)
    public String realName;
    @NotBlank @Pattern(regexp = "[0-9]{6,20}")
    public String studentNumber;
    @NotBlank @Size(max = 100)
    public String school;
    @Size(max = 100)
    public String department;
}
