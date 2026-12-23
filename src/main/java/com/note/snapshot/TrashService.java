// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import com.note.work.WorkMeta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// 휴지통: 지우기 직전의 행을 보관하고 지운다. 보관에 실패하면 지우지 않는다(한 트랜잭션).
@Service
@RequiredArgsConstructor
public class TrashService {

    private final RowStore rows;
    private final SnapshotStore store;

    @Transactional
    public void delete(TargetType type, long id) {
        Map<String, Object> target = rows.find(type, id);
        if (target == null) return; // 이미 없으면 할 일이 없다

        Map<TargetType, List<Map<String, Object>>> bundle = new EnumMap<>(TargetType.class);
        String summary = "";
        switch (type) {
            case WORK -> {
                bundle.put(TargetType.WORK, List.of(target));
                bundle.put(TargetType.CHARACTER, rows.findByWork(TargetType.CHARACTER, id));
                bundle.put(TargetType.PAGE, rows.findByWork(TargetType.PAGE, id));
                summary = "캐릭터 " + bundle.get(TargetType.CHARACTER).size() + "명, 하위 문서 " + bundle.get(TargetType.PAGE).size() + "개";
            }
            case CHARACTER -> bundle.put(TargetType.CHARACTER, List.of(target));
            case PAGE -> {
                List<Map<String, Object>> tree = rows.findPageTree(id);
                bundle.put(TargetType.PAGE, tree);
                if (tree.size() > 1) summary = "아래 문서 " + (tree.size() - 1) + "개 포함";
            }
        }

        store.add(SnapshotStore.DELETE, type, id, ((Number) target.get("work_id")).longValue(),
                String.valueOf(target.get(type.titleColumn)), summary, store.toJson(bundle), LocalDateTime.now());

        // 작품을 가장 나중에 지운다(캐릭터가 작품을 참조한다)
        for (TargetType t : List.of(TargetType.PAGE, TargetType.CHARACTER, TargetType.WORK)) {
            for (Map<String, Object> row : bundle.getOrDefault(t, List.of())) rows.delete(t, row.get(t.idColumn));
        }
    }

    public List<SnapshotStore.Entry> list() {
        return store.trash();
    }

    // 원래 번호 그대로 되살린다. 돌려주는 값은 열어 볼 작품 번호.
    @Transactional
    public long restore(long snapshotId) {
        SnapshotStore.Entry entry = store.find(SnapshotStore.DELETE, snapshotId);
        Map<TargetType, List<Map<String, Object>>> bundle = store.fromJson(store.data(snapshotId));

        if (entry.type() != TargetType.WORK && !rows.exists(TargetType.WORK, entry.workId())) {
            throw new SnapshotException("이 항목이 있던 작품이 없습니다. 작품을 먼저 되살리세요.");
        }
        for (TargetType t : TargetType.values()) { // 작품, 캐릭터, 문서 순서
            for (Map<String, Object> row : bundle.getOrDefault(t, List.of())) {
                if (t == TargetType.WORK) WorkMeta.upgradeRow(row);
                long id = ((Number) row.get(t.idColumn)).longValue();
                if (rows.exists(t, id)) throw new SnapshotException("같은 번호의 자료가 이미 있어 되살리지 않았습니다.");
                rows.insert(t, entry.type() == TargetType.PAGE && id == entry.targetId() ? attachToExistingParent(row) : row);
            }
        }
        store.remove(snapshotId);
        return entry.workId();
    }

    // 하나만 완전히 지운다. 다시는 되살릴 수 없으므로 딸린 수정 이력도 지운다.
    @Transactional
    public void purge(long snapshotId) {
        store.find(SnapshotStore.DELETE, snapshotId);
        store.fromJson(store.data(snapshotId)).forEach((t, list) ->
                list.forEach(row -> {
                    long id = ((Number) row.get(t.idColumn)).longValue();
                    if (!rows.exists(t, id)) store.removeHistory(t, id);
                }));
        store.remove(snapshotId);
    }

    @Transactional
    public void purgeAll() {
        new ArrayList<>(store.trash()).forEach(e -> purge(e.id()));
    }

    // 상위 문서가 없으면 맨 위 문서로 되살린다. 그대로 두면 화면에 나타나지 않는다.
    private Map<String, Object> attachToExistingParent(Map<String, Object> page) {
        Object parent = page.get("parent_id");
        if (parent != null && !rows.exists(TargetType.PAGE, ((Number) parent).longValue())) page.put("parent_id", null);
        return page;
    }
}
