// Copyright (c) dendr000. MIT License.
package com.note.setting;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientSettingControllerTest {

    @Mock
    private ClientSettingRepository repository;

    @InjectMocks
    private ClientSettingController controller;

    @Test
    @DisplayName("지운 설정(null)도 목록에 담아 돌려준다")
    void listsWithNull() {
        when(repository.findAll()).thenReturn(List.of(
                new ClientSetting("wiki-favs", "[1]", LocalDateTime.now()),
                new ClientSetting("galpi-char-sort-3", null, LocalDateTime.now())));
        assertThat(controller.all()).containsEntry("wiki-favs", "[1]").containsEntry("galpi-char-sort-3", null);
    }

    @Test
    @DisplayName("보낸 설정을 저장한다")
    @SuppressWarnings("unchecked")
    void saves() {
        Map<String, String> body = new HashMap<>();
        body.put("galpi.charView", "{}");
        controller.save(body);
        ArgumentCaptor<List<ClientSetting>> saved = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(saved.capture());
        assertThat(saved.getValue()).singleElement().satisfies(s -> assertThat(s.getKey()).isEqualTo("galpi.charView"));
    }

    @Test
    @DisplayName("로그인 토큰과 모르는 이름은 거절하고 아무것도 저장하지 않는다")
    void refuses() {
        for (String key : List.of("galpi-auth", "other", "galpi-" + "a".repeat(200), "wiki favs")) {
            assertThatThrownBy(() -> controller.save(Map.of("wiki-favs", "[]", key, "x"))).isInstanceOf(ResponseStatusException.class);
        }
        verify(repository, never()).saveAll(any());
    }
}
