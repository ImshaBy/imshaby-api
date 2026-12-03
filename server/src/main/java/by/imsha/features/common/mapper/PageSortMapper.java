package by.imsha.features.common.mapper;

import org.springframework.data.domain.Sort;

import java.util.List;

public final class PageSortMapper {
    private PageSortMapper() {
    }

    public static List<Object> toOrders(Sort sort) {
        return sort.stream().map(Object.class::cast).toList();
    }
}
