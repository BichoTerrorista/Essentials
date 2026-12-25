package essentials.config;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;

/** Gives the folders and files of the data folder their names in the language in use. */
public final class LanguageFiles {

    private static final List<String> FOLDERS = List.of("comandos/", "sistemas/", "personalizados/", "dados/");

    private LanguageFiles() {
    }

    /**
     * Moves what has the names of the other language. Call before anything is read, with the database closed.
     * One that stopped half way goes on where it was.
     *
     * @throws IllegalStateException when a file could not be moved. Going on would create a new one in its
     *                               place, as if the server had lost what was in it
     */
    public static void update(File dataFolder, Logger logger) {
        Path root = dataFolder.toPath();
        Language other = Language.current() == Language.ENGLISH ? Language.PORTUGUESE : Language.ENGLISH;
        int moved = 0;
        for (String folder : FOLDERS) {
            Path from = root.resolve(other.path(folder));
            if (!Files.isDirectory(from)) {
                continue;
            }
            for (Path file : files(from)) {
                String path = root.relativize(file).toString().replace(File.separatorChar, '/');
                String target = translate(path, folder, other);
                if (Files.exists(root.resolve(target))) {
                    logger.warn(Language.of(
                            "{} não é usado: {} já existe e é o que está em uso. Apague ou tire dali o que você não quer.",
                            "{} is not used: {} already exists and is the one in use. Delete or move away the one you do not want."),
                            path, target);
                    continue;
                }
                move(root, path, target);
                moved++;
            }
            removeEmpty(from);
        }
        if (moved > 0) {
            logger.info(Language.of("Idioma: português. {} arquivos passaram para as pastas em português.",
                    "Language: English. {} files moved to the folders in English."), moved);
        }
    }

    /** The name in use of a path of the other language; a file that is not of the plugin only changes folder. */
    private static String translate(String path, String folder, Language other) {
        String inFolder = path.substring(other.path(folder).length());
        if (inFolder.startsWith("menus/")) {
            // The menus of the admin keep their names: other menus open them by it.
            return Language.file(folder) + inFolder;
        }
        for (String known : Dictionary.FILES) {
            if (other.path(known).equals(path)) {
                return Language.file(known);
            }
        }
        return Language.file(folder) + inFolder;
    }

    /** The database goes last, after its "-wal" and "-shm", which may have changes that are not in it yet. */
    private static List<Path> files(Path folder) {
        try (Stream<Path> found = Files.walk(folder)) {
            return found.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing((Path file) -> file.toString().endsWith(".db"))
                            .thenComparing(Comparator.naturalOrder()))
                    .toList();
        } catch (IOException | UncheckedIOException exception) {
            throw new IllegalStateException(folder + ": " + exception.getMessage(), exception);
        }
    }

    private static void move(Path root, String from, String to) {
        try {
            Files.createDirectories(root.resolve(to).getParent());
            Files.move(root.resolve(from), root.resolve(to));
        } catch (IOException exception) {
            throw new IllegalStateException(Language.of(
                    "Não foi possível mover " + from + " para " + to
                            + ". Nada foi perdido: feche o que está usando o arquivo e ligue o servidor de novo.",
                    "Could not move " + from + " to " + to
                            + ". Nothing was lost: close what is using the file and start the server again."), exception);
        }
    }

    private static void removeEmpty(Path folder) {
        List<Path> folders = new ArrayList<>();
        try (Stream<Path> found = Files.walk(folder)) {
            found.filter(Files::isDirectory).forEach(folders::add);
            for (Path each : folders.reversed()) {
                try (Stream<Path> inside = Files.list(each)) {
                    if (inside.findAny().isPresent()) {
                        continue;
                    }
                }
                Files.delete(each);
            }
        } catch (IOException | UncheckedIOException exception) {
            // An empty folder left behind does no harm.
            return;
        }
    }
}
