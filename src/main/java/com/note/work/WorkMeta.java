// Copyright (c) dendr000. MIT License.
package com.note.work;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 예전에는 작품 설정이 본문 속 [META_DATA:{...}] 에 들어 있었다. 그것을 설정(JSON)과 본문으로 나눈다.
public final class WorkMeta {

    public record Parts(String meta, String body) {
    }

    private static final String PREFIX = "[META_DATA:";
    private static final Pattern INLINE = Pattern.compile("\\[META_DATA:(.*?)]");
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private WorkMeta() {
    }

    public static boolean startsWithMeta(String description) {
        return description != null && description.stripLeading().startsWith(PREFIX);
    }

    // 설정이 없거나 JSON 으로 읽을 수 없으면 빈 값. 그때는 본문을 건드리지 않아야 한다.
    public static Optional<Parts> split(String description) {
        if (description == null) return Optional.empty();
        String text = description.strip();
        if (text.startsWith(PREFIX)) {
            int newline = text.indexOf('\n');
            String line = (newline < 0 ? text : text.substring(0, newline)).strip();
            if (line.endsWith("]")) {
                return parts(line.substring(PREFIX.length(), line.length() - 1), newline < 0 ? "" : text.substring(newline + 1));
            }
        }
        Matcher found = INLINE.matcher(text);
        if (!found.find()) return Optional.empty();
        return parts(found.group(1), text.substring(0, found.start()) + text.substring(found.end()));
    }

    // 옮기기 전에 보관된 작품 행(휴지통, 이력)을 지금 모양으로 바꾼다.
    public static void upgradeRow(Map<String, Object> row) {
        if (row.get("meta") != null || row.get("description") == null) return;
        split(String.valueOf(row.get("description"))).ifPresent(p -> {
            row.put("meta", p.meta());
            row.put("description", p.body());
        });
    }

    private static Optional<Parts> parts(String json, String body) {
        try {
            return JSON.readTree(json).isObject() ? Optional.of(new Parts(json, body.strip())) : Optional.empty();
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }
}
