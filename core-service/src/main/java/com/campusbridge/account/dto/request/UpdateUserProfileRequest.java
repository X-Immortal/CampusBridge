package com.campusbridge.account.dto.request;

import com.campusbridge.account.validation.Nicknames;
import com.campusbridge.common.enums.Campus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.CodePointLength;
import org.jspecify.annotations.Nullable;

public record UpdateUserProfileRequest(
        @Schema(minLength = 1, maxLength = Nicknames.MAX_LENGTH, description = "昵称长度按 Unicode 码点计算")
        @NotBlank @Pattern(regexp = Nicknames.FORMAT)
        @CodePointLength(min = 1, max = Nicknames.MAX_LENGTH) String nickname,
        @Size(max = 500, message = "bio is too long") @Nullable String bio,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Size(max = 100, message = "college is too long") @Nullable String college,
        @Size(max = 20, message = "interestTags count exceeds limit")
        @Nullable List<@NotNull @Size(max = 30, message = "tag length exceeds limit") String> interestTags,
        @Size(max = 20, message = "skillTags count exceeds limit")
        @Nullable List<@NotNull @Size(max = 30, message = "tag length exceeds limit") String> skillTags) {
}
