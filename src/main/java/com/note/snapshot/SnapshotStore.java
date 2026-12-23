// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// tb_snapshot 표를 읽고 쓴다.
@Component
@RequiredArgsConstructor
class SnapshotStore {

    static final String DELETE = "DELETE";
    static final String EDIT = "EDIT";

    // 목록용(본문 제외)
    record Entry(long id, TargetType type, long targetId, long workId, String title, String summary, LocalDateTime createdAt) {}

    private static final String ENTRY_COLUMNS = "snapshot_id, target_type, target_id, work_id, title, summary, created_at";
    private static final RowMapper<Entry> ENTRY = (rs, i) -> new Entry(rs.getLong("snapshot_id"),
            TargetType.valueOf(rs.getString("target_type")), rs.getLong("target_id"), rs.getLong("work_id"),
            rs.getString("title"), rs.getString("summary"), rs.getTimestamp("created_at").toLocalDateTime());

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    void add(String kind, TargetType type, long targetId, long workId, String title, String summary, String data, LocalDateTime at) {
        jdbc.update("insert into tb_snapshot (kind, target_type, target_id, work_id, title, summary, data, created_at) values (?,?,?,?,?,?,?,?)",
                kind, type.name(), targetId, workId, title, summary, data, Timestamp.valueOf(at));
    }

    List<Entry> trash() {
        return jdbc.query("select " + ENTRY_COLUMNS + " from tb_snapshot where kind = ? order by snapshot_id desc", ENTRY, DELETE);
    }

    List<Entry> history(TargetType type, long targetId) {
        return jdbc.query("select " + ENTRY_COLUMNS + " from tb_snapshot where kind = ? and target_type = ? and target_id = ? order by snapshot_id desc",
                ENTRY, EDIT, type.name(), targetId);
    }

    Entry find(String kind, long id) {
        return jdbc.query("select " + ENTRY_COLUMNS + " from tb_snapshot where kind = ? and snapshot_id = ?", ENTRY, kind, id)
                .stream().findFirst().orElseThrow(() -> new SnapshotException("이미 없는 항목입니다. 목록을 다시 여세요."));
    }

    String data(long id) {
        return jdbc.queryForObject("select data from tb_snapshot where snapshot_id = ?", String.class, id);
    }

    void remove(long id) {
        jdbc.update("delete from tb_snapshot where snapshot_id = ?", id);
    }

    void removeHistory(TargetType type, long targetId) {
        jdbc.update("delete from tb_snapshot where kind = ? and target_type = ? and target_id = ?", EDIT, type.name(), targetId);
    }

    String toJson(Map<TargetType, List<Map<String, Object>>> rows) {
        try {
            return mapper.writeValueAsString(rows);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("보관할 내용을 글자로 바꾸지 못했습니다", e);
        }
    }

    Map<TargetType, List<Map<String, Object>>> fromJson(String json) {
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("보관한 내용을 읽지 못했습니다", e);
        }
    }
}
