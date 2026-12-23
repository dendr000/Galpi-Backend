// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 메모리 DB(H2)로 실제 SQL 을 돌려 본다. 사용자 DB 는 쓰지 않는다.
class SnapshotServicesTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 1, 1, 9, 0);

    private JdbcTemplate jdbc;
    private TrashService trash;
    private HistoryService history;
    private SnapshotStore store;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1"));
        jdbc.execute("create table tb_work (work_id bigint auto_increment primary key, title varchar(255) not null, check_date varchar(255), creator varchar(255), genre varchar(255), rating varchar(255), url varchar(255), status varchar(255), description clob, meta clob)");
        jdbc.execute("create table tb_character (char_id bigint auto_increment primary key, work_id bigint not null, name varchar(255) not null, age varchar(255), birthday varchar(255), gender varchar(255), species varchar(255), image_code varchar(255), dynamic_properties clob, foreign key (work_id) references tb_work(work_id) on delete cascade)");
        jdbc.execute("create table tb_wiki_page (page_id bigint auto_increment primary key, work_id bigint not null, parent_id bigint, title varchar(255) not null, content clob, order_num int)");
        jdbc.execute("create table tb_snapshot (snapshot_id bigint auto_increment primary key, kind varchar(10), target_type varchar(20), target_id bigint, work_id bigint, title varchar(255), summary varchar(255), data clob, created_at timestamp)");
        jdbc.update("insert into tb_work (work_id, title, genre, description, meta) values (7, '가짜 작품', '무협', '본문', '{\"alias\":\"가\"}')");
        jdbc.update("insert into tb_character (char_id, work_id, name, dynamic_properties) values (70, 7, '홍길동', '{\"소속\":\"활빈당\"}')");
        jdbc.update("insert into tb_wiki_page (page_id, work_id, parent_id, title, content, order_num) values (1, 7, null, '위', 'a', 0), (2, 7, 1, '가운데', 'b', 3), (3, 7, 2, '아래', 'c', 0)");
        RowStore rows = new RowStore(jdbc);
        store = new SnapshotStore(jdbc);
        trash = new TrashService(rows, store);
        history = new HistoryService(rows, store);
    }

    private List<Map<String, Object>> all() {
        return List.of("tb_work", "tb_character", "tb_wiki_page").stream()
                .flatMap(t -> jdbc.queryForList("select * from " + t + " order by 1").stream())
                .peek(r -> r.replaceAll((k, v) -> v instanceof java.sql.Clob ? "clob" : v)).toList();
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private long onlyTrashId() {
        return trash.list().get(0).id();
    }

    private void setContent(String text) {
        jdbc.update("update tb_wiki_page set content = ? where page_id = 1", text);
    }

    @Test
    @DisplayName("작품을 지우면 캐릭터와 하위 문서도 사라지고, 되살리면 번호까지 그대로 돌아온다")
    void workRoundTrip() {
        List<Map<String, Object>> before = all();
        trash.delete(TargetType.WORK, 7);
        assertThat(count("tb_work") + count("tb_character") + count("tb_wiki_page")).isZero();
        assertThat(trash.list().get(0).summary()).isEqualTo("캐릭터 1명, 하위 문서 3개");

        assertThat(trash.restore(onlyTrashId())).isEqualTo(7);
        assertThat(all()).isEqualTo(before);
        assertThat(jdbc.queryForObject("select dynamic_properties from tb_character", String.class)).isEqualTo("{\"소속\":\"활빈당\"}");
        assertThat(trash.list()).isEmpty();
    }

    @Test
    @DisplayName("문서를 지우면 아래 문서도 함께 담기고 함께 돌아온다")
    void pageTree() {
        List<Map<String, Object>> before = all();
        trash.delete(TargetType.PAGE, 2);
        assertThat(count("tb_wiki_page")).isEqualTo(1);
        assertThat(trash.list().get(0).summary()).isEqualTo("아래 문서 1개 포함");
        trash.restore(onlyTrashId());
        assertThat(all()).isEqualTo(before);
    }

    @Test
    @DisplayName("상위 문서가 없으면 맨 위 문서로 되살리고 아래 문서의 연결은 지킨다")
    void parentGone() {
        trash.delete(TargetType.PAGE, 2);
        long id = onlyTrashId();
        trash.delete(TargetType.PAGE, 1);
        trash.restore(id);
        assertThat(jdbc.queryForObject("select parent_id from tb_wiki_page where page_id = 2", Long.class)).isNull();
        assertThat(jdbc.queryForObject("select parent_id from tb_wiki_page where page_id = 3", Long.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("서로를 상위로 가리키는 문서도 끝없이 돌지 않고 지운다")
    void cyclicPages() {
        jdbc.update("update tb_wiki_page set parent_id = 3 where page_id = 1");
        trash.delete(TargetType.PAGE, 1);
        assertThat(count("tb_wiki_page")).isZero();
    }

    @Test
    @DisplayName("작품이 없으면 캐릭터를 되살리지 않고 휴지통에 남겨 둔다")
    void characterNeedsWork() {
        trash.delete(TargetType.CHARACTER, 70);
        long id = onlyTrashId();
        trash.delete(TargetType.WORK, 7);
        assertThatThrownBy(() -> trash.restore(id)).isInstanceOf(SnapshotException.class).hasMessageContaining("작품");
        assertThat(trash.list()).hasSize(2);
    }

    @Test
    @DisplayName("같은 번호가 이미 있으면 덮어쓰지 않는다. 없는 것을 지우면 아무 일도 없다")
    void conflictsAndMissing() {
        trash.delete(TargetType.CHARACTER, 70);
        jdbc.update("insert into tb_character (char_id, work_id, name) values (70, 7, '다른 사람')");
        assertThatThrownBy(() -> trash.restore(onlyTrashId())).isInstanceOf(SnapshotException.class);
        assertThat(jdbc.queryForObject("select name from tb_character where char_id = 70", String.class)).isEqualTo("다른 사람");
        trash.delete(TargetType.PAGE, 999);
        assertThat(trash.list()).hasSize(1);
    }

    @Test
    @DisplayName("휴지통을 비우면 지운 문서의 이력만 함께 지운다")
    void purge() {
        history.record(TargetType.PAGE, 3, "새 글", T0, false);
        history.record(TargetType.WORK, 7, "새 글", T0, false);
        trash.delete(TargetType.PAGE, 3);
        trash.purgeAll();
        assertThat(trash.list()).isEmpty();
        assertThat(history.list(TargetType.PAGE, 3)).isEmpty();
        assertThat(history.list(TargetType.WORK, 7)).hasSize(1);
    }

    @Test
    @DisplayName("10분 안의 저장은 이력을 더 남기지 않고, 10분이 지나면 남긴다")
    void throttle() {
        history.record(TargetType.PAGE, 1, "x", T0, false);
        setContent("둘째");
        history.record(TargetType.PAGE, 1, "x", T0.plusMinutes(9), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(1);
        history.record(TargetType.PAGE, 1, "x", T0.plusMinutes(10), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(2);
    }

    @Test
    @DisplayName("10분 안이어도 글이 절반 아래로 줄면 바로 남긴다")
    void bigLoss() {
        history.record(TargetType.PAGE, 1, "x", T0, false);
        setContent("가".repeat(300));
        history.record(TargetType.PAGE, 1, "가".repeat(200), T0.plusMinutes(1), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(1);
        history.record(TargetType.PAGE, 1, null, T0.plusMinutes(1), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(2);
    }

    @Test
    @DisplayName("내용이 마지막 이력과 같으면 또 남기지 않는다")
    void sameContent() {
        history.record(TargetType.PAGE, 1, "x", T0, false);
        history.record(TargetType.PAGE, 1, "x", T0.plusDays(1), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(1);
    }

    @Test
    @DisplayName("되돌리면 옛 글이 돌아오고, 되돌리기 전 글도 이력에 남으며, 문서 위치는 그대로다")
    void restoreHistory() {
        history.record(TargetType.PAGE, 2, "x", LocalDateTime.now(), false);
        jdbc.update("update tb_wiki_page set content = '망친 글', title = '새 제목', parent_id = null where page_id = 2");
        history.restore(history.list(TargetType.PAGE, 2).get(0).id());

        Map<String, Object> now = new RowStore(jdbc).find(TargetType.PAGE, 2);
        assertThat(now.get("content")).isEqualTo("b");
        assertThat(now.get("title")).isEqualTo("가운데");
        assertThat(now.get("parent_id")).isNull();
        List<SnapshotStore.Entry> list = history.list(TargetType.PAGE, 2);
        assertThat(history.detail(list.get(0).id()).row().get("content")).isEqualTo("망친 글");
    }

    @Test
    @DisplayName("지워진 문서의 이력은 되돌리지 않는다")
    void restoreDeleted() {
        history.record(TargetType.PAGE, 3, "x", T0, false);
        long id = history.list(TargetType.PAGE, 3).get(0).id();
        trash.delete(TargetType.PAGE, 3);
        assertThatThrownBy(() -> history.restore(id)).isInstanceOf(SnapshotException.class).hasMessageContaining("휴지통");
    }

    @Test
    @DisplayName("최근 20개는 모두, 그보다 오래된 것은 30일 안에서 하루 하나만 남긴다")
    void prune() {
        for (int i = 0; i < 50; i++) { // 첫날 50개
            setContent("첫날 " + i);
            history.record(TargetType.PAGE, 1, "x", T0.plusMinutes(10L * i), false);
        }
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(20);
        for (int i = 1; i <= 20; i++) {
            setContent("날 " + i);
            history.record(TargetType.PAGE, 1, "x", T0.plusDays(i), false);
        }
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(21); // 최근 20개 + 첫날 마지막 하나
        setContent("한참 뒤");
        history.record(TargetType.PAGE, 1, "x", T0.plusDays(60), false);
        assertThat(history.list(TargetType.PAGE, 1)).hasSize(20);
    }

    @Test
    @DisplayName("이력을 남기지 못해도 저장을 막지 않는다")
    void historyFailureIsNotFatal() {
        jdbc.execute("drop table tb_snapshot");
        history.beforeEdit(TargetType.PAGE, 1, "x");
    }

    private String work(String column) {
        return jdbc.queryForObject("select " + column + " from tb_work where work_id = 7", String.class);
    }

    @Test
    @DisplayName("이력으로 되돌리면 작품 설정도 함께 돌아온다")
    void restoresMeta() {
        history.record(TargetType.WORK, 7, "x", T0, false);
        jdbc.update("update tb_work set description = '새 글', meta = '{}'");
        history.restore(history.list(TargetType.WORK, 7).get(0).id());
        assertThat(work("description")).isEqualTo("본문");
        assertThat(work("meta")).isEqualTo("{\"alias\":\"가\"}");
    }

    @Test
    @DisplayName("설정이 본문에 있던 때 보관한 작품도 설정과 본문을 나누어 되살린다")
    void restoresOldShape() {
        jdbc.update("update tb_work set description = ?, meta = null", "[META_DATA:{\"alias\":\"옛\"}]\n옛 글");
        history.record(TargetType.WORK, 7, "x", T0, false);
        trash.delete(TargetType.WORK, 7);
        trash.restore(onlyTrashId());
        assertThat(work("meta")).isEqualTo("{\"alias\":\"옛\"}");
        assertThat(work("description")).isEqualTo("옛 글");
        jdbc.update("update tb_work set description = '새 글', meta = '{}'");
        history.restore(history.list(TargetType.WORK, 7).get(0).id());
        assertThat(work("meta")).isEqualTo("{\"alias\":\"옛\"}");
        assertThat(work("description")).isEqualTo("옛 글");
    }
}
