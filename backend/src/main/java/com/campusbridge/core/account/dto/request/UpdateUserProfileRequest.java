package com.campusbridge.core.account.dto.request;

import com.campusbridge.core.account.validation.Nicknames;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateUserProfileRequest(
        @NotBlank @Pattern(regexp = Nicknames.FORMAT) @Size(max = 20) String nickname,
        @Size(max = 500, message = "bio is too long") String bio,
        @Size(max = 100, message = "campus is too long") String campus,
        @Size(max = 100, message = "college is too long") String college,
        @Size(max = 20, message = "interestTags count exceeds limit")
        List<@Size(max = 30, message = "tag length exceeds limit") String> interestTags,
        @Size(max = 20, message = "skillTags count exceeds limit")
        List<@Size(max = 30, message = "tag length exceeds limit") String> skillTags) {
}
