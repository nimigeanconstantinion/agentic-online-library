package ro.mycode.onlinelibrary.authors.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlinelibrary.authors.AuthorFixtures;
import ro.mycode.onlinelibrary.authors.dto.AuthorRequest;
import ro.mycode.onlinelibrary.authors.dto.AuthorResponse;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorAlreadyExistsException;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorInUseException;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorNotFoundException;
import ro.mycode.onlinelibrary.authors.model.Author;
import ro.mycode.onlinelibrary.authors.repository.AuthorRepository;
import ro.mycode.onlinelibrary.books.repository.BookRepository;

@ExtendWith(MockitoExtension.class)
class AuthorCommandServiceTest {

    @Mock
    private AuthorRepository authorRepository;

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private AuthorCommandServiceImpl authorCommandService;

    @Test
    void createSavesAuthor() {
        // Arrange
        when(authorRepository.existsByFullName("Frank Herbert")).thenReturn(false);
        when(authorRepository.save(any(Author.class))).thenReturn(AuthorFixtures.herbert(1L));

        // Act
        AuthorResponse created = authorCommandService.create(AuthorFixtures.herbertRequest());

        // Assert
        assertThat(created).isEqualTo(AuthorFixtures.herbertResponse(1L));
    }

    @Test
    void createThrowsWhenNameIsTaken() {
        // Arrange
        when(authorRepository.existsByFullName("Frank Herbert")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> authorCommandService.create(AuthorFixtures.herbertRequest()))
                .isInstanceOf(AuthorAlreadyExistsException.class)
                .hasMessage("Author with name 'Frank Herbert' already exists");
        verify(authorRepository, never()).save(any(Author.class));
    }

    @Test
    void updateCopiesNameOntoExistingAuthor() {
        // Arrange
        when(authorRepository.findById(1L)).thenReturn(Optional.of(AuthorFixtures.herbert(1L)));
        when(authorRepository.existsByFullNameAndIdNot("Franklin Herbert", 1L)).thenReturn(false);
        when(authorRepository.save(any(Author.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        AuthorResponse updated = authorCommandService.update(1L, new AuthorRequest("Franklin Herbert"));

        // Assert
        assertThat(updated).isEqualTo(new AuthorResponse(1L, "Franklin Herbert"));
    }

    @Test
    void updateThrowsWhenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> authorCommandService.update(99L, AuthorFixtures.herbertRequest()))
                .isInstanceOf(AuthorNotFoundException.class)
                .hasMessage("Author with id 99 was not found");
        verify(authorRepository, never()).save(any(Author.class));
    }

    @Test
    void updateThrowsWhenNameBelongsToAnotherAuthor() {
        // Arrange
        when(authorRepository.findById(2L)).thenReturn(Optional.of(AuthorFixtures.asimov(2L)));
        when(authorRepository.existsByFullNameAndIdNot("Frank Herbert", 2L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> authorCommandService.update(2L, AuthorFixtures.herbertRequest()))
                .isInstanceOf(AuthorAlreadyExistsException.class)
                .hasMessage("Author with name 'Frank Herbert' already exists");
        verify(authorRepository, never()).save(any(Author.class));
    }

    @Test
    void deleteRemovesAuthorWithoutBooks() {
        // Arrange
        Author author = AuthorFixtures.herbert(1L);
        when(authorRepository.findById(1L)).thenReturn(Optional.of(author));
        when(bookRepository.existsByAuthorsId(1L)).thenReturn(false);

        // Act
        authorCommandService.delete(1L);

        // Assert
        verify(authorRepository).delete(author);
    }

    @Test
    void deleteThrowsWhenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> authorCommandService.delete(99L))
                .isInstanceOf(AuthorNotFoundException.class)
                .hasMessage("Author with id 99 was not found");
        verify(authorRepository, never()).delete(any(Author.class));
    }

    @Test
    void deleteThrowsWhenAuthorHasBooks() {
        // Arrange
        when(authorRepository.findById(1L)).thenReturn(Optional.of(AuthorFixtures.herbert(1L)));
        when(bookRepository.existsByAuthorsId(1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> authorCommandService.delete(1L))
                .isInstanceOf(AuthorInUseException.class)
                .hasMessage("Author with id 1 has books and cannot be deleted");
        verify(authorRepository, never()).delete(any(Author.class));
    }
}
