package essentials.config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;

/**
 * Where the files are in the data folder: "sistemas" has what is set up, "personalizados" what the admin
 * makes and "dados" what the plugin saves by itself. Earlier versions had all of them side by side.
 */
public final class FileLayout {

    /** Portuguese path of the SQLite database; SQLite keeps a "-wal" and a "-shm" file beside it. */
    public static final String DATABASE = "dados/database.db";
    public static final String LOCATIONS = "dados/locations.yml";

    private static final String OLD_DATABASE = "database.db";
    /** Earlier name to the one it has now. */
    private static final Map<String, String> MOVED = new LinkedHashMap<>();

    static {
        MOVED.put("anuncios.yml", "sistemas/anuncios.yml");
        MOVED.put("scoreboard.yml", "sistemas/scoreboard.yml");
        MOVED.put("spawner.yml", "sistemas/spawner.yml");
        MOVED.put("stack.yml", "sistemas/stack.yml");
        MOVED.put("tab.yml", "sistemas/tab.yml");
        MOVED.put("custom-commands.yml", "personalizados/comandos.yml");
        MOVED.put("custom-placeholders.yml", "personalizados/placeholders.yml");
        MOVED.put("custom_menus", "personalizados/menus");
        MOVED.put("locations.yml", LOCATIONS);
    }

    private FileLayout() {
    }

    /**
     * Moves the files of an earlier version to their folders. Call before anything is read, with the
     * database closed. One that stopped half way goes on where it was.
     *
     * @throws IllegalStateException when a file could not be moved. Going on would create a new one in
     *                               its place, as if the server had lost what was in it
     */
    public static void update(File dataFolder, Logger logger) {
        Path root = dataFolder.toPath();
        List<String> done = new ArrayList<>();
        MOVED.forEach((from, to) -> {
            if (!Files.exists(root.resolve(from))) {
                return;
            }
            if (Files.exists(root.resolve(to))) {
                unused(logger, from, to);
                return;
            }
            move(root, from, to);
            done.add(from + " -> " + to);
        });
        if (Files.exists(root.resolve(OLD_DATABASE))) {
            if (Files.exists(root.resolve(DATABASE))) {
                unused(logger, OLD_DATABASE, DATABASE);
            } else {
                // The database goes last: until it is there, the next start knows that this is not finished.
                // The "-wal" may have changes that are not in the database yet.
                for (String part : List.of("-wal", "-shm", "")) {
                    if (Files.exists(root.resolve(OLD_DATABASE + part))) {
                        move(root, OLD_DATABASE + part, DATABASE + part);
                    }
                }
                done.add(OLD_DATABASE + " -> " + DATABASE);
            }
        }
        if (!done.isEmpty()) {
            logger.info(Language.of(
                    "Os arquivos foram organizados em pastas, sem mudar nada dentro deles: {}",
                    "The files were organized in folders, with nothing in them changed: {}"), String.join(", ", done));
        }
    }

    private static void unused(Logger logger, String from, String to) {
        logger.warn(Language.of(
                "{} não é usado: {} já existe e é o que está em uso. Apague ou tire dali o que você não quer.",
                "{} is not used: {} already exists and is the one in use. Delete or move away the one you do not want."),
                from, to);
    }

    private static void move(Path root, String from, String to) {
        Path target = root.resolve(to);
        try {
            Files.createDirectories(target.getParent());
            Files.move(root.resolve(from), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new IllegalStateException(Language.of(
                    "Não foi possível mover " + from + " para " + to
                            + ". Nada foi perdido: feche o que está usando o arquivo e ligue o servidor de novo.",
                    "Could not move " + from + " to " + to
                            + ". Nothing was lost: close what is using the file and start the server again."), exception);
        }
    }
}
