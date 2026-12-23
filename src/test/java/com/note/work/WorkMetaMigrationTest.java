// Copyright (c) dendr000. MIT License.
package com.note.work;

import com.note.backup.DbBackupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// 메모리 DB(H2)만 쓴다.
class WorkMetaMigrationTest {

    private final DbBackupService backup = mock(DbBackupService.class);
    private JdbcTemplate jdbc;
    private WorkMetaMigration migration;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource db = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(db);
        jdbc.execute("create table tb_work (work_id bigint primary key, description varchar(1000), meta varchar(1000))");
        migration = new WorkMetaMigration(jdbc, new TransactionTemplate(new DataSourceTransactionManager(db)), backup);
        when(backup.backupNow()).thenReturn(true);
    }

    private void add(long id, String description, String meta) {
        jdbc.update("insert into tb_work values (?, ?, ?)", id, description, meta);
    }

    private List<Map<String, Object>> rows() {
        return jdbc.queryForList("select * from tb_work order by 1");
    }

    @Test
    @DisplayName("설정이 본문에 있는 작품만 옮기고, 두 번째에는 할 일이 없다")
    void migratesOnce() {
        add(1, "[META_DATA:{\"a\":1}]\n본문", null);
        add(2, "설정 없는 본문", null);
        add(3, "[META_DATA:{\"b\":1}]\n설명하는 글", "{\"a\":2}");
        add(4, "[META_DATA:{깨짐}]\n본문", null);
        add(5, null, null);
        assertThat(migration.migrate()).isEqualTo(1);
        assertThat(rows().get(0)).containsEntry("META", "{\"a\":1}").containsEntry("DESCRIPTION", "본문");
        assertThat(rows().get(2)).containsEntry("META", "{\"a\":2}").containsEntry("DESCRIPTION", "[META_DATA:{\"b\":1}]\n설명하는 글");
        assertThat(rows().get(3)).containsEntry("META", null).containsEntry("DESCRIPTION", "[META_DATA:{깨짐}]\n본문");
        assertThat(migration.migrate()).isZero();
        verify(backup, times(1)).backupNow();
    }

    @Test
    @DisplayName("백업하지 못하면 아무것도 바꾸지 않는다")
    void needsBackup() {
        when(backup.backupNow()).thenReturn(false);
        add(1, "[META_DATA:{\"a\":1}]\n본문", null);
        List<Map<String, Object>> before = rows();
        assertThat(migration.migrate()).isZero();
        assertThat(rows()).isEqualTo(before);
    }

    @Test
    @DisplayName("옮길 것이 없으면 백업도 하지 않는다")
    void nothingToDo() {
        add(1, "본문", "{}");
        assertThat(migration.migrate()).isZero();
        verify(backup, never()).backupNow();
    }
}
