package essentials.warp;

import essentials.config.CommentedFile;
import essentials.config.Language;
import essentials.storage.BackgroundWriter;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** The warps, one file each in the "warps" folder, kept in memory. Names ignore case. */
public final class WarpService {

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final JavaPlugin plugin;
    private final BackgroundWriter writer;
    /** Warps whose file is still being deleted in the background: their name may already be used again. */
    private final Set<String> deleting = ConcurrentHashMap.newKeySet();
    private final File folder;
    private final CommentedFile model;
    private final Map<String, Warp> warps = new ConcurrentHashMap<>();
    private final Map<String, File> files = new ConcurrentHashMap<>();
    /** What /setwarp writes in a new file; {@code {warp}} in the permission is the name. */
    private volatile Warp template = new Warp("", "", "", "", "", "", "NONE", "NONE", 0);

    public WarpService(JavaPlugin plugin, BackgroundWriter writer) {
        this.writer = writer;
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "warps");
        this.model = CommentedFile.warp(plugin);
    }

    /** Writes the files of earlier versions as the new ones, in the language in use; call once on startup. */
    public void updateFiles() {
        this.model.update(this.folder, this.plugin.getSLF4JLogger());
    }

    public void template(Warp value) {
        this.template = value;
    }

    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return VALID_NAME.matcher(normalize(name)).matches();
    }

    /** Reads every file again; on startup and on reload. */
    public synchronized void load() {
        this.folder.mkdirs();
        importOldFile();
        this.warps.clear();
        this.files.clear();
        File[] found = this.folder.listFiles((dir, file) -> file.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (found == null) {
            return;
        }
        for (File file : found) {
            String name = normalize(file.getName().substring(0, file.getName().length() - 4));
            if (!validName(name)) {
                this.plugin.getSLF4JLogger().warn(
                        Language.of("warps/{} ignorado: use só letras, números, _ e - no nome.",
                    "warps/{} ignored: use only letters, numbers, _ and - in the name."), file.getName());
                continue;
            }
            try {
                this.warps.put(name, read(file, name));
                this.files.put(name, file);
            } catch (IOException | InvalidConfigurationException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível carregar warps/{}.",
                    "Could not load warps/{}."), file.getName(), exception);
            }
        }
    }

    private Warp read(File file, String name) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = this.model.read(file);
        String location = yaml.getString("local", "");
        if (coordinates(location) == null) {
            throw new InvalidConfigurationException(Language.of("local precisa ser mundo;x;y;z;yaw;pitch, está: ",
                    "location must be world;x;y;z;yaw;pitch, it is: ") + location);
        }
        return new Warp(name, yaml.getString("permissao", "").trim(), yaml.getString("chat", ""),
                yaml.getString("titulo", ""), yaml.getString("actionbar", ""), location,
                yaml.getString("som", "NONE"), yaml.getString("particula", "NONE"),
                Math.clamp(yaml.getInt("espera", 0), 0, 3600));
    }

    /** @return x, y, z, yaw and pitch of a location line, or {@code null} when it is not one */
    private static double[] coordinates(String location) {
        String[] parts = location.split(";");
        if (parts.length != 4 && parts.length != 6) {
            return null;
        }
        double[] numbers = new double[5];
        try {
            for (int part = 1; part < parts.length; part++) {
                numbers[part - 1] = Double.parseDouble(parts[part].trim());
            }
        } catch (NumberFormatException exception) {
            return null;
        }
        return numbers;
    }

    public List<String> names() {
        return this.warps.keySet().stream().sorted().toList();
    }

    public Optional<Warp> find(String name) {
        return Optional.ofNullable(this.warps.get(normalize(name)));
    }

    /** Empty when the world of the warp is not loaded. */
    public static Optional<Location> location(Warp warp) {
        double[] numbers = coordinates(warp.location());
        if (numbers == null) {
            return Optional.empty();
        }
        String world = warp.location().substring(0, warp.location().indexOf(';')).trim();
        NamespacedKey key = world.contains(":") ? NamespacedKey.fromString(world) : null;
        World loaded = key != null ? Bukkit.getWorld(key) : Bukkit.getWorld(world);
        return loaded == null ? Optional.empty() : Optional.of(new Location(
                loaded, numbers[0], numbers[1], numbers[2], (float) numbers[3], (float) numbers[4]));
    }

    /**
     * Creates the warp, or moves it keeping everything else its file says.
     *
     * @return false when a file of that name exists but could not be loaded
     */
    public synchronized boolean set(String name, Location location) {
        String key = normalize(name);
        String line = location.getWorld().getName() + ";" + location.getX() + ";" + location.getY() + ";"
                + location.getZ() + ";" + location.getYaw() + ";" + location.getPitch();
        Warp current = this.warps.get(key);
        if (current != null) {
            return save(current.at(line));
        }
        if (new File(this.folder, key + ".yml").exists() && !this.deleting.contains(key)) {
            return false;
        }
        return save(fromTemplate(key, this.template.permission().replace("{warp}", key), line));
    }

    private Warp fromTemplate(String name, String permission, String location) {
        Warp model = this.template;
        return new Warp(name, permission, model.chat(), model.title(), model.actionbar(), location,
                model.sound(), model.particle(), model.delay());
    }

    /** @return false when there was no warp with that name */
    public synchronized boolean remove(String name) {
        String key = normalize(name);
        if (this.warps.remove(key) == null) {
            return false;
        }
        File file = this.files.remove(key);
        this.deleting.add(key);
        this.writer.run(() -> {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (IOException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível apagar {}.",
                    "Could not delete {}."), file, exception);
            } finally {
                this.deleting.remove(key);
            }
        });
        return true;
    }

    private boolean save(Warp warp) {
        File file = this.files.getOrDefault(warp.name(), new File(this.folder, warp.name() + ".yml"));
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("nome", warp.name());
        values.put("permissao", warp.permission());
        values.put("chat", warp.chat());
        values.put("titulo", warp.title());
        values.put("actionbar", warp.actionbar());
        values.put("local", warp.location());
        values.put("som", warp.sound());
        values.put("particula", warp.particle());
        values.put("espera", warp.delay());
        // Written in the background, in order: the server thread does not wait for the disk.
        this.writer.run(() -> {
            try {
                this.model.write(file.toPath(), values);
            } catch (IOException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar {}.",
                    "Could not save {}."), file, exception);
            }
        });
        this.warps.put(warp.name(), warp);
        this.files.put(warp.name(), file);
        return true;
    }

    /** Splits the earlier "warps.yml" into one file each; those warps had no permission of their own. */
    private void importOldFile() {
        File old = new File(this.plugin.getDataFolder(), "warps.yml");
        if (!old.exists()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(old);
            boolean complete = true;
            for (String name : yaml.getKeys(false)) {
                ConfigurationSection point = yaml.getConfigurationSection(name);
                String key = normalize(name);
                if (point == null || !validName(key) || new File(this.folder, key + ".yml").exists()) {
                    continue;
                }
                String line = point.getString("mundo") + ";" + point.getDouble("x") + ";" + point.getDouble("y")
                        + ";" + point.getDouble("z") + ";" + point.getDouble("yaw") + ";" + point.getDouble("pitch");
                complete &= save(fromTemplate(key, "", line));
            }
            if (complete) {
                Files.move(old.toPath(), old.toPath().resolveSibling("warps.yml.importado"));
            }
        } catch (IOException | InvalidConfigurationException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível importar warps.yml.",
                    "Could not import warps.yml."), exception);
        }
    }
}
