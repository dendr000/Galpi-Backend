package com.note.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.note.domain.Work;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WorkSummaryTest {

    @Test
    @DisplayName("META 줄만 남기고 본문은 뺀다")
    void keepsOnlyMetaLine() {
        String desc = "[META_DATA:{\"alias\":\"가\",\"charExt\":\"webp\"}]\n긴 본문 1\n긴 본문 2";
        assertThat(WorkSummary.metaOnly(desc)).isEqualTo("[META_DATA:{\"alias\":\"가\",\"charExt\":\"webp\"}]");
    }

    @Test
    @DisplayName("본문만 있고 META 가 없으면 빈 문자열")
    void noMeta() {
        assertThat(WorkSummary.metaOnly("그냥 본문")).isEmpty();
    }

    @Test
    @DisplayName("null 과 빈 값은 빈 문자열")
    void nullAndBlank() {
        assertThat(WorkSummary.metaOnly(null)).isEmpty();
        assertThat(WorkSummary.metaOnly("   ")).isEmpty();
    }

    @Test
    @DisplayName("META 만 있고 줄바꿈이 없어도 그대로 남긴다")
    void metaWithoutNewline() {
        assertThat(WorkSummary.metaOnly("[META_DATA:{\"a\":1}]")).isEqualTo("[META_DATA:{\"a\":1}]");
    }

    @Test
    @DisplayName("META 앞에 찌꺼기 줄바꿈이 있어도 찾는다")
    void leadingWhitespace() {
        assertThat(WorkSummary.metaOnly("\n [META_DATA:{\"a\":1}]\n본문")).isEqualTo("[META_DATA:{\"a\":1}]");
    }

    @Test
    @DisplayName("복사본을 돌려주고 원본 엔티티의 본문은 그대로 둔다")
    void copyLeavesOriginalUntouched() {
        Work original = new Work(1L, "제목", "2026-01-01", "작가", "무협", "5", "u", "진행 중", "[META_DATA:{}]\n본문", null);
        Work light = WorkSummary.of(original);
        assertThat(light).isNotSameAs(original);
        assertThat(light.getDescription()).isEqualTo("[META_DATA:{}]");
        assertThat(light.getTitle()).isEqualTo("제목");
        assertThat(original.getDescription()).isEqualTo("[META_DATA:{}]\n본문");
    }

    @Test
    @DisplayName("설정이 meta 칸에 있으면 본문은 통째로 빼고 설정은 남긴다")
    void metaColumn() {
        Work light = WorkSummary.of(new Work(1L, "제목", null, null, null, null, null, null, "긴 본문", "{\"alias\":\"가\"}"));
        assertThat(light.getDescription()).isEmpty();
        assertThat(light.getMeta()).isEqualTo("{\"alias\":\"가\"}");
    }
}
