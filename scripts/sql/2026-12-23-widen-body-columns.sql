-- Copyright (c) dendr000. MIT License.
-- 본문 칸을 TEXT(약 64KB)에서 MEDIUMTEXT(약 16MB)로 넓힌다.
-- ddl-auto=update 는 이미 있는 칸의 종류를 바꾸지 않으므로 한 번 직접 실행한다. 여러 번 실행해도 같다.
ALTER TABLE tb_work MODIFY description MEDIUMTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '작품 소개 및 줄거리';
ALTER TABLE tb_wiki_page MODIFY content MEDIUMTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL;
ALTER TABLE tb_boilerplate MODIFY content MEDIUMTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL;
