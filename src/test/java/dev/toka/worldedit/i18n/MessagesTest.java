package dev.toka.worldedit.i18n;

import cn.nukkit.utils.Config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class MessagesTest {
    @TempDir Path dir;
    @Test void traditionalChineseAndOnePassReplacement() {
        Messages.configure(dir, "zh-TW", message -> fail(message));
        assertEquals("已複製 12 個方塊至剪貼簿", Messages.text("clipboard.copied", 12));
        assertEquals("用法：${1}\\$", Messages.text("command.usage", "${1}\\$", "should not substitute"));
        assertEquals("missing.key", Messages.text("missing.key"));
    }
    @Test void externalOverridesAndEnglishFallbackForCustomLocales() throws Exception {
        Files.createDirectories(dir.resolve("lang"));
        Files.writeString(dir.resolve("lang/fr_FR.yml"), "command.usage: 'Test ${0}'\n");
        Messages.configure(dir, "fr_FR", message -> fail(message));
        assertEquals("Test OK", Messages.text("command.usage", "OK"));
        assertEquals("Nothing to undo.", Messages.text("undo.empty"));
        assertTrue(Files.exists(dir.resolve("lang/default/zh_TW.yml")));
        assertFalse(Files.exists(dir.resolve("lang/zh_TW.yml")));
    }
    @Test void ownerFileChangesOnlyItsEntriesAndReferenceIsRewritten() throws Exception {
        Files.createDirectories(dir.resolve("lang/default"));
        Files.writeString(dir.resolve("lang/default/zh_TW.yml"), "undo.empty: 'stale'\n");
        Files.writeString(dir.resolve("lang/zh_TW.yml"), "command.usage: '自訂 ${0}'\n");
        Messages.configure(dir, "zh_TW", message -> fail(message));
        assertEquals("自訂 OK", Messages.text("command.usage", "OK"));
        assertEquals("已複製 3 個方塊至剪貼簿", Messages.text("clipboard.copied", 3));
        assertNotEquals("stale", Messages.text("undo.empty"));
        assertTrue(Files.readString(dir.resolve("lang/default/zh_TW.yml")).startsWith("# Reference only"));
    }
    @Test void bundledCataloguesHaveSameKeysAndPlaceholders() {
        Config en = load("en_US"), zh = load("zh_TW");
        assertFalse(en.getAll().isEmpty());
        assertEquals(en.getAll().keySet(), zh.getAll().keySet());
        for (Map.Entry<String, Object> entry : en.getAll().entrySet()) {
            assertEquals(arguments(entry.getValue().toString()), arguments(zh.getString(entry.getKey())), entry.getKey());
        }
    }
    private static Set<String> arguments(String text) {
        Set<String> result = new TreeSet<>();
        var matcher = Pattern.compile("\\$\\{\\d+}").matcher(text);
        while (matcher.find()) result.add(matcher.group());
        return result;
    }
    private static Config load(String locale) {
        Config config = new Config(Config.YAML);
        assertTrue(config.load(Messages.class.getResourceAsStream("/lang/" + locale + ".yml")));
        return config;
    }

    @org.junit.jupiter.api.Test void autoLanguageFollowsTheCore() {
        org.junit.jupiter.api.Assertions.assertEquals("zh_TW", Messages.locale("auto", "cht"));
        org.junit.jupiter.api.Assertions.assertEquals("en_US", Messages.locale(null, "ukr"));
        org.junit.jupiter.api.Assertions.assertEquals("en_US", Messages.locale("en_US", "cht"));
    }

    @Test void chatLinesCarryAPrefixTheOwnerCanChange() throws Exception {
        Messages.configure(dir, "zh_TW", message -> fail(message));
        assertEquals("§7[世界編輯]§r " + Messages.text("undo.empty"), Messages.chat("undo.empty"));
        Files.writeString(dir.resolve("lang/zh_TW.yml"), "prefix: ''");
        Messages.configure(dir, "zh_TW", message -> fail(message));
        assertEquals(Messages.text("undo.empty"), Messages.chat("undo.empty"));
    }
}
