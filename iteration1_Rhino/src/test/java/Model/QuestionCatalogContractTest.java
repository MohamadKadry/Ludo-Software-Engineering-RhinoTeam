package Model;

import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;

/** The current encrypted-file question bank meets the repository contract (T85). */
class QuestionCatalogContractTest extends QuestionRepositoryContract {
    @TempDir Path dir;

    @Override protected QuestionRepository fresh() { return QuestionCatalog.restoreBuiltIn(dir.resolve("questions.dat")); }
    @Override protected QuestionRepository reopen() { return QuestionCatalog.at(dir.resolve("questions.dat")); }
}
