// Copyright (c) dendr000. MIT License.
package com.note.backup;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDate;

// 켜고 15초 뒤, 그 뒤로 1시간마다 확인해서 오늘 백업이 없으면 만든다. 하루 종일 켜 두어도 날마다 하나씩 생긴다.
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class BackupScheduler {

    private final DbBackupService backupService;

    @Scheduled(initialDelay = 15_000, fixedDelay = 3_600_000)
    public void backupIfDue() {
        backupService.backupIfDue(LocalDate.now());
    }
}
