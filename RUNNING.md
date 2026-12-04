# Running the Student Task Planner

Use Java 11 or later and Maven.

```sh
mvn test
mvn compile exec:java
```

Set `GEMINI_API_KEY` and `GEMINI_MODEL` in the launching process's environment
to enable automatic AI comments. The model value is its Gemini model identifier.
Missing configuration or an unavailable AI service produces the required AI error
message while tasks remain available.

The application stores accounts, tasks, counters, and holiday data in
`~/.student-task-planner/planner.db`. Set `PLANNER_DATABASE` to use another SQLite
file. SQLite's JDBC driver is included as a Maven dependency; a separate database
server is unnecessary. Startup storage failures display the required warning and
stop startup without resetting an existing database or its counters.

Production Java sources are under `src/main/java`, resources under
`src/main/resources`, and tests under `src/test/java`. Tests use temporary SQLite
databases and simulated HTTP responses. They do not require API credentials or
access the application's normal database. Swing integration tests also exercise
the production background executor and EDT publication.
