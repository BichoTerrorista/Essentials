package essentials.kit;

import essentials.config.CommentedFile;
import essentials.config.Language;
import essentials.storage.BackgroundWriter;
import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** The kits, one file each in the "kits" folder, kept in memory. Names ignore case. */
public final class KitService {

    /** One inventory worth of items, so a kit always fits in an empty one. */
    public static final int SIZE = 36;

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final JavaPlugin plugin;
    private final BackgroundWriter writer;
    /** Kits whose file is still being deleted in the background: their name may already be used again. */
    private final Set<String> deleting = ConcurrentHashMap.newKeySet();
    private final File folder;
    private final CommentedFile model;
    /** Where earlier versions kept the creation times, now in the "criado" key of each kit file. */
    private final File createdFile;
    private final Map<String, Kit> kits = new ConcurrentHashMap<>();
    private final Map<String, File> files = new ConcurrentHashMap<>();
    /** One editor per kit: two open menus would each hold a copy of the items. */
    private final Map<String, KitEditorHolder> editors = new ConcurrentHashMap<>();
    private volatile String permissionPattern = "essentials.kit.{kit}";

    public KitService(JavaPlugin plugin, BackgroundWriter writer) {
        this.writer = writer;
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "kits");
        this.createdFile = new File(plugin.getDataFolder(), "kits-criados.yml");
        this.model = CommentedFile.kit(plugin);
    }

    /** Writes the files of earlier versions as the new ones, in the language in use; call once on startup. */
    public void updateFiles() {
        this.model.update(this.folder, this.plugin.getSLF4JLogger());
    }

    /** Permission written in new kits and used by files that have none; {@code {kit}} is the name. */
    public void permissionPattern(String pattern) {
        this.permissionPattern = pattern;
    }

    /** Reads every file again; on startup and on reload. */
    public synchronized void load() {
        this.folder.mkdirs();
        this.kits.clear();
        this.files.clear();
        YamlConfiguration created = YamlConfiguration.loadConfiguration(this.createdFile);
        File[] found = this.folder.listFiles((dir, file) -> file.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (found == null) {
            return;
        }
        for (File file : found) {
            String name = normalize(file.getName().substring(0, file.getName().length() - 4));
            if (!validName(name)) {
                this.plugin.getSLF4JLogger().warn(
                        Language.of("kits/{} ignorado: use só letras, números, _ e - no nome.",
                    "kits/{} ignored: use only letters, numbers, _ and - in the name."), file.getName());
                continue;
            }
            try {
                Kit kit = read(file, name, created.getLong(name));
                recordCreated(file, created.getLong(name));
                this.kits.put(name, kit);
                this.files.put(name, file);
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                // Left out instead of half loaded, so that saving never drops items from the file.
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível carregar kits/{}.",
                    "Could not load kits/{}."), file.getName(), exception);
            }
        }
        dropCreatedFile(created);
    }

    /** Adds the creation time to the end of the file, leaving the rest as the admin wrote it. */
    private void recordCreated(File file, long when) throws IOException, InvalidConfigurationException {
        if (when == 0 || this.model.read(file).contains("criado")) {
            return;
        }
        String text = Files.readString(file.toPath());
        SafeFiles.write(file.toPath(), text + (text.endsWith("\n") ? "" : "\n") + this.model.option("criado") + ": " + when + "\n");
    }

    /** Removed only once every kit it mentions that still has a file was read. */
    private void dropCreatedFile(YamlConfiguration created) {
        boolean pending = created.getKeys(false).stream()
                .anyMatch(name -> !this.kits.containsKey(name) && new File(this.folder, name + ".yml").exists());
        if (!pending && this.createdFile.exists() && !this.createdFile.delete()) {
            this.plugin.getSLF4JLogger().warn(Language.of("Não foi possível apagar {}.",
                    "Could not delete {}."), this.createdFile);
        }
    }

    private Kit read(File file, String name, long created) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = this.model.read(file);
        String delayText = yaml.getString("espera", "0");
        OptionalLong delay = Durations.parse(delayText);
        if (delay.isEmpty()) {
            throw new InvalidConfigurationException(this.model.option("espera") + Language.of(" inválida: ", " is not valid: ") + delayText);
        }
        List<ItemStack> items = new ArrayList<>();
        for (String line : yaml.getStringList("itens")) {
            items.add(KitItems.decode(line));
        }
        return new Kit(name, yaml.getString("nome-exibido", name),
                yaml.getString("permissao", defaultPermission(name)).trim(),
                delay.getAsLong(), yaml.getLong("criado", created), List.copyOf(items));
    }

    private String defaultPermission(String name) {
        return this.permissionPattern.replace("{kit}", name);
    }

    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return VALID_NAME.matcher(normalize(name)).matches();
    }

    public List<String> names() {
        return this.kits.keySet().stream().sorted().toList();
    }

    public Optional<Kit> find(String name) {
        return Optional.ofNullable(this.kits.get(normalize(name)));
    }

    /** @return false when the name is taken, also by a file that could not be loaded */
    public synchronized boolean create(String name, String display, long delay) {
        String key = normalize(name);
        File file = new File(this.folder, key + ".yml");
        if (this.kits.containsKey(key) || file.exists() && !this.deleting.contains(key)) {
            return false;
        }
        this.files.put(key, file);
        update(new Kit(key, display, defaultPermission(key), delay, System.currentTimeMillis(), List.of()));
        return true;
    }

    public synchronized boolean delete(String name) {
        String key = normalize(name);
        if (this.kits.remove(key) == null) {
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

    /** Stores a new or changed kit, writing only its own file. */
    public synchronized void update(Kit kit) {
        this.kits.put(kit.name(), kit);
        File file = this.files.computeIfAbsent(kit.name(), name -> new File(this.folder, name + ".yml"));
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("nome", kit.name());
        values.put("nome-exibido", kit.display());
        values.put("permissao", kit.permission());
        values.put("espera", kit.delay());
        if (kit.created() > 0) {
            values.put("criado", kit.created());
        }
        values.put("itens", kit.items().stream().map(KitItems::encode).toList());
        save(values, file);
    }

    /** Written in the background, in order: the server thread does not wait for the disk. */
    private void save(Map<String, Object> values, File file) {
        this.writer.run(() -> {
            try {
                this.model.write(file.toPath(), values);
            } catch (IOException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar {}.",
                    "Could not save {}."), file, exception);
            }
        });
    }

    /** @return false when someone else has the menu of this kit open */
    public boolean openEditor(Player editor, Kit kit, Component title, Runnable saved, Runnable deleted) {
        KitEditorHolder current = this.editors.get(kit.name());
        if (current != null) {
            if (!current.editor().equals(editor)) {
                return false;
            }
            // Saves what the open menu has before showing a new one.
            closeEditor(current);
        }
        KitEditorHolder holder = new KitEditorHolder(
                editor, this.kits.getOrDefault(kit.name(), kit), title, saved, deleted);
        editor.openInventory(holder.getInventory());
        this.editors.put(kit.name(), holder);
        return true;
    }

    /** Saves what is in an editing menu; if the kit is gone, the items go back to the editor. */
    public void closeEditor(KitEditorHolder holder) {
        if (!this.editors.remove(holder.kit().name(), holder)) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : holder.getInventory().getContents()) {
            if (item != null && !item.isEmpty()) {
                items.add(item.clone());
            }
        }
        Kit now = this.kits.get(holder.kit().name());
        if (now != null && now.created() == holder.kit().created()) {
            update(now.withItems(List.copyOf(items)));
            holder.saved();
            return;
        }
        Player editor = holder.editor();
        items.forEach(item -> editor.getInventory().addItem(item).values()
                .forEach(rest -> editor.getWorld().dropItem(editor.getLocation(), rest)));
        holder.deleted();
    }

    /** On shutdown no close event reaches the plugin anymore. */
    public void closeEditors() {
        new ArrayList<>(this.editors.values()).forEach(this::closeEditor);
    }
}
