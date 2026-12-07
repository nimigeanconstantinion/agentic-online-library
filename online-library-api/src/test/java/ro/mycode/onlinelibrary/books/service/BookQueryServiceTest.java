package ro.mycode.onlinelibrary.books.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlinelibrary.books.BookFixtures;
import ro.mycode.onlinelibrary.books.dto.BookResponse;
import ro.mycode.onlinelibrary.books.dto.BookSearchRequest;
import ro.mycode.onlinelibrary.books.exceptions.BookNotFoundException;
import ro.mycode.onlinelibrary.books.model.Book;
import ro.mycode.onlinelibrary.books.repository.BookRepository;
import ro.mycode.onlinelibrary.system.PageResponse;

@ExtendWith(MockitoExtension.class)
class BookQueryServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private BookQueryServiceImpl bookQueryService;

    @Test
    void searchMapsPageToPageResponse() {
        // Arrange
        PageImpl<Book> page = new PageImpl<>(
                List.of(BookFixtures.dune(1L), BookFixtures.foundation(2L)), PageRequest.of(1, 2), 5);
        when(bookRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        // Act
        PageResponse<BookResponse> response = bookQueryService.search(
                new BookSearchRequest(null, null, 1, 2, null, null));

        // Assert
        assertThat(response.content()).extracting(BookResponse::title).containsExactly("Dune", "Foundation");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    void searchSortsByRequestedFieldThenByIdAscending() {
        // Arrange
        when(bookRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // Act
        bookQueryService.search(new BookSearchRequest(1L, "du", 2, 5, "publishedYear", "desc"));

        // Assert
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(bookRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort().getOrderFor("publishedYear").getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void searchDefaultsToFirstPageOfTwelveSortedByTitleAscending() {
        // Arrange
        when(bookRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // Act
        bookQueryService.search(new BookSearchRequest(null, null, null, null, null, null));

        // Assert
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(bookRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(12);
        assertThat(pageable.getValue().getSort().getOrderFor("title").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void findByIdReturnsBookWithAuthorsAndAvailableCopiesEqualToTotalCopies() {
        // Arrange
        when(bookRepository.findById(1L)).thenReturn(Optional.of(BookFixtures.dune(1L)));

        // Act
        BookResponse book = bookQueryService.findById(1L);

        // Assert
        assertThat(book).isEqualTo(BookFixtures.duneResponse(1L));
    }

    @Test
    void findByIdThrowsWhenBookDoesNotExist() {
        // Arrange
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> bookQueryService.findById(99L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessage("Book with id 99 was not found");
    }
}
