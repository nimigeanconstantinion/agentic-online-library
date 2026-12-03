package ro.mycode.onlinelibrary.books.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlinelibrary.authors.AuthorFixtures;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorNotFoundException;
import ro.mycode.onlinelibrary.authors.repository.AuthorRepository;
import ro.mycode.onlinelibrary.books.BookFixtures;
import ro.mycode.onlinelibrary.books.dto.BookRequest;
import ro.mycode.onlinelibrary.books.dto.BookResponse;
import ro.mycode.onlinelibrary.books.exceptions.BookAlreadyExistsException;
import ro.mycode.onlinelibrary.books.exceptions.BookNotFoundException;
import ro.mycode.onlinelibrary.books.model.Book;
import ro.mycode.onlinelibrary.books.repository.BookRepository;

@ExtendWith(MockitoExtension.class)
class BookCommandServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private AuthorRepository authorRepository;

    @Mock
    private Clock clock;

    @InjectMocks
    private BookCommandServiceImpl bookCommandService;

    @Test
    void createSavesBookWithCreationDateFromClock() {
        // Arrange
        when(bookRepository.existsByIsbn(BookFixtures.DUNE_ISBN)).thenReturn(false);
        when(authorRepository.findAllById(Set.of(1L))).thenReturn(List.of(AuthorFixtures.herbert(1L)));
        when(clock.instant()).thenReturn(BookFixtures.CREATED_AT);
        when(bookRepository.save(any(Book.class))).thenReturn(BookFixtures.dune(1L));

        // Act
        BookResponse created = bookCommandService.create(BookFixtures.duneRequest());

        // Assert
        ArgumentCaptor<Book> saved = ArgumentCaptor.forClass(Book.class);
        verify(bookRepository).save(saved.capture());
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(BookFixtures.CREATED_AT);
        assertThat(saved.getValue().getIsbn()).isEqualTo(BookFixtures.DUNE_ISBN);
        assertThat(saved.getValue().getAuthors()).extracting("fullName").containsExactly("Frank Herbert");
        assertThat(created).isEqualTo(BookFixtures.duneResponse(1L));
    }

    @Test
    void createThrowsWhenIsbnIsTaken() {
        // Arrange
        when(bookRepository.existsByIsbn(BookFixtures.DUNE_ISBN)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.create(BookFixtures.duneRequest()))
                .isInstanceOf(BookAlreadyExistsException.class)
                .hasMessage("Book with ISBN '9780441172719' already exists");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    void createThrowsWhenAnAuthorDoesNotExist() {
        // Arrange
        when(bookRepository.existsByIsbn(BookFixtures.DUNE_ISBN)).thenReturn(false);
        when(authorRepository.findAllById(Set.of(1L))).thenReturn(List.of());

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.create(BookFixtures.duneRequest()))
                .isInstanceOf(AuthorNotFoundException.class)
                .hasMessage("Author with id 1 was not found");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    void updateCopiesRequestFieldsOntoExistingBook() {
        // Arrange
        BookRequest request = new BookRequest("9780441013593", "Dune (40th Anniversary)", 2005, 5, Set.of(2L));
        when(bookRepository.findById(1L)).thenReturn(Optional.of(BookFixtures.dune(1L)));
        when(bookRepository.existsByIsbnAndIdNot("9780441013593", 1L)).thenReturn(false);
        when(authorRepository.findAllById(Set.of(2L))).thenReturn(List.of(AuthorFixtures.asimov(2L)));
        when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        BookResponse updated = bookCommandService.update(1L, request);

        // Assert
        assertThat(updated.isbn()).isEqualTo("9780441013593");
        assertThat(updated.title()).isEqualTo("Dune (40th Anniversary)");
        assertThat(updated.publishedYear()).isEqualTo(2005);
        assertThat(updated.totalCopies()).isEqualTo(5);
        assertThat(updated.availableCopies()).isEqualTo(5);
        assertThat(updated.createdAt()).isEqualTo(BookFixtures.CREATED_AT);
        assertThat(updated.authors()).containsExactly(AuthorFixtures.asimovResponse(2L));
    }

    @Test
    void updateThrowsWhenAnAuthorDoesNotExist() {
        // Arrange
        when(bookRepository.findById(1L)).thenReturn(Optional.of(BookFixtures.dune(1L)));
        when(bookRepository.existsByIsbnAndIdNot(BookFixtures.DUNE_ISBN, 1L)).thenReturn(false);
        when(authorRepository.findAllById(Set.of(1L))).thenReturn(List.of());

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.update(1L, BookFixtures.duneRequest()))
                .isInstanceOf(AuthorNotFoundException.class)
                .hasMessage("Author with id 1 was not found");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    void updateThrowsWhenBookDoesNotExist() {
        // Arrange
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.update(99L, BookFixtures.duneRequest()))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessage("Book with id 99 was not found");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    void updateThrowsWhenIsbnBelongsToAnotherBook() {
        // Arrange
        when(bookRepository.findById(2L)).thenReturn(Optional.of(BookFixtures.foundation(2L)));
        when(bookRepository.existsByIsbnAndIdNot(BookFixtures.DUNE_ISBN, 2L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.update(2L, BookFixtures.duneRequest()))
                .isInstanceOf(BookAlreadyExistsException.class)
                .hasMessage("Book with ISBN '9780441172719' already exists");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    void deleteRemovesExistingBook() {
        // Arrange
        Book book = BookFixtures.dune(1L);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        // Act
        bookCommandService.delete(1L);

        // Assert
        verify(bookRepository).delete(book);
    }

    @Test
    void deleteThrowsWhenBookDoesNotExist() {
        // Arrange
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> bookCommandService.delete(99L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessage("Book with id 99 was not found");
        verify(bookRepository, never()).delete(any(Book.class));
    }
}
