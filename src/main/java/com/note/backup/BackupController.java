// Copyright (c) dendr000. MIT License.
package com.note.backup;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/backup")
@RequiredArgsConstructor
public class BackupController {

    private final DbBackupService backupService;

    @GetMapping
    public DbBackupService.Status status() {
        return backupService.status();
    }

    @PostMapping
    public ResponseEntity<DbBackupService.Status> run() {
        boolean ok = backupService.backupNow();
        return ResponseEntity.status(ok ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR).body(backupService.status());
    }
}
