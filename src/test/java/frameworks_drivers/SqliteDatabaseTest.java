package frameworks_drivers;

import frameworks_drivers.persistence.SqliteDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.StorageFailure;

import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Transaction orchestration against JDBC mocks. Real SQLite behaviour stays in integration_tests. */
class SqliteDatabaseTest {
    final SqliteDatabase.ConnectionFactory connections = mock(SqliteDatabase.ConnectionFactory.class);
    final Connection connection = mock(Connection.class);
    final Statement statement = mock(Statement.class);
    final SqliteDatabase database = new SqliteDatabase(connections);

    @BeforeEach void setup() throws SQLException {
        when(connections.open()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
    }
    <T> T execute(StorageFailure.Operation operation, SqliteDatabase.SqlWork<T> work) {
        return operation == StorageFailure.Operation.READ ? database.read(work) : database.write(work);
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void successfulWorkRunsInsideAConfiguredTransactionAndClosesTheConnection(StorageFailure.Operation operation) throws Exception {
        @SuppressWarnings("unchecked") SqliteDatabase.SqlWork<String> work = mock(SqliteDatabase.SqlWork.class);
        when(work.run(connection)).thenReturn("result");
        assertEquals("result", execute(operation, work));
        org.mockito.InOrder order = inOrder(connections, connection, statement, work);
        order.verify(connections).open(); order.verify(connection).createStatement();
        order.verify(statement).execute("PRAGMA foreign_keys = ON");
        order.verify(statement).execute("PRAGMA busy_timeout = 5000"); order.verify(statement).close();
        order.verify(connection).setAutoCommit(false); order.verify(work).run(connection);
        order.verify(connection).commit(); order.verify(connection).close();
        verify(connection, never()).rollback();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void connectionFailureIsClassifiedWithoutAttemptingWorkOrRollback(StorageFailure.Operation operation) throws Exception {
        SQLException cause = new SQLException("open failed"); when(connections.open()).thenThrow(cause);
        StorageFailure failure = assertThrows(StorageFailure.class, () -> execute(operation, c -> { fail("No work"); return null; }));
        assertEquals(operation, failure.operation); assertSame(cause, failure.getCause());
        verifyNoInteractions(connection);
    }

    @ParameterizedTest @CsvSource({"READ,statement", "WRITE,statement", "READ,pragma", "WRITE,pragma", "READ,begin", "WRITE,begin"})
    void failuresBeforeBeginCloseTheConnectionWithoutRollback(StorageFailure.Operation operation, String stage) throws Exception {
        SQLException cause = new SQLException("setup failed");
        switch (stage) {
            case "statement": when(connection.createStatement()).thenThrow(cause); break;
            case "pragma": when(statement.execute("PRAGMA foreign_keys = ON")).thenThrow(cause); break;
            default: doThrow(cause).when(connection).setAutoCommit(false);
        }
        StorageFailure failure = assertThrows(StorageFailure.class, () -> execute(operation, c -> { fail("No work"); return null; }));
        assertEquals(operation, failure.operation); assertSame(cause, failure.getCause());
        verify(connection, never()).rollback(); verify(connection, never()).commit(); verify(connection).close();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void failedWorkRollsBackBeforeClosingAndPreservesTheCause(StorageFailure.Operation operation) throws Exception {
        IllegalArgumentException cause = new IllegalArgumentException("mapping failed");
        StorageFailure failure = assertThrows(StorageFailure.class, () -> execute(operation, c -> { throw cause; }));
        assertEquals(operation, failure.operation); assertSame(cause, failure.getCause());
        org.mockito.InOrder order = inOrder(connection);
        order.verify(connection).setAutoCommit(false); order.verify(connection).rollback(); order.verify(connection).close();
        verify(connection, never()).commit();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void commitFailureRollsBackAndDoesNotReturnTheWorkResult(StorageFailure.Operation operation) throws Exception {
        SQLException cause = new SQLException("commit failed"); doThrow(cause).when(connection).commit();
        StorageFailure failure = assertThrows(StorageFailure.class, () -> execute(operation, c -> "private result"));
        assertEquals(operation, failure.operation); assertSame(cause, failure.getCause());
        org.mockito.InOrder order = inOrder(connection);
        order.verify(connection).commit(); order.verify(connection).rollback(); order.verify(connection).close();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void rollbackFailureIsSuppressedWithoutHidingTheOriginalFailure(StorageFailure.Operation operation) throws Exception {
        SQLException original = new SQLException("write failed"), rollback = new SQLException("rollback failed");
        doThrow(rollback).when(connection).rollback();
        StorageFailure failure = assertThrows(StorageFailure.class, () -> execute(operation, c -> { throw original; }));
        assertSame(original, failure.getCause()); assertArrayEquals(new Throwable[]{rollback}, original.getSuppressed());
        verify(connection).close();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void closeFailureCannotTurnASuccessfulCommitIntoAStorageFailure(StorageFailure.Operation operation) throws Exception {
        doThrow(new SQLException("close failed")).when(connection).close();
        assertEquals("committed", execute(operation, c -> "committed"));
        verify(connection).commit(); verify(connection, never()).rollback();
    }

    @ParameterizedTest @EnumSource(StorageFailure.Operation.class)
    void closeFailureDoesNotReplaceTheOriginalStorageFailure(StorageFailure.Operation operation) throws Exception {
        SQLException original = new SQLException("work failed");
        doThrow(new SQLException("close failed")).when(connection).close();
        assertSame(original, assertThrows(StorageFailure.class, () -> execute(operation, c -> { throw original; })).getCause());
        verify(connection).rollback();
    }

    @ParameterizedTest @CsvSource({"1,0", "27,26", "2147483647,2147483646"})
    void savedCounterMustBePositiveAndGreaterThanAllSavedUserIds(String next, long greatest) throws Exception {
        counterRows(new Object[]{next, greatest});
        assertEquals(Integer.parseInt(next), database.readNextUserId());
    }

    @ParameterizedTest @CsvSource(value = {"NULL,0", "0,0", "-1,0", "1,1", "2,3", "1.5,0", "2147483648,0", "invalid,0"}, nullValues = "NULL")
    void invalidCountersAreReadFailures(String next, long greatest) throws Exception {
        counterRows(new Object[]{next, greatest});
        assertEquals(StorageFailure.Operation.READ, assertThrows(StorageFailure.class, database::readNextUserId).operation);
        verify(connection).rollback();
    }

    @Test void missingCounterIsAReadFailure() throws Exception {
        counterRows();
        assertEquals(StorageFailure.Operation.READ, assertThrows(StorageFailure.class, database::readNextUserId).operation);
    }

    void configureSchema(int existingTables, int plannerTables) throws Exception {
        ResultSet discovery = JdbcTestSupport.rows(new Object[]{existingTables});
        ResultSet tables = JdbcTestSupport.rows(new Object[]{plannerTables});
        when(statement.executeQuery(contains("name NOT LIKE"))).thenReturn(discovery);
        when(statement.executeQuery(contains("name IN"))).thenReturn(tables);
        counterRows(new Object[]{"1", 0L});
    }
    void counterRows(Object[]... values) throws SQLException {
        ResultSet rows = JdbcTestSupport.rows(values);
        when(statement.executeQuery(startsWith("SELECT next_user_id"))).thenReturn(rows);
    }

    @Test void genuinelyNewDatabaseExecutesTheSchemaAndCommitsItsInitialization() throws Exception {
        configureSchema(0, 5); database.initialize();
        verify(statement).execute(argThat(sql -> sql.trim().startsWith("CREATE TABLE users")));
        verify(statement).execute(argThat(sql -> sql.trim().startsWith("CREATE TABLE tasks")));
        verify(statement).execute(argThat(sql -> sql.trim().startsWith("INSERT INTO app_meta")));
        verify(connection, times(2)).commit(); verify(connection, never()).rollback();
    }

    @Test void existingDatabaseIsValidatedWithoutRecreatingTablesOrCounters() throws Exception {
        configureSchema(5, 5); database.initialize();
        verify(statement, never()).execute(startsWith("CREATE"));
        verify(statement, never()).execute(startsWith("INSERT"));
        verify(connection, times(2)).commit();
    }

    @Test void incompleteExistingSchemaFailsAsAReadAndIsNeverReinitialized() throws Exception {
        configureSchema(4, 4);
        assertEquals(StorageFailure.Operation.READ, assertThrows(StorageFailure.class, database::initialize).operation);
        verify(statement, never()).execute(startsWith("CREATE"));
        verify(statement, never()).execute(startsWith("INSERT")); verify(connection).rollback();
    }

    @Test void failedNewSchemaStatementIsAWriteFailureAndRollsBack() throws Exception {
        configureSchema(0, 5);
        when(statement.execute(argThat(sql -> sql.trim().startsWith("CREATE TABLE tasks")))).thenThrow(new SQLException("schema rejected"));
        assertEquals(StorageFailure.Operation.WRITE, assertThrows(StorageFailure.class, database::initialize).operation);
        verify(connection).rollback(); verify(connection, times(1)).commit();
    }

    @Test void everyOperationObtainsAndClosesItsOwnConnection() throws Exception {
        Connection second = mock(Connection.class);
        Statement secondStatement = mock(Statement.class);
        when(second.createStatement()).thenReturn(secondStatement);
        when(connections.open()).thenReturn(connection, second);
        database.read(c -> null); database.write(c -> null);
        verify(connections, times(2)).open();
        verify(connection).commit(); verify(connection).close();
        verify(second).commit(); verify(second).close();
    }
}
