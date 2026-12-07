package ro.mycode.onlinelibrary.books.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record BookSearchRequest(
        Long authorId,
        String search,
        @Min(0) Integer page,
        @Min(1) @Max(50) Integer size,
        @Pattern(regexp = "title|publishedYear|createdAt",
                message = "must be one of: title, publishedYear, createdAt") String sort,
        @Pattern(regexp = "asc|desc", message = "must be one of: asc, desc") String direction) {

    public BookSearchRequest {
        page = page == null ? 0 : page;
        size = size == null ? 12 : size;
        sort = sort == null ? "title" : sort;
        direction = direction == null ? "asc" : direction;
    }
}
