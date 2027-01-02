package com.campusbridge.discovery.dto.query;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ContentTitleQuery {
    @Size(max = 100)
    private Set<@NotNull UUID> taskIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull UUID> postIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull UUID> userIds = Set.of();

    @Size(max = 100)
    private Set<@NotNull UUID> replyIds = Set.of();
}
