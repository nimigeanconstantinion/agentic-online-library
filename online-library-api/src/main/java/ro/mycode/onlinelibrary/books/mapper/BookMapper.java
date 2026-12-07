package ro.mycode.onlinelibrary.books.mapper;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import ro.mycode.onlinelibrary.authors.mapper.AuthorMapper;
import ro.mycode.onlinelibrary.authors.model.Author;
import ro.mycode.onlinelibrary.books.dto.BookRequest;
import ro.mycode.onlinelibrary.books.dto.BookResponse;
import ro.mycode.onlinelibrary.books.model.Book;

public final class BookMapper {

    private BookMapper() {
    }

    public static Book toEntity(BookRequest request, Set<Author> authors, Instant createdAt) {
        return Book.builder()
                .isbn(request.isbn())
                .title(request.title())
                .publishedYear(request.publishedYear())
                .totalCopies(request.totalCopies())
                .createdAt(createdAt)
                .authors(new LinkedHashSet<>(authors))
                .build();
    }

    public static void copyToEntity(BookRequest request, Set<Author> authors, Book book) {
        book.setIsbn(request.isbn());
        book.setTitle(request.title());
        book.setPublishedYear(request.publishedYear());
        book.setTotalCopies(request.totalCopies());
        book.getAuthors().clear();
        book.getAuthors().addAll(authors);
    }

    public static BookResponse toResponse(Book book) {
        return new BookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getPublishedYear(),
                book.getTotalCopies(),
                book.getTotalCopies(),
                book.getCreatedAt(),
                book.getAuthors().stream()
                        .sorted(Comparator.comparing(Author::getFullName).thenComparing(Author::getId))
                        .map(AuthorMapper::toResponse)
                        .toList());
    }
}
