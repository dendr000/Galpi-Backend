// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SnapshotController {

    private final TrashService trash;
    private final HistoryService history;

    @GetMapping("/trash")
    public List<SnapshotStore.Entry> trashList() {
        return trash.list();
    }

    @PostMapping("/trash/{id}/restore")
    public Map<String, Long> restoreFromTrash(@PathVariable long id) {
        return Map.of("workId", trash.restore(id));
    }

    @DeleteMapping("/trash/{id}")
    public void purge(@PathVariable long id) {
        trash.purge(id);
    }

    @DeleteMapping("/trash")
    public void purgeAll() {
        trash.purgeAll();
    }

    @GetMapping("/history")
    public List<SnapshotStore.Entry> historyList(@RequestParam TargetType type, @RequestParam long targetId) {
        return history.list(type, targetId);
    }

    @GetMapping("/history/{id}")
    public HistoryService.Detail historyDetail(@PathVariable long id) {
        return history.detail(id);
    }

    @PostMapping("/history/{id}/restore")
    public void restoreHistory(@PathVariable long id) {
        history.restore(id);
    }

    @ExceptionHandler(SnapshotException.class)
    public ResponseEntity<Map<String, String>> cannot(SnapshotException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
    }
}
