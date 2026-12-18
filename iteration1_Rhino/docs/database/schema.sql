CREATE TABLE IF NOT EXISTS questions (
    id TEXT PRIMARY KEY NOT NULL,
    difficulty TEXT NOT NULL
        CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    encrypted_content BLOB NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_questions_difficulty
ON questions(difficulty);
