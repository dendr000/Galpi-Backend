// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import com.note.work.WorkMeta;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// 수정 이력: 저장으로 덮어쓰기 직전의 내용을 남긴다.
@Service
@RequiredArgsConstructor
@Slf4j
public class HistoryService {

    static final Duration INTERVAL = Duration.ofMinutes(10); // 자동 저장이 몇 초마다 도므로 이 간격으로만 남긴다
    static final int KEEP_RECENT = 20;
    static final int KEEP_DAYS = 30;
    private static final int MIN_TEXT_FOR_SHRINK = 200;

    // row 는 그때의 칸 값 전체
    public record Detail(SnapshotStore.Entry entry, Map<String, Object> row) {}

    private final RowStore rows;
    private final SnapshotStore store;

    // 저장 직전에 부른다. 이력을 남기지 못해도 사용자의 저장은 막지 않는다.
    public void beforeEdit(TargetType type, long id, String newText) {
        try {
            record(type, id, newText, LocalDateTime.now(), false);
        } catch (RuntimeException e) {
            log.warn("[이력] {} {} 의 이전 내용을 남기지 못했습니다: {}", type, id, e.getClass().getSimpleName());
        }
    }

    void record(TargetType type, long id, String newText, LocalDateTime now, boolean always) {
        Map<String, Object> row = rows.find(type, id);
        if (row == null) return;
        String oldText = joinText(type.textColumns.stream().map(row::get).toArray());

        List<SnapshotStore.Entry> past = store.history(type, id);
        if (!past.isEmpty()) {
            boolean recent = past.get(0).createdAt().plus(INTERVAL).isAfter(now);
            if (recent && !always && !isBigLoss(oldText, newText)) return;
        }
        String data = store.toJson(Map.of(type, List.of(row)));
        if (!past.isEmpty() && data.equals(store.data(past.get(0).id()))) return; // 마지막 이력과 같은 내용

        store.add(SnapshotStore.EDIT, type, id, ((Number) row.get("work_id")).longValue(),
                String.valueOf(row.get(type.titleColumn)), "", data, now);
        prune(type, id, now.toLocalDate());
    }

    public List<SnapshotStore.Entry> list(TargetType type, long id) {
        return store.history(type, id);
    }

    public Detail detail(long snapshotId) {
        SnapshotStore.Entry entry = store.find(SnapshotStore.EDIT, snapshotId);
        return new Detail(entry, rowOf(entry));
    }

    // 지금 내용을 먼저 이력에 남기고 되돌린다. 남기지 못하면 되돌리지 않는다.
    @Transactional
    public void restore(long snapshotId) {
        SnapshotStore.Entry entry = store.find(SnapshotStore.EDIT, snapshotId);
        if (!rows.exists(entry.type(), entry.targetId())) {
            throw new SnapshotException("지워진 문서입니다. 휴지통에서 먼저 되살리세요.");
        }
        Map<String, Object> old = rowOf(entry); // 아래 기록이 오래된 이력을 정리할 수 있어 먼저 읽는다
        record(entry.type(), entry.targetId(), null, LocalDateTime.now(), true);
        rows.updateEditable(entry.type(), entry.targetId(), old);
    }

    private Map<String, Object> rowOf(SnapshotStore.Entry entry) {
        Map<String, Object> row = store.fromJson(store.data(entry.id())).get(entry.type()).get(0);
        if (entry.type() == TargetType.WORK) WorkMeta.upgradeRow(row);
        return row;
    }

    public static String joinText(Object... parts) {
        return Arrays.stream(parts).filter(Objects::nonNull).map(String::valueOf).collect(Collectors.joining());
    }

    // 글이 절반 아래로 줄어드는 저장은 실수일 수 있어 간격과 상관없이 남긴다
    static boolean isBigLoss(String oldText, String newText) {
        int next = newText == null ? 0 : newText.length();
        return oldText.length() >= MIN_TEXT_FOR_SHRINK && next < oldText.length() / 2;
    }

    // 최근 것은 그대로, 오래된 것은 하루에 하나씩만
    private void prune(TargetType type, long id, LocalDate today) {
        List<SnapshotStore.Entry> all = store.history(type, id);
        Set<LocalDate> seen = new HashSet<>();
        for (int i = 0; i < all.size(); i++) {
            LocalDate day = all.get(i).createdAt().toLocalDate();
            boolean firstOfDay = seen.add(day);
            if (i < KEEP_RECENT) continue;
            if (!firstOfDay || day.isBefore(today.minusDays(KEEP_DAYS))) store.remove(all.get(i).id());
        }
    }
}
