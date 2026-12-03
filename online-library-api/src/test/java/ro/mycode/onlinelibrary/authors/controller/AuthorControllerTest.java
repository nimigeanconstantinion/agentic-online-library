package ro.mycode.onlinelibrary.authors.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlinelibrary.authors.AuthorFixtures;
import ro.mycode.onlinelibrary.authors.dto.AuthorRequest;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorAlreadyExistsException;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorInUseException;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorNotFoundException;
import ro.mycode.onlinelibrary.authors.service.AuthorCommandService;
import ro.mycode.onlinelibrary.authors.service.AuthorQueryService;

@WebMvcTest(AuthorController.class)
class AuthorControllerTest {

    private static final String HERBERT_JSON = """
            {"fullName": "Frank Herbert"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthorQueryService authorQueryService;

    @MockitoBean
    private AuthorCommandService authorCommandService;

    @Test
    void findAllReturns200WithAuthors() throws Exception {
        // Arrange
        when(authorQueryService.findAll())
                .thenReturn(List.of(AuthorFixtures.herbertResponse(1L), AuthorFixtures.asimovResponse(2L)));

        // Act + Assert
        mockMvc.perform(get("/api/authors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Frank Herbert"))
                .andExpect(jsonPath("$[1].fullName").value("Isaac Asimov"));
    }

    @Test
    void findByIdReturns200WhenAuthorExists() throws Exception {
        // Arrange
        when(authorQueryService.findById(1L)).thenReturn(AuthorFixtures.herbertResponse(1L));

        // Act + Assert
        mockMvc.perform(get("/api/authors/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Frank Herbert"));
    }

    @Test
    void findByIdReturns404WhenAuthorDoesNotExist() throws Exception {
        // Arrange
        when(authorQueryService.findById(99L)).thenThrow(new AuthorNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(get("/api/authors/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 99 was not found"));
    }

    @Test
    void findByIdReturns400WhenIdIsNotANumber() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/authors/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(authorCommandService.create(AuthorFixtures.herbertRequest()))
                .thenReturn(AuthorFixtures.herbertResponse(1L));

        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/authors/1"))
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createReturns409WhenNameIsTaken() throws Exception {
        // Arrange
        when(authorCommandService.create(any(AuthorRequest.class)))
                .thenThrow(new AuthorAlreadyExistsException("Frank Herbert"));

        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Author with name 'Frank Herbert' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"fullName": ""}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.fullName").exists());
        verifyNoInteractions(authorCommandService);
    }

    @Test
    void createReturns400WhenNameIsLongerThan120Characters() throws Exception {
        // Arrange
        String tooLongJson = "{\"fullName\": \"" + "a".repeat(121) + "\"}";

        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(tooLongJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists());
        verifyNoInteractions(authorCommandService);
    }

    @Test
    void updateReturns200WithUpdatedAuthor() throws Exception {
        // Arrange
        when(authorCommandService.update(eq(1L), any(AuthorRequest.class)))
                .thenReturn(AuthorFixtures.herbertResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/authors/1").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Frank Herbert"));
    }

    @Test
    void updateReturns404WhenAuthorDoesNotExist() throws Exception {
        // Arrange
        when(authorCommandService.update(eq(99L), any(AuthorRequest.class)))
                .thenThrow(new AuthorNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(put("/api/authors/99").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 99 was not found"));
    }

    @Test
    void updateReturns409WhenNameBelongsToAnotherAuthor() throws Exception {
        // Arrange
        when(authorCommandService.update(eq(2L), any(AuthorRequest.class)))
                .thenThrow(new AuthorAlreadyExistsException("Frank Herbert"));

        // Act + Assert
        mockMvc.perform(put("/api/authors/2").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Author with name 'Frank Herbert' already exists"));
    }

    @Test
    void updateReturns400WhenRequestIsInvalid() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/authors/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists());
        verifyNoInteractions(authorCommandService);
    }

    @Test
    void deleteReturns204() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/authors/1"))
                .andExpect(status().isNoContent());
        verify(authorCommandService).delete(1L);
    }

    @Test
    void deleteReturns404WhenAuthorDoesNotExist() throws Exception {
        // Arrange
        doThrow(new AuthorNotFoundException(99L)).when(authorCommandService).delete(99L);

        // Act + Assert
        mockMvc.perform(delete("/api/authors/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 99 was not found"));
    }

    @Test
    void deleteReturns409WhenAuthorHasBooks() throws Exception {
        // Arrange
        doThrow(new AuthorInUseException(1L)).when(authorCommandService).delete(1L);

        // Act + Assert
        mockMvc.perform(delete("/api/authors/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Author with id 1 has books and cannot be deleted"));
    }
}
