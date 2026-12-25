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
                "MYSQL".equalsIgnoreCase(yaml.getString("banco-tipo", "SQLITE").trim()),
                yaml.getString("banco-mysql-host", "localhost"),
                yaml.getInt("banco-mysql-porta", 3306),
                yaml.getString("banco-mysql-nome", "essentials"),
                yaml.getString("banco-mysql-usuario", "root"),
                yaml.getString("banco-mysql-senha", ""),
                yaml.getInt("banco-mysql-conexoes", 4));
    }

    public static DatabaseSettings sqlite() {
        return new DatabaseSettings(false, "localhost", 3306, "essentials", "root", "", 1);
    }
}