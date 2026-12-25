package essentials.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

class FileLayoutTest {

    @TempDir
    Path folder;

    private void write(String name, String text) throws IOException {
        Path file = this.folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private void update() {
        FileLayout.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
    }

    private Map<String, String> files() throws IOException {
        Map<String, String> all = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(this.folder)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                all.put(this.folder.relativize(file).toString().replace('\\', '/'), Files.readString(file));
            }
        }
        return all;
    }

    @Test
    void everyFileGoesToItsFolderAsItWas() throws Exception {
        for (String name : List.of("config.yml", "comandos/fly.yml", "kits/vip.yml", "warps/loja.yml", "anuncios.yml",
                "scoreboard.yml", "spawner.yml", "stack.yml", "tab.yml", "custom-commands.yml",
                "custom-placeholders.yml", "custom_menus/MenuCash.yml", "locations.yml", "database.db",
                "database.db-wal", "database.db-shm")) {
            write(name, "de " + name);
        }
        update();
        Map<String, String> expected = new TreeMap<>(Map.of(
                "config.yml", "de config.yml", "comandos/fly.yml", "de comandos/fly.yml",
                "kits/vip.yml", "de kits/vip.yml", "warps/loja.yml", "de warps/loja.yml",
                "personalizados/comandos.yml", "de custom-commands.yml",
                "personalizados/placeholders.yml", "de custom-placeholders.yml",
                "personalizados/menus/MenuCash.yml", "de custom_menus/MenuCash.yml",
                "dados/locations.yml", "de locations.yml"));
        for (String name : List.of("anuncios", "scoreboard", "spawner", "stack", "tab")) {
            expected.put("sistemas/" + name + ".yml", "de " + name + ".yml");
        }
        for (String part : List.of("", "-wal", "-shm")) {
            expected.put("dados/database.db" + part, "de database.db" + part);
        }
        assertEquals(expected, files());
        assertFalse(Files.exists(this.folder.resolve("custom_menus")));
        update();
        assertEquals(expected, files(), "a second start changes nothing");
    }

    @Test
    void whatIsAlreadyInTheNewPlaceIsNeverReplaced() throws Exception {
        write("tab.yml", "velho");
        write("sistemas/tab.yml", "novo");
        write("database.db", "velho");
        write("database.db-wal", "velho");
        write("dados/database.db", "novo");
        Map<String, String> before = files();
        update();
        assertEquals(before, files());
    }

    @Test
    void anUpdateThatStoppedHalfWayGoesOn() throws Exception {
        write("database.db", "banco");
        write("dados/database.db-wal", "mudancas");
        update();
        assertEquals(Map.of("dados/database.db", "banco", "dados/database.db-wal", "mudancas"), files());
    }

    @Test
    void aFileThatCannotMoveStopsThePlugin() throws Exception {
        write("tab.yml", "meu");
        write("sistemas", "um arquivo no lugar da pasta");
        assertThrows(IllegalStateException.class, this::update);
        assertEquals("meu", files().get("tab.yml"));
    }

    /** As after a crash: what was saved last is only in the "-wal". */
    @Test
    void homesThatWereOnlyInTheJournalComeAlong() throws Exception {
        Path running = Files.createDirectory(this.folder.resolve("ligado")).resolve("database.db");
        try (Connection database = DriverManager.getConnection("jdbc:sqlite:" + running);
                Statement statement = database.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("CREATE TABLE homes (name TEXT)");
            statement.execute("INSERT INTO homes VALUES ('casa')");
            for (String part : List.of("", "-wal")) {
                Files.copy(Path.of(running + part), this.folder.resolve("database.db" + part));
            }
        }
        assertTrue(Files.size(this.folder.resolve("database.db-wal")) > 0);
        update();
        try (Connection database = DriverManager.getConnection(
                "jdbc:sqlite:" + this.folder.resolve(FileLayout.DATABASE));
                ResultSet rows = database.createStatement().executeQuery("SELECT name FROM homes")) {
            assertTrue(rows.next());
            assertEquals("casa", rows.getString(1));
        }
    }
}
