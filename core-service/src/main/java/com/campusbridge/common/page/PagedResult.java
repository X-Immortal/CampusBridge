package com.campusbridge.common.page;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Schema(description = "按页返回的查询结果")
public record PagedResult<T>(List<T> items, Integer page, Integer size, Long total) {
    public <R> PagedResult<R> map(Function<? super T, R> mapper) {
        return new PagedResult<>(items.stream().map(mapper).toList(), page, size, total);
    }
}
