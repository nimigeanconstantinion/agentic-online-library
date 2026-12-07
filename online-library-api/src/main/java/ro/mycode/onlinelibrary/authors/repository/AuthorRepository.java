package ro.mycode.onlinelibrary.authors.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.mycode.onlinelibrary.authors.model.Author;

public interface AuthorRepository extends JpaRepository<Author, Long> {

    List<Author> findAllByOrderByFullNameAscIdAsc();

    boolean existsByFullName(String fullName);

    boolean existsByFullNameAndIdNot(String fullName, Long id);
}
