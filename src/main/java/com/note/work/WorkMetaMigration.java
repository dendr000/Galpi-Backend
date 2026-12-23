// Copyright (c) dendr000. MIT License.
package com.note.work;

import com.note.backup.DbBackupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

// 본문 속 설정을 meta 칸으로 옮긴다. 켤 때마다 확인하지만 옮길 것이 없으면 아무 일도 하지 않는다.
// 옮기지 못해도 앱은 켠다. 화면은 meta 가 비어 있으면 본문에서 설정을 읽는다.
@Component
@RequiredArgsConstructor
@Slf4j
public class WorkMetaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final DbBackupService backup;

    @Override
    public void run(ApplicationArguments args) {
        try {
            migrate();
        } catch (DataAccessException e) {
            log.error("[설정 옮기기] 실패해 되돌렸습니다. 다음에 켤 때 다시 합니다.", e);
        }
    }

    int migrate() {
        Map<Long, WorkMeta.Parts> found = new LinkedHashMap<>();
        jdbc.query("select work_id, description from tb_work where meta is null and description like '%[META~_DATA:%' escape '~'", rs -> {
            long id = rs.getLong(1);
            WorkMeta.split(rs.getString(2)).ifPresentOrElse(p -> found.put(id, p),
                    () -> log.warn("[설정 옮기기] 작품 {} 의 설정을 읽을 수 없어 그대로 둡니다.", id));
        });
        if (found.isEmpty()) return 0;
        if (!backup.backupNow()) {
            log.error("[설정 옮기기] 백업하지 못해 옮기지 않았습니다. 다음에 켤 때 다시 합니다.");
            return 0;
        }
        // meta is null: 백업하는 사이 화면에서 저장한 작품은 이미 새 모양이므로 덮지 않는다
        transaction.executeWithoutResult(s -> found.forEach((id, p) ->
                jdbc.update("update tb_work set meta = ?, description = ? where work_id = ? and meta is null", p.meta(), p.body(), id)));
        log.info("[설정 옮기기] 작품 {}개의 설정을 본문에서 meta 칸으로 옮겼습니다.", found.size());
        return found.size();
    }
}
