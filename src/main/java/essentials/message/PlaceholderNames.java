package essentials.message;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * A placeholder of the plugin has a name in Portuguese and one in English, and both work in the two
 * languages: a text that the server wrote never stops working when the language changes.
 */
public final class PlaceholderNames {

    private static final Map<String, List<String>> OTHERS = new HashMap<>();

    static {
        same("jogador", "player");
        same("jogadores", "players");
        same("mundo", "world");
        same("modo", "mode");
        same("nivel", "level");
        same("quantidade", "quantia", "amount");
        same("nome", "name");
        same("comando", "command");
        same("tempo", "time");
        same("segundos", "seconds");
        same("limite", "limit");
        same("maximo", "maximum");
        same("linha", "line");
        same("valor", "value");
        same("tipo", "type");
        same("tamanho", "size");
        same("acao", "action");
        same("destino", "target");
        same("grupo", "group");
        same("outros", "others");
        same("efeito", "effect");
        same("encantamento", "enchantment");
        same("encantamentos", "enchantments");
        same("morreu", "victim");
        same("matou", "killer");
        same("andar", "floor");
        same("visibilidade", "visibility");
        same("pagina", "page");
        same("paginas", "pages");
        same("inicio", "start");
        same("fim", "end");
        same("anterior", "previous");
        same("proxima", "next");
        same("aceitar", "accept");
        same("negar", "deny");
        same("exemplos", "examples");
        same("servidor", "server");
    }

    private PlaceholderNames() {
    }

    private static void same(String... names) {
        List<String> all = List.of(names);
        all.forEach(name -> OTHERS.put(name, all));
    }

    /** Fills in a placeholder of a text that is not a message, under any of its names. */
    public static String replace(String text, String name, String value) {
        if (text.indexOf('{') < 0) {
            return text;
        }
        String result = text;
        for (String each : OTHERS.getOrDefault(name, List.of(name))) {
            result = result.replace("{" + each + "}", value);
        }
        return result;
    }

    /** Whether a text already in MiniMessage has the placeholder, under any of its names. */
    public static boolean in(String template, String name) {
        return OTHERS.getOrDefault(name, List.of(name)).stream().anyMatch(each -> template.contains("<" + each + ">"));
    }

    /** @return the same tags, each one also under its other names */
    static TagResolver all(TagResolver tags) {
        return new TagResolver() {
            @Override
            public Tag resolve(String name, ArgumentQueue arguments, Context context) throws ParsingException {
                String known = known(name);
                return known == null ? null : tags.resolve(known, arguments, context);
            }

            @Override
            public boolean has(String name) {
                return known(name) != null;
            }

            private String known(String name) {
                if (tags.has(name)) {
                    return name;
                }
                for (String other : OTHERS.getOrDefault(name, List.of())) {
                    if (tags.has(other)) {
                        return other;
                    }
                }
                return null;
            }
        };
    }
}
