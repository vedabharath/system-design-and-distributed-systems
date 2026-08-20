package com.bharath.systemdesign.webcrawler.domain;
import java.util.List;
public record PaginatedResponse<T>(int page, int size, long totalElements, int totalPages, boolean hasNext, List<T> items) {
    public PaginatedResponse { items = List.copyOf(items); }
}
