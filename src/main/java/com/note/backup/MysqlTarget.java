// Copyright (c) dendr000. MIT License.
package com.note.backup;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// spring.datasource.url 에서 mysqldump 에 줄 접속 대상을 뽑는다. MySQL 주소가 아니면 빈 값.
record MysqlTarget(String host, int port, String database) {

    private static final Pattern URL = Pattern.compile("^jdbc:mysql://([^:/?]+)(?::(\\d+))?/([^?]+)(?:\\?.*)?$");

    static Optional<MysqlTarget> parse(String jdbcUrl) {
        Matcher m = URL.matcher(jdbcUrl == null ? "" : jdbcUrl);
        if (!m.matches()) return Optional.empty();
        int port = m.group(2) == null ? 3306 : Integer.parseInt(m.group(2));
        return Optional.of(new MysqlTarget(m.group(1), port, m.group(3)));
    }
}
