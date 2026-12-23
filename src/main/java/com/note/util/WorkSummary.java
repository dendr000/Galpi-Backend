package com.note.util;

import com.note.domain.Work;

// 작품 목록용 가벼운 복사본을 만든다. 본문은 빼고 설정(meta)은 남긴다. 아직 meta 칸으로 옮기지 못한 작품은 본문의 META 줄만 남긴다.
// 반드시 새 객체를 돌려준다 - DB 에서 읽은 엔티티를 직접 고치면 요청이 끝날 때 DB 에 반영될 수 있다.
public final class WorkSummary {

    private static final String META_PREFIX = "[META_DATA:";

    private WorkSummary() {
    }

    // META 줄이 있으면 그 줄만, 없으면 빈 문자열.
    public static String metaOnly(String description) {
        if (description == null) {
            return "";
        }
        String text = description.strip();
        int start = text.indexOf(META_PREFIX);
        if (start < 0) {
            return "";
        }
        int end = text.indexOf('\n', start);
        String line = (end < 0 ? text.substring(start) : text.substring(start, end)).strip();
        if (line.endsWith("]")) {
            return line;
        }
        // 한 줄이 아니거나 끝이 다르면 마지막 ] 까지를 META 로 본다(프론트 extractMeta 의 예비 규칙과 같게)
        int close = text.indexOf(']', start);
        return close < 0 ? "" : text.substring(start, close + 1);
    }

    public static Work of(Work work) {
        return new Work(
                work.getId(), work.getTitle(), work.getCheckDate(), work.getCreator(), work.getGenre(),
                work.getRating(), work.getUrl(), work.getStatus(),
                work.getMeta() == null ? metaOnly(work.getDescription()) : "", work.getMeta());
    }
}
