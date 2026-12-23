// Copyright (c) dendr000. MIT License.
package com.note.backup;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BackupFilesTest {

    private static String at(LocalDate day, int hour) {
        return BackupFiles.nameFor(day.atTime(hour, 0));
    }

    @Test
    @DisplayName("이름에서 시각을 되읽고, 백업이 아닌 파일은 무시한다")
    void parsesNames() {
        LocalDateTime t = LocalDateTime.of(2026, 12, 23, 17, 6, 5);
        assertThat(BackupFiles.nameFor(t)).isEqualTo("galpi-20261223-170605.sql.gz");
        assertThat(BackupFiles.timeOf("galpi-20261223-170605.sql.gz")).contains(t);
        assertThat(BackupFiles.timeOf("galpi-20261223-170605.sql.gz.tmp")).isEmpty();
        assertThat(BackupFiles.timeOf("galpi-내가-따로-둔-것.sql.gz")).isEmpty();
    }

    @Test
    @DisplayName("최근 14일은 하루 하나, 그 전은 한 달에 하나만 남긴다")
    void keepsDailyThenMonthly() {
        LocalDate last = LocalDate.of(2026, 12, 23);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 90; i++) names.add(at(last.minusDays(i), 9));
        List<String> kept = new ArrayList<>(names);
        kept.removeAll(BackupFiles.toDelete(names));

        List<String> expected = new ArrayList<>(names.subList(0, 14));
        expected.add(at(LocalDate.of(2026, 11, 30), 9));
        expected.add(at(LocalDate.of(2026, 10, 31), 9));
        expected.add(at(LocalDate.of(2026, 9, 30), 9));
        assertThat(kept).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    @DisplayName("같은 날 여러 번이면 지난 날은 마지막 것만, 가장 최근 날은 모두 남긴다")
    void sameDay() {
        LocalDate today = LocalDate.of(2026, 12, 23);
        String oldMorning = at(today.minusDays(1), 9);
        List<String> names = List.of(at(today, 9), at(today, 12), oldMorning, at(today.minusDays(1), 20));
        assertThat(BackupFiles.toDelete(names)).containsExactly(oldMorning);
    }

    @Test
    @DisplayName("백업이 아닌 파일은 절대 지울 목록에 넣지 않는다")
    void neverDeletesOthers() {
        assertThat(BackupFiles.toDelete(List.of("memo.txt", "galpi-20260101-000000.sql.gz.tmp"))).isEmpty();
    }
}
