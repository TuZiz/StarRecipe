package cn.starrecipe.config;

import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;

/** Startup-worker migration of legacy default navigation text; preserves custom labels and layout. */
public final class RecipeBookReturn {
    private RecipeBookReturn() {}
    public static String upgrade(String source) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(source);
        int version = yaml.getInt("workbench-return-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException("gui/main.yml workbench-return-version=" + version);
        String result = source;
        var blocks = Pattern.compile("(?ms)^  (?:'[^']+'|\"[^\"]+\"|[^ :]+):.*?(?=^  [^ ]|^[^ #\\r\\n]|\\z)").matcher(source);
        while (blocks.find()) {
            String block = blocks.group();
            if (!Pattern.compile("(?m)^    action: *['\"]?close['\"]? *\\r?$").matcher(block).find()) continue;
            String updated = block.replace("'<#FF9999>关闭菜单'", "'<#83DDCD>返回工作台'")
                    .replace("\"<#FF9999>关闭菜单\"", "'<#83DDCD>返回工作台'")
                    .replace("'<#E07A5F>✕ 关闭图鉴'", "'<#83DDCD>返回工作台'")
                    .replace("'<#7C8594>退出当前配方图鉴界面'", "'<#A3ACBA>打开工作台，继续合成'");
            updated = updated.replaceFirst("(?m)^(    material: *)['\"]?BARRIER['\"]?( *\\r?$)", "$1'CRAFTING_TABLE'$2");
            result = result.replace(block, updated);
        }
        String nl = source.contains("\r\n") ? "\r\n" : "\n";
        return yaml.contains("workbench-return-version")
                ? result.replaceFirst("(?m)^workbench-return-version: *0(?= *($|#))", "workbench-return-version: 1")
                : "workbench-return-version: 1" + nl + result;
    }
}
