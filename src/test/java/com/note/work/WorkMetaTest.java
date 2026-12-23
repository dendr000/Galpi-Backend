// Copyright (c) dendr000. MIT License.
package com.note.work;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WorkMetaTest {

    @Test
    @DisplayName("첫 줄의 설정과 본문을 나눈다. 값 안의 대괄호도 지킨다")
    void firstLine() {
        assertThat(WorkMeta.split("[META_DATA:{\"a\":[\"x]\"]}]\n본문\n\n둘째")).contains(new WorkMeta.Parts("{\"a\":[\"x]\"]}", "본문\n\n둘째"));
        assertThat(WorkMeta.split("[META_DATA:{\"a\":1}]")).contains(new WorkMeta.Parts("{\"a\":1}", ""));
        assertThat(WorkMeta.split("[META_DATA:{}]\r\n본문")).contains(new WorkMeta.Parts("{}", "본문"));
    }

    @Test
    @DisplayName("본문 끝에 붙은 설정도 떼어 낸다")
    void atTheEnd() {
        assertThat(WorkMeta.split("본문\n\n[META_DATA:{\"a\":1}]")).contains(new WorkMeta.Parts("{\"a\":1}", "본문"));
    }

    @Test
    @DisplayName("설정이 없거나 깨져 있으면 나누지 않는다")
    void leavesOthersAlone() {
        for (String text : List.of("", "본문", "[META_DATA:{깨짐}]\n본문", "[META_DATA:[1]]\n본문", "[META_DATA:{}x]\n본문")) {
            assertThat(WorkMeta.split(text)).as(text).isEmpty();
        }
        assertThat(WorkMeta.split(null)).isEmpty();
    }

    @Test
    @DisplayName("보관된 옛 행만 바꾸고, 이미 meta 가 있는 행은 그대로 둔다")
    void upgradesOldRows() {
        Map<String, Object> old = new HashMap<>(Map.of("description", "[META_DATA:{\"a\":1}]\n본문"));
        WorkMeta.upgradeRow(old);
        assertThat(old).containsEntry("meta", "{\"a\":1}").containsEntry("description", "본문");
        Map<String, Object> now = new HashMap<>(Map.of("meta", "{}", "description", "[META_DATA:{\"a\":1}]\n본문"));
        Map<String, Object> copy = new HashMap<>(now);
        WorkMeta.upgradeRow(now);
        assertThat(now).isEqualTo(copy);
    }
}
