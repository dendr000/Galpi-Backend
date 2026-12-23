// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// 지우기 직전(DELETE)과 고치기 직전(EDIT)의 내용을 통째로 보관하는 표. 휴지통과 수정 이력이 함께 쓴다.
@Entity
@Table(name = "tb_snapshot", indexes = @Index(name = "idx_snapshot_target", columnList = "kind, target_type, target_id"))
@Getter
@Setter
public class Snapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "snapshot_id")
    private Long id;

    @Column(name = "kind", nullable = false, length = 10)
    private String kind;

    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "work_id", nullable = false)
    private Long workId;

    @Column(name = "title", nullable = false)
    private String title;

    // 목록에 보일 짧은 설명(예: 캐릭터 12명, 하위 문서 3개)
    @Column(name = "summary", nullable = false)
    private String summary;

    // 표 이름별 행 목록을 담은 JSON
    @Column(name = "data", nullable = false, columnDefinition = "LONGTEXT")
    private String data;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
