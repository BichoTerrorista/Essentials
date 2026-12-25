package essentials.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import essentials.config.DatabaseSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

class SafeFilesTest {

    @TempDir
    Path folder;

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private List<String> names() throws IOException {
        try (Stream<Path> files = Files.list(this.folder)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void theFileIsReplacedAndNothingIsLeftBehind() throws Exception {
        Path file = this.folder.resolve("vip.yml");
        SafeFiles.write(file, "Nome: ação longa\n");
        SafeFiles.write(file, "a: é\n");
        assertEquals("a: é\n", Files.readString(file));
        assertEquals(List.of("vip.yml"), names());
    }

    @Test
    void whatACrashLeftBesideTheFileDoesNotMatter() throws Exception {
        Path file = this.folder.resolve("vip.yml");
        Files.writeString(file, "velho");
        Files.writeString(this.folder.resolve("vip.yml.tmp"), "pela metade e bem maior que o novo");
        SafeFiles.write(file, "novo");
        assertEquals("novo", Files.readString(file));
        assertEquals(List.of("vip.yml"), names());
    }

    @Test
    void whenTheNewOneCannotBeWrittenTheEarlierStays() throws Exception {
        Path file = this.folder.resolve("vip.yml");
        Files.writeString(file, "velho");
        Files.createDirectories(this.folder.resolve("vip.yml.tmp/ocupado"));
        assertThrows(IOException.class, () -> SafeFiles.write(file, "novo"));
        assertEquals("velho", Files.readString(file));
    }

    @Test
    void sqliteWaitsForTheDiskOnEveryChange() throws Exception {
        MockBukkit.mock();
        Database database = Database.open(MockBukkit.createMockPlugin(), DatabaseSettings.sqlite());
        try {
            assertEquals("wal", pragma(database, "journal_mode"));
            assertEquals("2", pragma(database, "synchronous"), "2 is FULL");
        } finally {
            database.close();
        }
    }

    private static String pragma(Database database, String name) throws SQLException {
        return database.call(connection -> {
            try (ResultSet rows = connection.createStatement().executeQuery("PRAGMA " + name)) {
                rows.next();
                return rows.getString(1);
            }
        });
    }
}
