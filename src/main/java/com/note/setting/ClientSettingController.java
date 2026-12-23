// Copyright (c) dendr000. MIT License.
package com.note.setting;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class ClientSettingController {

    private static final Pattern KEY = Pattern.compile("(galpi|wiki)[A-Za-z0-9._-]{1,90}");
    private static final String AUTH_KEY = "galpi-auth"; // 로그인 토큰은 DB와 백업에 남기지 않는다

    private final ClientSettingRepository repository;

    @GetMapping
    public Map<String, String> all() {
        Map<String, String> out = new TreeMap<>();
        repository.findAll().forEach(s -> out.put(s.getKey(), s.getValue()));
        return out;
    }

    // 보낸 이름만 바꾼다. 하나라도 잘못되면 아무것도 저장하지 않는다.
    @PutMapping
    public void save(@RequestBody Map<String, String> values) {
        for (String key : values.keySet()) {
            if (!KEY.matcher(key).matches() || key.equals(AUTH_KEY)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "저장할 수 없는 설정 이름입니다");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        repository.saveAll(values.entrySet().stream().map(e -> new ClientSetting(e.getKey(), e.getValue(), now)).toList());
    }
}
