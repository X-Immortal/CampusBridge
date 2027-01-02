package com.campusbridge.common.store;

import com.github.f4b6a3.uuid.util.UuidComparator;
import java.util.UUID;

/** 按 MySQL BINARY(16) 的字节序排列用户，统一会话唯一键和双用户加锁顺序。 */
public record OrderedUserPair(UUID first, UUID second) {
    public OrderedUserPair {
        if (UuidComparator.opaqueCompare(first, second) > 0) {
            UUID swap = first;
            first = second;
            second = swap;
        }
    }
}
