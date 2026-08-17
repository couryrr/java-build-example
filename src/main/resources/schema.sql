CREATE TABLE
    IF NOT EXISTS blogs(
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        title TEXT NOT NULL,
        slug TEXT NOT NULL,
        `path` TEXT NOT NULL,
        uploaded_date INTEGER NOT NULL DEFAULT (unixepoch('now')),
        edit_date INTEGER 
    );