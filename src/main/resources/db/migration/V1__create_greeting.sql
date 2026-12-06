-- Hello World 用のテーブル。DB の接続と Flyway のマイグレーションを確認するためのもの。
-- 申込のテーブルを追加するときに、このテーブルは削除するマイグレーションを追加する。
CREATE TABLE greeting (
    id      INTEGER PRIMARY KEY,
    message TEXT    NOT NULL
);

INSERT INTO greeting (id, message) VALUES (1, 'Hello, World');
