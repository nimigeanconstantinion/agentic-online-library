package ro.mycode.onlinelibrary.authors.exceptions;

import ro.mycode.onlinelibrary.system.exceptions.ConflictException;

public class AuthorInUseException extends ConflictException {

    public AuthorInUseException(Long id) {
        super("Author with id " + id + " has books and cannot be deleted");
    }
}
