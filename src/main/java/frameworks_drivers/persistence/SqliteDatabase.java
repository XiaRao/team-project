package frameworks_drivers.persistence;
import use_case.common.StorageFailure;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.*;
/** Opens a private connection per operation. Application actions are serialized by the driver. */
public final class SqliteDatabase {
    @FunctionalInterface public interface ConnectionFactory { Connection open() throws SQLException; }
    @FunctionalInterface public interface SqlWork<T> { T run(Connection connection) throws Exception; }
    private final ConnectionFactory connections;
    public SqliteDatabase(String jdbcUrl) { this(() -> DriverManager.getConnection(jdbcUrl)); }
    public SqliteDatabase(ConnectionFactory connections) { this.connections = connections; }
    public <T> T read(SqlWork<T> work) { return transaction(StorageFailure.Operation.READ, work); }
    public <T> T write(SqlWork<T> work) { return transaction(StorageFailure.Operation.WRITE, work); }
    private <T> T transaction(StorageFailure.Operation operation, SqlWork<T> work) {
        Connection connection = null;
        boolean begun = false;
        try {
            connection = connections.open();
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = 5000");
            }
            connection.setAutoCommit(false); begun = true;
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (Exception failure) {
            if (begun) {
                try { connection.rollback(); } catch (SQLException rollbackFailure) { failure.addSuppressed(rollbackFailure); }
            }
            throw new StorageFailure(operation, failure);
        } finally {
            // A close error after a successful COMMIT cannot turn that operation into a failed write.
            if (connection != null) try { connection.close(); } catch (SQLException ignored) { }
        }
    }
    public void initialize() {
        int count = read(connection -> {
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")) {
                rows.next(); return rows.getInt(1);
            }
        });
        if (count == 0) {
            write(connection -> {
                try (InputStream resource = SqliteDatabase.class.getResourceAsStream("/schema.sql")) {
                    if (resource == null) throw new SQLException("Missing schema resource");
                    String schema = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
                    try (Statement statement = connection.createStatement()) {
                        for (String sql : schema.split(";")) if (!sql.trim().isEmpty()) statement.execute(sql);
                    }
                }
                validateSchema(connection);
                return null;
            });
        } else {
            read(connection -> { validateSchema(connection); return null; });
        }
    }
    private static void validateSchema(Connection connection) throws SQLException {
        // An existing damaged schema/counter is an error, never a new database.
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                    "SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('app_meta','users','tasks','holiday_years','holiday_dates')")) {
            rows.next(); if (rows.getInt(1) != 5) throw new SQLException("Incomplete planner schema");
        }
        readNextUserId(connection);
    }
    public int readNextUserId() { return read(SqliteDatabase::readNextUserId); }
    static int readNextUserId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                "SELECT next_user_id, (SELECT coalesce(max(user_id), 0) FROM users) FROM app_meta WHERE id=1")) {
            if (!rows.next()) throw new SQLException("Missing user counter");
            int next = integer(rows, 1);
            if (next <= 0 || next <= rows.getLong(2)) throw new SQLException("Invalid user counter");
            return next;
        }
    }
    static int integer(ResultSet rows, int column) throws SQLException {
        try { return Integer.parseInt(rows.getString(column)); }
        catch (RuntimeException failure) { throw new SQLException("Invalid persisted integer", failure); }
    }
    static void requireOne(int affected) throws SQLException {
        if (affected != 1) throw new SQLException("Expected exactly one affected row");
    }
}
