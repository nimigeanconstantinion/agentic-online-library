package ro.mycode.onlinelibrary.books;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import ro.mycode.onlinelibrary.authors.AuthorFixtures;
import ro.mycode.onlinelibrary.books.dto.BookRequest;
import ro.mycode.onlinelibrary.books.dto.BookResponse;
import ro.mycode.onlinelibrary.books.model.Book;

public final class BookFixtures {

    public static final Instant CREATED_AT = Instant.parse("2026-01-15T10:00:00Z");
    public static final Clock FIXED_CLOCK = Clock.fixed(CREATED_AT, ZoneOffset.UTC);
    public static final String DUNE_ISBN = "9780441172719";

    private BookFixtures() {
    }

    public static BookRequest duneRequest() {
        return new BookRequest(DUNE_ISBN, "Dune", 1965, 3, List.of(1L));
    }

    public static Book dune(Long id) {
        return Book.builder()
                .id(id)
                .isbn(DUNE_ISBN)
                .title("Dune")
                .publishedYear(1965)
                .totalCopies(3)
                .createdAt(CREATED_AT)
                .authors(new LinkedHashSet<>(Set.of(AuthorFixtures.herbert(1L))))
                .build();
    }

    public static Book foundation(Long id) {
        return Book.builder()
                .id(id)
                .isbn("9780553293357")
                .title("Foundation")
                .publishedYear(1951)
                .totalCopies(2)
                .createdAt(CREATED_AT)
                .authors(new LinkedHashSet<>(Set.of(AuthorFixtures.asimov(2L))))
                .build();
    }

    public static BookResponse duneResponse(Long id) {
        return new BookResponse(id, DUNE_ISBN, "Dune", 1965, 3, 3, CREATED_AT,
                List.of(AuthorFixtures.herbertResponse(1L)));
    }
}
