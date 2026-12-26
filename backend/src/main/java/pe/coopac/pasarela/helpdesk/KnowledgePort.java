package pe.coopac.pasarela.helpdesk;

import java.time.LocalDate;
import java.util.List;

/** Runbooks y procedimientos de TI. */
public interface KnowledgePort {

    List<Article> search(String query, int limit);

    record Article(String code, String title, String category, String content, LocalDate updatedOn) {}
}
