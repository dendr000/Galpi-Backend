// Copyright (c) dendr000. MIT License.
package com.note.backup;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

// DB 전체를 mysqldump 로 떠서 압축 파일로 보관한다. 이미지 파일은 포함하지 않는다.
@Slf4j
@Service
public class DbBackupService {

    private static final String DONE_MARK = "-- Dump completed";
    private static final int TIMEOUT_MINUTES = 5;

    // 화면에 보여 줄 백업 상태. lastAt 은 가장 최근 백업 시각(없으면 null), lastError 는 마지막 시도가 실패한 이유.
    public record Status(LocalDateTime lastAt, int count, List<String> dirs, String lastError) {
    }

    private final List<Path> dirs;
    private final String mysqldump;
    private final String url;
    private final String username;
    private final String password;
    private volatile String lastError;

    public DbBackupService(
            @Value("${galpi.backup.dirs}") List<String> dirs,
            @Value("${galpi.backup.mysqldump}") String mysqldump,
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password) {
        this.dirs = dirs.stream().map(d -> Path.of(d.trim())).toList();
        this.mysqldump = mysqldump;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    public Status status() {
        List<List<String>> all = dirs.stream().map(DbBackupService::list).toList();
        Optional<LocalDateTime> last = BackupFiles.latest(all.stream().flatMap(List::stream).toList());
        long count = all.stream().flatMap(List::stream).distinct().count();
        return new Status(last.orElse(null), (int) count, dirs.stream().map(Path::toString).toList(), lastError);
    }

    public synchronized void backupIfDue(LocalDate today) {
        LocalDateTime last = status().lastAt();
        if (last != null && !last.toLocalDate().isBefore(today)) return;
        backupNow();
    }

    // 성공하면 true. 실패 이유는 status().lastError() 로 알린다. 폴더 하나라도 저장하면 백업은 된 것으로 본다.
    public synchronized boolean backupNow() {
        Path temp = null;
        try {
            temp = Files.createTempFile("galpi-backup-", ".tmp");
            dump(temp);
            String name = BackupFiles.nameFor(LocalDateTime.now());
            List<String> failed = new ArrayList<>();
            for (Path dir : dirs) {
                try {
                    store(temp, dir, name);
                } catch (IOException e) {
                    log.error("[백업] 저장 실패: {}", dir, e);
                    failed.add(dir.toString());
                }
            }
            lastError = failed.isEmpty() ? null : "백업을 저장하지 못한 폴더: " + String.join(", ", failed);
            log.info("[백업] {} 저장 {}곳, 실패 {}곳", name, dirs.size() - failed.size(), failed.size());
            return failed.size() < dirs.size();
        } catch (IOException e) {
            log.error("[백업] 실패", e);
            lastError = e.getMessage();
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            lastError = "백업이 중단되었습니다.";
            return false;
        } finally {
            deleteQuietly(temp);
        }
    }

    private void dump(Path out) throws IOException, InterruptedException {
        MysqlTarget target = MysqlTarget.parse(url).orElseThrow(() -> new IOException("MySQL 이 아니라 백업할 수 없습니다."));
        if (!Files.isRegularFile(Path.of(mysqldump))) throw new IOException("백업 프로그램이 없습니다: " + mysqldump);

        Path errors = Files.createTempFile("galpi-backup-", ".err");
        try {
            ProcessBuilder builder = new ProcessBuilder(mysqldump,
                    "--host=" + target.host(), "--port=" + target.port(), "--user=" + username,
                    "--single-transaction", "--quick", "--routines", "--triggers", "--no-tablespaces",
                    "--set-gtid-purged=OFF", "--hex-blob", "--default-character-set=utf8mb4", target.database());
            // 비밀번호는 명령줄에 남지 않도록 환경변수로만 넘긴다
            builder.environment().put("MYSQL_PWD", password);
            builder.redirectError(errors.toFile());
            Process process = builder.start();
            CompletableFuture<Void> watchdog = CompletableFuture.runAsync(process::destroyForcibly,
                    CompletableFuture.delayedExecutor(TIMEOUT_MINUTES, TimeUnit.MINUTES));
            String tail;
            try (InputStream in = process.getInputStream(); OutputStream gz = new GZIPOutputStream(Files.newOutputStream(out))) {
                tail = copyAndKeepTail(in, gz);
            } finally {
                process.destroy(); // 정상으로 끝났으면 아무 일도 하지 않는다
            }
            int code = process.waitFor();
            watchdog.cancel(false);
            // 중간에 끊긴 백업을 성공으로 치지 않도록 mysqldump 가 마지막에 쓰는 줄까지 확인한다
            if (code != 0 || !tail.contains(DONE_MARK)) {
                log.error("[백업] mysqldump 종료 코드 {}: {}", code, Files.readString(errors, StandardCharsets.ISO_8859_1).trim());
                throw new IOException("DB 내용을 끝까지 읽지 못했습니다(종료 코드 " + code + ").");
            }
        } finally {
            deleteQuietly(errors);
        }
    }

    // 전체를 복사하고 마지막 부분(최대 200바이트)을 돌려준다
    static String copyAndKeepTail(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        String tail = "";
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
            String joined = tail + new String(buffer, Math.max(0, n - 200), Math.min(n, 200), StandardCharsets.ISO_8859_1);
            tail = joined.substring(Math.max(0, joined.length() - 200));
        }
        return tail;
    }

    // 다 쓴 뒤에 이름을 바꿔서, 쓰다 만 파일이 백업으로 보이지 않게 한다. 저장에 성공한 폴더만 오래된 것을 정리한다.
    private static void store(Path source, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        Path writing = dir.resolve(name + ".tmp");
        try {
            Files.copy(source, writing, StandardCopyOption.REPLACE_EXISTING);
            Files.move(writing, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            deleteQuietly(writing);
        }
        BackupFiles.toDelete(list(dir)).forEach(old -> deleteQuietly(dir.resolve(old)));
    }

    private static List<String> list(Path dir) {
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> BackupFiles.timeOf(n).isPresent()).toList();
        } catch (IOException e) {
            log.warn("[백업] 폴더를 읽지 못함: {}", dir);
            return List.of();
        }
    }

    private static void deleteQuietly(Path path) {
        if (path == null) return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("[백업] 파일을 지우지 못함: {}", path);
        }
    }
}
