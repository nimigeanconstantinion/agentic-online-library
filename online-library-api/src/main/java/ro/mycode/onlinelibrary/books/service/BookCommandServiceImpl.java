package ro.mycode.onlinelibrary.books.service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorNotFoundException;
import ro.mycode.onlinelibrary.authors.model.Author;
import ro.mycode.onlinelibrary.authors.repository.AuthorRepository;
import ro.mycode.onlinelibrary.books.dto.BookRequest;
import ro.mycode.onlinelibrary.books.dto.BookResponse;
import ro.mycode.onlinelibrary.books.exceptions.BookAlreadyExistsException;
import ro.mycode.onlinelibrary.books.exceptions.BookNotFoundException;
import ro.mycode.onlinelibrary.books.mapper.BookMapper;
import ro.mycode.onlinelibrary.books.model.Book;
import ro.mycode.onlinelibrary.books.repository.BookRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class BookCommandServiceImpl implements BookCommandService {

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final Clock clock;

    @Override
    public BookResponse create(BookRequest request) {
        if (bookRepository.existsByIsbn(request.isbn())) {
            throw new BookAlreadyExistsException(request.isbn());
        }
        Set<Author> authors = findAuthors(request.authorIds());
        Book book = BookMapper.toEntity(request, authors, Instant.now(clock));
        return BookMapper.toResponse(bookRepository.save(book));
    }

    @Override
    public BookResponse update(Long id, BookRequest request) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        if (bookRepository.existsByIsbnAndIdNot(request.isbn(), id)) {
            throw new BookAlreadyExistsException(request.isbn());
        }
        Set<Author> authors = findAuthors(request.authorIds());
        BookMapper.copyToEntity(request, authors, book);
        return BookMapper.toResponse(bookRepository.save(book));
    }

    @Override
    public void delete(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        bookRepository.delete(book);
    }

    private Set<Author> findAuthors(List<Long> authorIds) {
        Map<Long, Author> found = authorRepository.findAllById(authorIds).stream()
                .collect(Collectors.toMap(Author::getId, Function.identity()));
        Set<Author> authors = new LinkedHashSet<>();
        for (Long authorId : authorIds) {
            Author author = found.get(authorId);
            if (author == null) {
                throw new AuthorNotFoundException(authorId);
            }
            authors.add(author);
        }
        return authors;
    }
}
