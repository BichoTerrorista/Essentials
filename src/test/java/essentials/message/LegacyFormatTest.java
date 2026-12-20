package essentials.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class LegacyFormatTest {

    @Test
    void convertsLegacyColorCodes() {
        assertEquals("<red>texto", LegacyFormat.toMiniMessage("&ctexto"));
        assertEquals("<yellow>Modo de jogo", LegacyFormat.toMiniMessage("&eModo de jogo"));
        assertEquals("<dark_green>Moderador", LegacyFormat.toMiniMessage("&2Moderador"));
        assertEquals("<gold>x", LegacyFormat.toMiniMessage("&6x"));
        assertEquals("<white>x", LegacyFormat.toMiniMessage("&fx"));
    }

    @Test
    void convertsStyleCodes() {
        assertEquals("<bold>Titulo", LegacyFormat.toMiniMessage("&lTitulo"));
        assertEquals("<italic>it", LegacyFormat.toMiniMessage("&oit"));
        assertEquals("<underlined>u", LegacyFormat.toMiniMessage("&nu"));
        assertEquals("<reset>fim", LegacyFormat.toMiniMessage("&rfim"));
    }

    @Test
    void acceptsUppercaseCodes() {
        assertEquals("<red>texto", LegacyFormat.toMiniMessage("&Ctexto"));
        assertEquals("<bold>texto", LegacyFormat.toMiniMessage("&Ltexto"));
    }

    @Test
    void convertsHexColors() {
        assertEquals("<#FFAA00>texto", LegacyFormat.toMiniMessage("&#FFAA00texto"));
        assertEquals("<#1a2b3c>", LegacyFormat.toMiniMessage("&#1a2b3c"));
    }

    @Test
    void convertsPlaceholders() {
        assertEquals("<yellow>Olá <player>!", LegacyFormat.toMiniMessage("&eOlá {player}!"));
        assertEquals("<player> -> <mode>", LegacyFormat.toMiniMessage("{player} -> {mode}"));
        assertEquals("<mode>", LegacyFormat.toMiniMessage("{mode}"));
    }

    @Test
    void convertsAWholeMessageInTheSkriptStyle() {
        assertEquals(
                "<red>Você precisa do cargo <dark_green>Moderador <red>ou superior para usar este comando.",
                LegacyFormat.toMiniMessage(
                        "&cVocê precisa do cargo &2Moderador &cou superior para usar este comando."));
        assertEquals(
                "<yellow>Modo de jogo alterado para <mode>.",
                LegacyFormat.toMiniMessage("&eModo de jogo alterado para {mode}."));
        assertEquals(
                "<yellow>Modo de jogo de <player> alterado para <mode>.",
                LegacyFormat.toMiniMessage("&eModo de jogo de {player} alterado para {mode}."));
    }

    @Test
    void keepsUnknownCodesPlainTextAndEmptyInput() {
        assertEquals("&ztexto", LegacyFormat.toMiniMessage("&ztexto"));
        assertEquals("texto puro", LegacyFormat.toMiniMessage("texto puro"));
        assertEquals("Tom & Jerry", LegacyFormat.toMiniMessage("Tom & Jerry"));
        assertEquals("", LegacyFormat.toMiniMessage(""));
        assertNull(LegacyFormat.toMiniMessage(null));
    }

    @Test
    void keepsMiniMessageTagsAlreadyInTheFile() {
        assertEquals("<gradient:#5EA1FF:#9B6BFF>ok</gradient>",
                LegacyFormat.toMiniMessage("<gradient:#5EA1FF:#9B6BFF>ok</gradient>"));
    }
}
