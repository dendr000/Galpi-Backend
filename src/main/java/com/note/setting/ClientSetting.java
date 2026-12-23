// Copyright (c) dendr000. MIT License.
package com.note.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 화면 설정 하나(즐겨찾기, 메모 폴더, 작품별 보기 설정 등). 값의 뜻은 화면 코드가 안다.
@Entity
@Table(name = "tb_client_setting")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ClientSetting {

    @Id
    @Column(name = "setting_key", length = 100)
    private String key;

    // null 은 "지운 설정"이다. 행을 없애면 다른 브라우저의 옛 값이 되살아난다.
    @Column(name = "setting_value", columnDefinition = "MEDIUMTEXT")
    private String value;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
