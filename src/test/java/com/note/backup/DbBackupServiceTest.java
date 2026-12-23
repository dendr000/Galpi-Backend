// Copyright (c) dendr000. MIT License.
package com.note.backup;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;

// 진짜 DB 대신 가짜 백업 프로그램(bat)을 실행한다.
class DbBackupServiceTest {

    private static final String URL = "jdbc:mysql://localhost:3306/fake?serverTimezone=Asia/Seoul";

    @TempDir
    Path tmp;

    private Path program(String... lines) throws IOException {
        return Files.writeString(tmp.resolve("dump.bat"), "@echo off\r\n" + String.join("\r\n", lines) + "\r\n");
    }

    private DbBackupService service(Path program, Path... dirs) {
        return new DbBackupService(Stream.of(dirs).map(Path::toString).toList(), program.toString(), URL, "user", "pw");
    }

    private static List<Path> files(Path dir) throws IOException {
        if (!Files.exists(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.toList();
        }
    }

    @Test
    @DisplayName("성공하면 모든 폴더에 압축 파일이 하나씩 생기고 내용이 들어 있다")
    void success() throws IOException {
        Path a = tmp.resolve("a");
        Path b = tmp.resolve("b");
        DbBackupService service = service(program("echo CREATE TABLE x;", "echo -- Dump completed on today"), a, b);
        assertThat(service.backupNow()).isTrue();
        assertThat(files(a)).hasSize(1);
        assertThat(files(b)).hasSize(1);
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(files(a).get(0)))) {
            assertThat(new String(in.readAllBytes())).contains("CREATE TABLE x;");
        }
        assertThat(service.status().lastError()).isNull();
        assertThat(service.status().count()).isEqualTo(1);
    }

    @Test
    @DisplayName("끝까지 쓰지 못한 백업은 실패로 보고 파일을 남기지 않는다")
    void truncated() throws IOException {
        Path a = tmp.resolve("a");
        DbBackupService service = service(program("echo CREATE TABLE x;"), a);
        assertThat(service.backupNow()).isFalse();
        assertThat(files(a)).isEmpty();
        assertThat(service.status().lastError()).isNotBlank();
    }

    @Test
    @DisplayName("프로그램이 오류로 끝나면 옛 백업을 지우지 않는다")
    void failureKeepsOld() throws IOException {
        Path a = Files.createDirectories(tmp.resolve("a"));
        for (int i = 1; i <= 28; i++) Files.createFile(a.resolve(BackupFiles.nameFor(LocalDateTime.of(2026, 2, i, 9, 0))));
        assertThat(service(program("echo -- Dump completed", "exit /b 2"), a).backupNow()).isFalse();
        assertThat(files(a)).hasSize(28);
    }

    @Test
    @DisplayName("한 폴더에 저장하지 못해도 다른 폴더에는 저장하고 이유를 알린다")
    void oneDirFails() throws IOException {
        Path blocked = Files.writeString(tmp.resolve("blocked"), "폴더가 아닌 파일");
        Path ok = tmp.resolve("ok");
        DbBackupService service = service(program("echo -- Dump completed"), blocked, ok);
        assertThat(service.backupNow()).isTrue();
        assertThat(files(ok)).hasSize(1);
        assertThat(service.status().lastError()).contains("blocked");
    }

    @Test
    @DisplayName("오늘 백업이 있으면 자동 백업은 건너뛰고, 다음 날에는 만든다")
    void due() throws IOException {
        Path a = tmp.resolve("a");
        DbBackupService service = service(program("echo -- Dump completed"), a);
        service.backupIfDue(LocalDate.now());
        service.backupIfDue(LocalDate.now());
        assertThat(files(a)).hasSize(1);
        Files.move(files(a).get(0), a.resolve(BackupFiles.nameFor(LocalDateTime.now().minusDays(1))));
        service.backupIfDue(LocalDate.now());
        assertThat(files(a)).hasSize(2);
    }

    @Test
    @DisplayName("백업 프로그램이 없으면 실패 이유를 알린다")
    void missingProgram() {
        DbBackupService service = service(tmp.resolve("none.exe"), tmp.resolve("a"));
        assertThat(service.backupNow()).isFalse();
        assertThat(service.status().lastError()).contains("none.exe");
    }

    @Test
    @DisplayName("끝부분은 읽는 단위가 나뉘어도 이어서 찾는다")
    void tailAcrossReads() throws IOException {
        byte[] data = ("x".repeat(64 * 1024 - 5) + "-- Dump completed").getBytes();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertThat(DbBackupService.copyAndKeepTail(new ByteArrayInputStream(data), out)).contains("-- Dump completed");
        assertThat(out.toByteArray()).isEqualTo(data);
    }

    @Test
    @DisplayName("접속 주소에서 서버, 포트, DB 이름을 읽는다")
    void parsesUrl() {
        assertThat(MysqlTarget.parse(URL)).contains(new MysqlTarget("localhost", 3306, "fake"));
        assertThat(MysqlTarget.parse("jdbc:mysql://db/x")).contains(new MysqlTarget("db", 3306, "x"));
        assertThat(MysqlTarget.parse("jdbc:h2:mem:x")).isEmpty();
    }
}
