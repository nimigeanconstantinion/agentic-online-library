package ro.mycode.onlinelibrary.books.repository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlinelibrary.books.model.Book;

public final class BookSpecifications {

    private BookSpecifications() {
    }

    public static Specification<Book> hasAuthor(Long authorId) {
        return (root, query, builder) -> {
            if (authorId == null) {
                return null;
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Book> book = subquery.from(Book.class);
            subquery.select(book.get("id"))
                    .where(builder.equal(book.get("id"), root.get("id")),
                            builder.equal(book.join("authors").get("id"), authorId));
            return builder.exists(subquery);
        };
    }

    public static Specification<Book> titleContains(String search) {
        return (root, query, builder) -> search == null || search.isBlank()
                ? null
                : builder.like(builder.lower(root.get("title")),
                        "%" + escapeLike(search.trim().toLowerCase()) + "%", '\\');
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
