// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import java.util.List;

// 휴지통과 이력이 다루는 대상. 표와 칸 이름은 여기 적힌 것만 SQL 에 쓴다.
public enum TargetType {
    WORK("tb_work", "work_id", "title", "description",
            List.of("title", "check_date", "creator", "genre", "rating", "url", "status", "description")),
    CHARACTER("tb_character", "char_id", "name", "dynamic_properties",
            List.of("name", "age", "birthday", "gender", "species", "image_code", "dynamic_properties")),
    // 상위 문서와 순서는 되돌리지 않는다. 그 사이 옮긴 문서 트리가 꼬일 수 있다.
    PAGE("tb_wiki_page", "page_id", "title", "content", List.of("title", "content"));

    final String table;
    final String idColumn;
    final String titleColumn;
    final String textColumn;
    final List<String> editable; // 이력으로 되돌리는 칸

    TargetType(String table, String idColumn, String titleColumn, String textColumn, List<String> editable) {
        this.table = table;
        this.idColumn = idColumn;
        this.titleColumn = titleColumn;
        this.textColumn = textColumn;
        this.editable = editable;
    }
}
