package essentials.config;

import org.bukkit.configuration.file.YamlConfiguration;

/** Where the plugin keeps its data: a SQLite file (default) or a MySQL/MariaDB server. */
public record DatabaseSettings(
        boolean mysql,
        String host,
        int port,
        String name,
        String user,
        String password,
        int poolSize
) {

    public static DatabaseSettings from(YamlConfiguration yaml) {
        return new DatabaseSettings(
                "MYSQL".equalsIgnoreCase(yaml.getString("Banco tipo", "SQLITE").trim()),
                yaml.getString("Banco mysql host", "localhost"),
                yaml.getInt("Banco mysql porta", 3306),
                yaml.getString("Banco mysql nome", "essentials"),
                yaml.getString("Banco mysql usuario", "root"),
                yaml.getString("Banco mysql senha", ""),
                yaml.getInt("Banco mysql conexoes", 4));
    }

    public static DatabaseSettings sqlite() {
        return new DatabaseSettings(false, "localhost", 3306, "essentials", "root", "", 1);
    }
}