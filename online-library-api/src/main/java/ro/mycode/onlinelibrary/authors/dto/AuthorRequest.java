package ro.mycode.onlinelibrary.authors.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AuthorRequest(@NotNull @Size(min = 1, max = 120) String fullName) {
}
