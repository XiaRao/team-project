CREATE TABLE app_meta (id INTEGER PRIMARY KEY CHECK(id = 1), next_user_id INTEGER NOT NULL CHECK(typeof(next_user_id) = 'integer' AND next_user_id BETWEEN 1 AND 2147483647));
INSERT INTO app_meta VALUES (1, 1);
CREATE TABLE users (user_id INTEGER PRIMARY KEY CHECK(user_id > 0 AND user_id < 2147483647), username TEXT UNIQUE, password TEXT, country TEXT NOT NULL, next_task_id INTEGER NOT NULL CHECK(typeof(next_task_id) = 'integer' AND next_task_id BETWEEN 1 AND 2147483647));
CREATE UNIQUE INDEX unique_null_username ON users ((1)) WHERE username IS NULL;
CREATE TABLE tasks (user_id INTEGER NOT NULL REFERENCES users(user_id), task_id INTEGER NOT NULL CHECK(task_id > 0 AND task_id < 2147483647), title TEXT NOT NULL CHECK(length(title) > 0), description TEXT NOT NULL, deadline TEXT NOT NULL, estimated_hours REAL NOT NULL CHECK(estimated_hours > 0), progress INTEGER NOT NULL CHECK(typeof(progress) = 'integer' AND progress BETWEEN 0 AND 100), difficulty TEXT NOT NULL CHECK(difficulty IN ('EASY', 'AVERAGE', 'DIFFICULT')), PRIMARY KEY(user_id, task_id));
CREATE TABLE holiday_years (country TEXT NOT NULL, year INTEGER NOT NULL, PRIMARY KEY(country, year));
CREATE TABLE holiday_dates (country TEXT NOT NULL, year INTEGER NOT NULL, date TEXT NOT NULL, PRIMARY KEY(country, year, date), FOREIGN KEY(country, year) REFERENCES holiday_years(country, year));
