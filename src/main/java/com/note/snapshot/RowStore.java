// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// 표의 행을 칸 이름 그대로 읽고, 원래 번호로 다시 넣는다. (JPA 의 save 는 지운 번호로 다시 넣을 수 없다)
@Component
@RequiredArgsConstructor
class RowStore {

    private final JdbcTemplate jdbc;

    Map<String, Object> find(TargetType type, long id) {
        List<Map<String, Object>> rows = findBy(type, type.idColumn, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    List<Map<String, Object>> findByWork(TargetType type, long workId) {
        return findBy(type, "work_id", workId);
    }

    // 이 문서와 그 아래에 딸린 모든 문서. 위에서 아래 순서다.
    List<Map<String, Object>> findPageTree(long pageId) {
        List<Map<String, Object>> found = new ArrayList<>(findBy(TargetType.PAGE, "page_id", pageId));
        for (int i = 0; i < found.size(); i++) {
            for (Map<String, Object> child : findBy(TargetType.PAGE, "parent_id", found.get(i).get("page_id"))) {
                // 서로를 상위로 가리키는 잘못된 자료에서 끝없이 돌지 않게 한다
                if (found.stream().noneMatch(p -> p.get("page_id").equals(child.get("page_id")))) found.add(child);
            }
        }
        return found;
    }

    boolean exists(TargetType type, long id) {
        Integer n = jdbc.queryForObject("select count(*) from " + type.table + " where " + type.idColumn + " = ?", Integer.class, id);
        return n != null && n > 0;
    }

    void delete(TargetType type, Object id) {
        jdbc.update("delete from " + type.table + " where " + type.idColumn + " = ?", id);
    }

    void insert(TargetType type, Map<String, Object> row) {
        List<String> columns = new ArrayList<>(row.keySet());
        columns.forEach(RowStore::requireColumnName);
        String marks = String.join(", ", columns.stream().map(c -> "?").toList());
        jdbc.update("insert into " + type.table + " (" + String.join(", ", columns) + ") values (" + marks + ")",
                columns.stream().map(row::get).toArray());
    }

    void updateEditable(TargetType type, long id, Map<String, Object> row) {
        List<String> columns = type.editable.stream().filter(row::containsKey).toList();
        List<Object> args = new ArrayList<>(columns.stream().map(row::get).toList());
        args.add(id);
        jdbc.update("update " + type.table + " set " + String.join(" = ?, ", columns) + " = ? where " + type.idColumn + " = ?",
                args.toArray());
    }

    private List<Map<String, Object>> findBy(TargetType type, String column, Object value) {
        return jdbc.queryForList("select * from " + type.table + " where " + column + " = ? order by " + type.idColumn, value)
                .stream().map(RowStore::lowerKeys).toList();
    }

    private static Map<String, Object> lowerKeys(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        row.forEach((k, v) -> out.put(k.toLowerCase(Locale.ROOT), v));
        return out;
    }

    private static void requireColumnName(String name) {
        if (!name.matches("[a-z_]+")) throw new IllegalArgumentException("칸 이름이 올바르지 않습니다");
    }
}
