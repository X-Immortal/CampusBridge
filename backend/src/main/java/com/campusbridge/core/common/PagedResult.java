package com.campusbridge.core.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.function.Function;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PagedResult<T> {
    private List<T> items;
    private Integer page;
    private Integer size;
    private Long total;

    public <R> PagedResult<R> map(Function<? super T, R> mapper) {
        return new PagedResult<>(items.stream().map(mapper).toList(), page, size, total);
    }
}
