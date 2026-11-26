package cn.starrecipe.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextsTest {
    @Test
    void nestedPlaceholderAndExplicitItalicAreNormalizedAtItemRenderer() {
        Component dynamic = Component.text("动态", TextColor.color(0x77D9C9)).decorate(TextDecoration.ITALIC)
                .append(Component.text("子组件").decorate(TextDecoration.ITALIC));
        Component result = Texts.itemText(Texts.render("<#A9BADA>材料 <value>",
                Placeholder.component("value", dynamic)));
        assertNonItalic(result);
    }

    @Test
    void actualResourceTemplatesRenderAndExportTraceableComponents() throws Exception {
        JsonArray samples = new JsonArray();
        try (var paths = Files.walk(Path.of("src/main/resources"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".yml")).toList()) {
                String relative = path.toString().replace('\\', '/');
                if (!relative.contains("/gui/") && !relative.contains("/lang/")
                        && !relative.endsWith("workbench-skin.yml")) continue;
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(path.toFile());
                collect(yaml, relative, "", samples);
            }
        }
        assertTrue(samples.size() > 30);
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/render-components.json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(samples), StandardCharsets.UTF_8);
    }

    private void collect(Object value, String path, String field, JsonArray samples) throws Exception {
        if (value instanceof ConfigurationSection section) {
            for (var entry : section.getValues(false).entrySet()) {
                collect(entry.getValue(), path, field.isEmpty() ? entry.getKey() : field + "." + entry.getKey(), samples);
            }
        } else if (value instanceof List<?> list) {
            for (int index = 0; index < list.size(); index++) collect(list.get(index), path, field + "." + index, samples);
        } else if (value instanceof String text && (path.contains("/lang/")
                || field.equals("title") || field.endsWith("-title") || field.endsWith(".name") || field.contains(".lore."))) {
            List<String> placeholders = List.of("state", "type", "category", "recipe", "page", "pages", "player", "amount", "title", "ticks", "experience", "pattern");
            TagResolver[] tags = placeholders.stream().map(name ->
                    Placeholder.component(name, Texts.render("<#77D9C9>样例"))).toArray(TagResolver[]::new);
            Component component = Texts.render(text, tags);
            if (field.endsWith(".name") || field.contains(".lore.")
                    || field.startsWith("blueprint-")) component = Texts.itemText(component);
            if (field.endsWith(".name") || field.contains(".lore.")) assertNonItalic(component);
            JsonObject sample = new JsonObject();
            sample.addProperty("path", path);
            sample.addProperty("field", field);
            sample.addProperty("text_hash", HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))));
            sample.addProperty("runtime", "StarRecipe Texts.render/Texts.itemText on Java " + Runtime.version());
            sample.addProperty("source", "plugin_test");
            sample.add("component", GsonComponentSerializer.gson().serializeToTree(component));
            JsonArray names = new JsonArray();
            placeholders.forEach(names::add);
            sample.add("placeholders", names);
            samples.add(sample);
        }
    }

    private static void assertNonItalic(Component component) {
        assertEquals(TextDecoration.State.FALSE, component.decoration(TextDecoration.ITALIC));
        component.children().forEach(TextsTest::assertNonItalic);
    }
}
