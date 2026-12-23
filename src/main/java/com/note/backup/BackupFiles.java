// Copyright (c) dendr000. MIT License.
package com.note.backup;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// 백업 파일 이름(galpi-20261223-170600.sql.gz)과 보관 규칙. 디스크를 건드리지 않는 순수 로직이다.
public final class BackupFiles {

    static final int KEEP_DAYS = 14;
    static final int KEEP_MONTHS = 12;

    private static final String PREFIX = "galpi-";
    private static final String SUFFIX = ".sql.gz";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private BackupFiles() {
    }

    private record Entry(String name, LocalDateTime at) {
    }

    public static String nameFor(LocalDateTime at) {
        return PREFIX + STAMP.format(at) + SUFFIX;
    }

    // 백업 파일 이름이 아니면 빈 값. 보관 정리는 이 이름을 가진 파일만 지운다.
    public static Optional<LocalDateTime> timeOf(String name) {
        if (!name.startsWith(PREFIX) || !name.endsWith(SUFFIX)) return Optional.empty();
        try {
            return Optional.of(LocalDateTime.parse(name.substring(PREFIX.length(), name.length() - SUFFIX.length()), STAMP));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    public static Optional<LocalDateTime> latest(Collection<String> names) {
        return names.stream().flatMap(n -> timeOf(n).stream()).max(Comparator.naturalOrder());
    }

    // 지워도 되는 파일. 가장 최근 날짜의 백업은 전부, 최근 14일치와 최근 12달치는 그날, 그달의 마지막 것을 남긴다.
    // "최근"은 달력이 아니라 백업이 있는 날과 달로 센다(오래 안 쓰다 켜도 옛 백업이 한꺼번에 사라지지 않는다).
    public static List<String> toDelete(Collection<String> names) {
        List<Entry> newestFirst = names.stream()
                .flatMap(n -> timeOf(n).map(t -> new Entry(n, t)).stream())
                .sorted(Comparator.comparing(Entry::at).reversed())
                .toList();
        if (newestFirst.isEmpty()) return List.of();

        LocalDate lastDay = newestFirst.get(0).at().toLocalDate();
        Set<LocalDate> days = new HashSet<>();
        Set<YearMonth> months = new HashSet<>();
        return newestFirst.stream().filter(e -> {
            LocalDate day = e.at().toLocalDate();
            boolean keepDay = days.size() < KEEP_DAYS && days.add(day);
            boolean keepMonth = months.size() < KEEP_MONTHS && months.add(YearMonth.from(day));
            return !(keepDay || keepMonth || day.equals(lastDay));
        }).map(Entry::name).toList();
    }
}
