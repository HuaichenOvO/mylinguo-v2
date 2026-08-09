-- 为已有数据库增加书内合并学习释义；执行前应备份数据库。

PRAGMA foreign_keys = OFF;

BEGIN IMMEDIATE;

CREATE TABLE word_book_entries_new (
    id INTEGER NOT NULL,
    word_book_id INTEGER NOT NULL,
    word_id INTEGER NOT NULL,
    learning_definition TEXT NOT NULL,
    position INTEGER NOT NULL,
    note TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_word_book_entries_book_word UNIQUE (word_book_id, word_id),
    FOREIGN KEY(word_book_id) REFERENCES word_books (id) ON DELETE CASCADE,
    FOREIGN KEY(word_id) REFERENCES words (id) ON DELETE CASCADE
);

INSERT INTO word_book_entries_new (
    id,
    word_book_id,
    word_id,
    learning_definition,
    position,
    note,
    created_at,
    updated_at
)
SELECT
    entries.id,
    entries.word_book_id,
    entries.word_id,
    COALESCE(
        (
            SELECT group_concat(ordered_senses.definition, '；')
            FROM (
                SELECT senses.definition
                FROM word_book_entry_senses AS links
                JOIN senses ON senses.id = links.sense_id
                WHERE links.entry_id = entries.id
                ORDER BY links.position, links.sense_id
            ) AS ordered_senses
        ),
        ''
    ),
    entries.position,
    entries.note,
    entries.created_at,
    entries.updated_at
FROM word_book_entries AS entries;

DROP TABLE word_book_entries;
ALTER TABLE word_book_entries_new RENAME TO word_book_entries;
CREATE INDEX ix_word_book_entries_book_position
ON word_book_entries (word_book_id, position);

COMMIT;

PRAGMA foreign_keys = ON;
