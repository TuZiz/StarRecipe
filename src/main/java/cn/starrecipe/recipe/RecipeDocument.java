package cn.starrecipe.recipe;

import java.io.StringReader;
import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.*;

/** Text-level edits keep unrelated recipes, comments and unknown fields verbatim. Worker only. */
final class RecipeDocument {
    private RecipeDocument() {}
    static YamlConfiguration parse(String text, String file) throws Exception {
        try {
            var options = new org.yaml.snakeyaml.LoaderOptions();options.setAllowDuplicateKeys(false);
            new Yaml(new org.yaml.snakeyaml.constructor.SafeConstructor(options)).load(text);
            var yaml = new YamlConfiguration();yaml.loadFromString(text);
            if (!yaml.isInt("schema-version") || yaml.getInt("schema-version") != 1)
                throw new IllegalArgumentException("schema-version=" + yaml.get("schema-version"));
            return yaml;
        } catch (Exception error) { throw new java.io.IOException(file + ": " + error.getMessage(), error); }
    }
    static void write(Path file, String text) throws Exception {
        parse(text, file.toString());
        Path temp = Files.createTempFile(file.getParent(), "recipe-", ".tmp");
        try {
            Files.writeString(temp, text);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
    static String set(String text, String id, String block) {
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        if (block != null) block = block.replace("\r\n", "\n").replace("\n", nl);
        Node root = new Yaml().compose(new StringReader(text));
        if (!(root instanceof MappingNode mapping)) throw new IllegalArgumentException("Expected YAML mapping");
        for (var tuple : mapping.getValue()) {
            if (!((ScalarNode) tuple.getKeyNode()).getValue().equals("recipes")) continue;
            Node node = tuple.getValueNode();
            if (node instanceof MappingNode recipes) {
                if (recipes.getFlowStyle() != org.yaml.snakeyaml.DumperOptions.FlowStyle.BLOCK)
                    throw new IllegalArgumentException("recipes must use a block mapping before editing");
                for (var recipe : recipes.getValue()) {
                    if (!((ScalarNode) recipe.getKeyNode()).getValue().equals(id)) continue;
                    int start = lineStart(text, offset(text, recipe.getKeyNode().getStartMark().getIndex()));
                    int end = end(text, recipe.getValueNode());
                    return text.substring(0, start) + comments(text, start, end) + (block == null ? "" : block) + text.substring(end);
                }
                if (block == null) return text;
                int end = offset(text, recipes.getEndMark().getIndex());
                int at = end == text.length() ? end : lineStart(text, end);
                return text.substring(0, at) + (at > 0 && text.charAt(at - 1) != '\n' ? nl : "") + block + text.substring(at);
            }
            if (block == null) return text;
            if (!(node instanceof ScalarNode scalar) || !scalar.getValue().isEmpty())
                throw new IllegalArgumentException("recipes must be a block mapping");
            int at = lineEnd(text, offset(text, tuple.getKeyNode().getStartMark().getIndex()));
            return text.substring(0, at) + (at > 0 && text.charAt(at - 1) != '\n' ? nl : "") + block + text.substring(at);
        }
        return block == null ? text : text.stripTrailing() + nl + nl + "recipes:" + nl + block;
    }
    private static int offset(String text, int index) { return text.offsetByCodePoints(0, index); }
    static String removeRoot(String text, String key) {
        Node root = new Yaml().compose(new StringReader(text));
        if (!(root instanceof MappingNode mapping)) throw new IllegalArgumentException("Expected YAML mapping");
        for (var tuple : mapping.getValue()) {
            if (!((ScalarNode) tuple.getKeyNode()).getValue().equals(key)) continue;
            int start = lineStart(text, offset(text, tuple.getKeyNode().getStartMark().getIndex()));
            int end = end(text, tuple.getValueNode());
            return text.substring(0, start) + comments(text, start, end) + text.substring(end);
        }
        return text;
    }
    private static int lineStart(String text, int index) { return text.lastIndexOf('\n', Math.max(0, index - 1)) + 1; }
    private static int end(String text, Node node) {
        int index = offset(text, node.getEndMark().getIndex());
        return node instanceof CollectionNode<?> collection && collection.getFlowStyle() == org.yaml.snakeyaml.DumperOptions.FlowStyle.BLOCK
                && index < text.length() ? lineStart(text, index) : lineEnd(text, index);
    }
    private static String comments(String text, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (String line : text.substring(start, end).split("(?<=\n)")) {
            if (!line.stripLeading().startsWith("#")) continue;
            result.append(line);
            if (!line.endsWith("\n")) result.append(text.contains("\r\n") ? "\r\n" : "\n");
        }
        return result.toString();
    }
    private static int lineEnd(String text, int index) { int end = text.indexOf('\n', index);return end < 0 ? text.length() : end + 1; }
    static String render(RecipeSpec r) {
        StringBuilder s = new StringBuilder("  " + r.id() + ":\n");
        s.append("    category: ").append(quote(r.category())).append("\n    type: ").append(quote(r.type().id()))
                .append("\n    default-unlocked: ").append(r.defaultUnlocked()).append('\n');
        if (r.shaped()) {
            s.append("    shape:\n");r.shape().forEach(row -> s.append("      - ").append(quote(row)).append('\n'));
            s.append("    ingredients:\n");r.symbols().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e ->
                    s.append("      ").append(quote(e.getKey().toString())).append(": ").append(quote(e.getValue().serialized())).append('\n'));
        } else {
            s.append("    ingredients:\n");r.ingredients().forEach(item -> s.append("      - ").append(quote(item.serialized())).append('\n'));
        }
        s.append("    result:\n      material: ").append(quote(r.result().serialized())).append("\n      amount: ").append(r.amount()).append('\n');
        if (r.type().cooking()) s.append("    cooking-ticks: ").append(r.cookingTicks()).append("\n    experience: ").append(r.experience()).append('\n');
        if (r.trimPattern() != null) s.append("    trim-pattern: ").append(quote(r.trimPattern())).append('\n');
        return s.toString();
    }
    private static String quote(String value) { return "'" + value.replace("'", "''") + "'"; }
}
