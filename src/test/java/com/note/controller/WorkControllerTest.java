// Copyright (c) dendr000. MIT License.
package com.note.controller;

import com.note.domain.Work;
import com.note.repository.WorkRepository;
import com.note.snapshot.HistoryService;
import com.note.snapshot.TrashService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkControllerTest {

    @Mock
    private WorkRepository workRepository;
    @Mock
    private TrashService trashService;
    @Mock
    private HistoryService historyService;
    @InjectMocks
    private WorkController controller;

    private final Work saved = work("본문", "{\"alias\":\"가\"}");

    private static Work work(String description, String meta) {
        Work w = new Work();
        w.setTitle("작품");
        w.setDescription(description);
        w.setMeta(meta);
        return w;
    }

    @BeforeEach
    void setUp() {
        when(workRepository.findById(1L)).thenReturn(Optional.of(saved));
        when(workRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("설정과 본문을 따로 저장한다")
    void savesBoth() {
        controller.updateWork(1L, work("새 본문", "{\"alias\":\"나\"}"));
        assertThat(saved.getDescription()).isEqualTo("새 본문");
        assertThat(saved.getMeta()).isEqualTo("{\"alias\":\"나\"}");
    }

    @Test
    @DisplayName("설정 없이 보내면 있던 설정을 지킨다")
    void keepsMeta() {
        controller.updateWork(1L, work("새 본문", null));
        assertThat(saved.getMeta()).isEqualTo("{\"alias\":\"가\"}");
    }

    @Test
    @DisplayName("켜 둔 옛 화면이 본문에 설정을 붙여 보내면 거절한다(빈 값으로 덮지 않는다)")
    void refusesOldScreen() {
        assertThatThrownBy(() -> controller.updateWork(1L, work("[META_DATA:{\"alias\":\"\"}]\n새 본문", null)))
                .isInstanceOf(ResponseStatusException.class);
        verify(workRepository, never()).save(any());
        assertThat(saved.getMeta()).isEqualTo("{\"alias\":\"가\"}");
    }

    @Test
    @DisplayName("새 작품의 본문에 붙은 설정은 나누어 저장한다")
    void splitsNewWork() {
        Work created = work("[META_DATA:{\"alias\":\"다\"}]\n본문", null);
        controller.saveWork(created);
        assertThat(created.getMeta()).isEqualTo("{\"alias\":\"다\"}");
        assertThat(created.getDescription()).isEqualTo("본문");
    }
}
