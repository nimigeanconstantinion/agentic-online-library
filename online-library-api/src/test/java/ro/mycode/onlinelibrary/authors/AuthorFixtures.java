package ro.mycode.onlinelibrary.authors;

import ro.mycode.onlinelibrary.authors.dto.AuthorRequest;
import ro.mycode.onlinelibrary.authors.dto.AuthorResponse;
import ro.mycode.onlinelibrary.authors.model.Author;

public final class AuthorFixtures {

    private AuthorFixtures() {
    }

    public static AuthorRequest herbertRequest() {
        return new AuthorRequest("Frank Herbert");
    }

    public static Author herbert(Long id) {
        return Author.builder().id(id).fullName("Frank Herbert").build();
    }

    public static Author asimov(Long id) {
        return Author.builder().id(id).fullName("Isaac Asimov").build();
    }

    public static AuthorResponse herbertResponse(Long id) {
        return new AuthorResponse(id, "Frank Herbert");
    }

    public static AuthorResponse asimovResponse(Long id) {
        return new AuthorResponse(id, "Isaac Asimov");
    }
}
