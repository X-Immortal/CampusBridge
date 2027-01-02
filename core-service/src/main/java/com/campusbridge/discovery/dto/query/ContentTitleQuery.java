package com.campusbridge.discovery.dto.query;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ContentTitleQuery {
    @Size(max = 100)
    private Set<@NotNull @Positive Long> taskIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull @Positive Long> postIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull @Positive Long> userIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull @Positive Long> replyIds = Set.of();
}
