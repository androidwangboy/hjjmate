package vip.mate.wiki.job;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parses optional machine-readable KB config from JSON or markdown frontmatter.
 */
public final class WikiKbConfigParser {

    private WikiKbConfigParser() {
    }

    public static WikiKbConfig parse(ObjectMapper objectMapper, String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.startsWith("{")) {
            try {
                return objectMapper.readValue(trimmed, WikiKbConfig.class);
            } catch (Exception e) {
                return null;
            }
        }
        if (trimmed.startsWith("---")) {
            return parseFrontmatter(trimmed);
        }
        return null;
    }

    private static WikiKbConfig parseFrontmatter(String content) {
        int end = content.indexOf("\n---", 3);
        if (end < 0) return null;

        WikiKbConfig config = new WikiKbConfig();
        Map<String, Long> stepModels = new LinkedHashMap<>();
        String frontmatter = content.substring(3, end);
        for (String line : frontmatter.split("\\R")) {
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            String key = line.substring(0, colon).trim();
            String value = unquote(line.substring(colon + 1).trim());
            if (value.isBlank()) continue;

            if ("ingestMode".equals(key)) {
                config.setIngestMode(value);
            // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：frontmatter 支持 chunkStrategy 父子分段配置；代码来源：AI生成
            } else if ("chunkStrategy".equals(key)) {
                config.setChunkStrategy(value);
            // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：frontmatter 支持父子块尺寸覆盖；代码来源：AI生成
            } else if ("parentChunkSize".equals(key)) {
                Integer parsed = parseIntValue(value);
                if (parsed != null) config.setParentChunkSize(parsed);
            } else if ("childChunkSize".equals(key)) {
                Integer parsed = parseIntValue(value);
                if (parsed != null) config.setChildChunkSize(parsed);
            // 修改人:祝奔；时间：2026-12-28T10:57:45.704Z；修改原因/内容：frontmatter 支持父/子分隔符与合并开关（支持 \n\n 字面写法转义）;代码来源：AI生成
            } else if ("parentSeparator".equals(key)) {
                config.setParentSeparator(decodeSeparator(value));
            } else if ("childSeparator".equals(key)) {
                config.setChildSeparator(decodeSeparator(value));
            } else if ("mergeSegments".equals(key)) {
                config.setMergeSegments(Boolean.valueOf(value));
            // 修改人:祝奔；时间：2026-12-29T08:16:32.000Z；修改原因/内容：frontmatter 支持标题分组父块切分开关与标题最大字符数；代码来源：AI生成
            } else if ("parentHeadingGroup".equals(key)) {
                config.setParentHeadingGroup(Boolean.valueOf(value));
            } else if ("parentHeadingMaxChars".equals(key)) {
                Integer parsed = parseIntValue(value);
                if (parsed != null) config.setParentHeadingMaxChars(parsed);
            } else if ("defaultReadPolicy".equals(key)) {
                config.setDefaultReadPolicy(value);
            } else if ("useStructuredRoute".equals(key)) {
                config.setUseStructuredRoute(Boolean.valueOf(value));
            } else if ("wikiDefaultModelId".equals(key)) {
                Long parsed = parseLong(value);
                if (parsed != null) config.setWikiDefaultModelId(parsed);
            } else if ("wikiLightModelId".equals(key)) {
                Long parsed = parseLong(value);
                if (parsed != null) config.setWikiLightModelId(parsed);
            } else if (key.startsWith("stepModels.")) {
                Long parsed = parseLong(value);
                if (parsed != null) {
                    stepModels.put(key.substring("stepModels.".length()), parsed);
                }
            }
        }
        if (!stepModels.isEmpty()) {
            config.setStepModels(stepModels);
        }
        return config;
    }

    private static String unquote(String value) {
        if ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'"))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static Long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // 修改人:祝奔；时间：2026-12-28T10:57:45.704Z；修改原因/内容：分隔符字面量转义（\n、\t、\r 转真实控制字符），供 frontmatter 使用；代码来源：AI生成
    private static String decodeSeparator(String value) {
        return value.replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t");
    }

    // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：解析整数尺寸参数辅助方法；代码来源：AI生成
    private static Integer parseIntValue(String value) {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
