package frameworks_drivers;

import frameworks_drivers.persistence.SqliteDatabase;
import use_case.common.StorageFailure;

import java.sql.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.Mockito.*;

/** In-memory JDBC doubles, without a database engine, connection, file, or SQL execution. */
final class JdbcTestSupport {
    private JdbcTestSupport() { }

    static ResultSet rows(Object[]... values) throws SQLException {
        ResultSet result = mock(ResultSet.class);
        AtomicInteger current = new AtomicInteger(-1);
        when(result.next()).thenAnswer(call -> current.incrementAndGet() < values.length);
        when(result.getString(anyInt())).thenAnswer(call -> {
            Object value = values[current.get()][(int) call.getArgument(0) - 1];
            return value == null ? null : value.toString();
        });
        when(result.getInt(anyInt())).thenAnswer(call ->
                ((Number) values[current.get()][(int) call.getArgument(0) - 1]).intValue());
        when(result.getLong(anyInt())).thenAnswer(call ->
                ((Number) values[current.get()][(int) call.getArgument(0) - 1]).longValue());
        when(result.getDouble(anyInt())).thenAnswer(call ->
                ((Number) values[current.get()][(int) call.getArgument(0) - 1]).doubleValue());
        return result;
    }

    static PreparedStatement statement(Connection connection, String sql, Object[]... values) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet result = rows(values);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(result);
        when(statement.executeUpdate()).thenReturn(1);
        return statement;
    }

    static SqliteDatabase database(Connection connection) {
        SqliteDatabase database = mock(SqliteDatabase.class);
        when(database.read(any())).thenAnswer(call -> run(call.getArgument(0), connection, StorageFailure.Operation.READ));
        when(database.write(any())).thenAnswer(call -> run(call.getArgument(0), connection, StorageFailure.Operation.WRITE));
        return database;
    }

    private static Object run(SqliteDatabase.SqlWork<?> work, Connection connection, StorageFailure.Operation operation) {
        try { return work.run(connection); }
        catch (Exception failure) { throw new StorageFailure(operation, failure); }
    }
}
