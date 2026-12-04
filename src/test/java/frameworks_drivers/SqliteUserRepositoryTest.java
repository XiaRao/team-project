package frameworks_drivers;

import entity.*;
import frameworks_drivers.persistence.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.StorageFailure;
import use_case.login.AccountCredentials;
import use_case.monitoring.MonitoringData;

import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static frameworks_drivers.JdbcTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifies SQL binding, reconstruction and repository contracts with mocked database/JDBC dependencies. */
class SqliteUserRepositoryTest {
    static final String FIND = "SELECT user_id, password FROM users WHERE username IS ?";
    static final String ACCOUNT = "SELECT username, password, country, next_task_id FROM users WHERE user_id=?";
    static final String TASKS = "SELECT task_id, title, description, deadline, estimated_hours, progress, difficulty FROM tasks WHERE user_id=? ORDER BY task_id";
    static final String INSERT_USER = "INSERT INTO users(user_id, username, password, country, next_task_id) VALUES(?,?,?,?,?)";
    static final String USER_COUNTER = "UPDATE app_meta SET next_user_id=? WHERE id=1 AND next_user_id=?";
    static final String INSERT_TASK = "INSERT INTO tasks(title, description, deadline, estimated_hours, progress, difficulty, user_id, task_id) VALUES(?,?,?,?,?,?,?,?)";
    static final String TASK_COUNTER = "UPDATE users SET next_task_id=? WHERE user_id=? AND next_task_id=?";
    static final String UPDATE_TASK = "UPDATE tasks SET title=?, description=?, deadline=?, estimated_hours=?, progress=?, difficulty=? WHERE user_id=? AND task_id=?";
    static final String DELETE_TASK = "DELETE FROM tasks WHERE user_id=? AND task_id=?";
    final Connection connection = mock(Connection.class);
    final SqliteDatabase database = database(connection);
    final SqliteUserRepository repository = new SqliteUserRepository(database);
    final Statement global = mock(Statement.class);

    @BeforeEach void configureGlobalCounter() throws Exception {
        when(connection.createStatement()).thenReturn(global);
        ResultSet counter = rows(new Object[]{"8", 7L});
        when(global.executeQuery(startsWith("SELECT next_user_id"))).thenReturn(counter);
    }
    PreparedStatement account(Object[]... values) throws SQLException { return statement(connection, ACCOUNT, values); }
    PreparedStatement tasks(Object[]... values) throws SQLException { return statement(connection, TASKS, values); }
    Object[] taskRow(int id, String title, int progress) {
        return new Object[]{id, title, "Details", "2030-02-03", 12.5, progress, "DIFFICULT"};
    }
    void validGraph() throws Exception {
        account(new Object[]{" student ", " secret ", "US", 4});
        tasks(taskRow(1, "First", 40), taskRow(3, "Completed", 100));
    }
    StudentTask candidateTask() {
        return new StudentTaskFactory(3, 7).createStudentTask("Typed 'title'", "Description",
                LocalDate.of(2030, 2, 3), 12.5, (byte) 40, DifficultyLevel.DIFFICULT);
    }
    StudentTaskUser candidateUser() {
        return new StudentUserFactory(7).createStudentUser(" student ", null, Country.US);
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" student ", "' OR 1=1 --"})
    void credentialLookupBindsTheUsernameAndPreservesSavedPassword(String username) throws Exception {
        PreparedStatement query = statement(connection, FIND, new Object[]{7, " secret "});
        AccountCredentials found = repository.findByUsername(username);
        assertEquals(7, found.userId); assertEquals(" secret ", found.password);
        verify(query).setString(1, username); verify(query).close();
        verify(database).read(any()); verify(database, never()).write(any());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void existenceCheckReflectsOnlyWhetherTheUsernameQueryReturnedARow(boolean exists) throws Exception {
        statement(connection, FIND, exists ? new Object[][]{{7, null}} : new Object[0][]);
        assertEquals(exists, repository.existsByUsername(null));
    }

    @Test void unmatchedCredentialsReturnNullWithoutAttemptingAccountReconstruction() throws Exception {
        statement(connection, FIND);
        assertNull(repository.findByUsername("missing"));
        verify(connection, never()).createStatement();
    }

    @Test void restorationPreservesCountryOwnedTaskFieldsIdsAndTheSavedCounter() throws Exception {
        validGraph();
        StudentTaskUser user = repository.loadUser(7);
        assertEquals(7, user.getUniqueUserId()); assertEquals(" student ", user.getUsername()); assertEquals(" secret ", user.getPassword());
        assertEquals(Country.US, user.getCountryCode()); assertEquals(4, user.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, user.getTasks().size());
        StudentTask task = user.getTask(1);
        assertEquals(7, task.getUniqueUserId()); assertEquals("First", task.getTitle()); assertEquals("Details", task.getDescription());
        assertEquals(LocalDate.of(2030, 2, 3), task.getDeadline()); assertEquals(12.5, task.getEstimatedHoursToCompleteTask());
        assertEquals(40, task.getCompletionProgress()); assertEquals(DifficultyLevel.DIFFICULT, task.getDifficultyLevel());
        assertEquals(100, user.getTask(3).getCompletionProgress());
        org.mockito.ArgumentCaptor<String> sql = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(connection, times(2)).prepareStatement(sql.capture());
        assertEquals(List.of(ACCOUNT, TASKS), sql.getAllValues());
        verify(database, never()).write(any());
    }

    @Test void accountAndTaskQueriesAlwaysBindTheRequestedOwner() throws Exception {
        PreparedStatement account = account(new Object[]{"student", "", "CA", 4});
        PreparedStatement tasks = tasks(taskRow(1, "First", 0));
        repository.loadUser(7);
        verify(account).setInt(1, 7); verify(tasks).setInt(1, 7);
        verify(account).close(); verify(tasks).close();
    }

    @Test void monitoringDataIncludesTheCountryAndAllOwnedTasksForInteractorFiltering() throws Exception {
        validGraph();
        MonitoringData data = repository.loadMonitoringData(7);
        assertEquals(Country.US, data.country); assertEquals(2, data.tasks.size());
        assertEquals(100, data.tasks.get(1).getCompletionProgress());
        data.tasks.forEach(task -> assertEquals(7, task.getUniqueUserId()));
        verify(database).read(any()); verify(database, never()).write(any());
    }

    @Test void emptyAccountRestoresWithoutResettingItsNextTaskId() throws Exception {
        account(new Object[]{"student", "", "CA", 9}); tasks();
        StudentTaskUser user = repository.loadUser(7);
        assertTrue(user.getTasks().isEmpty()); assertEquals(9, user.studentTaskFactory.getNextTaskUniqueId());
    }

    @Test void missingAccountIsAReadFailureAndNoTaskQueryRuns() throws Exception {
        account();
        assertEquals(StorageFailure.Operation.READ, assertThrows(StorageFailure.class, () -> repository.loadUser(7)).operation);
        verify(connection, never()).prepareStatement(TASKS);
    }

    @ParameterizedTest @ValueSource(strings = {"country", "task_counter", "task_id", "deadline", "difficulty",
            "fractional_progress", "overflow_progress", "negative_progress", "duplicate_task_id"})
    void corruptSavedDataCannotReturnAPartiallyRestoredAccount(String field) throws Exception {
        Object[] account = {"student", "", "US", 4};
        Object[] first = taskRow(1, "Valid first task", 0), second = taskRow(3, "Invalid later task", 40);
        switch (field) {
            case "country": account[2] = "INVALID"; break;
            case "task_counter": account[3] = 3; break;
            case "task_id": second[0] = "invalid"; break;
            case "deadline": second[3] = "2030-02-30"; break;
            case "difficulty": second[6] = "INVALID"; break;
            case "fractional_progress": second[5] = "0.5"; break;
            case "overflow_progress": second[5] = 256; break;
            case "negative_progress": second[5] = -1; break;
            default: second[0] = 1;
        }
        account(account); tasks(first, second);
        StorageFailure failure = assertThrows(StorageFailure.class, () -> repository.loadUser(7));
        assertEquals(StorageFailure.Operation.READ, failure.operation); assertNotNull(failure.getCause());
        verify(database, never()).write(any());
    }

    @Test void registrationSavesTheAccountAndGlobalCounterInOneWriteWithoutAFollowUpRead() throws Exception {
        StudentTaskUser candidate = candidateUser();
        PreparedStatement insert = statement(connection, INSERT_USER), counter = statement(connection, USER_COUNTER);
        repository.saveUser(candidate, 8);
        verify(insert).setInt(1, 7); verify(insert).setString(2, " student "); verify(insert).setString(3, null);
        verify(insert).setString(4, "US"); verify(insert).setInt(5, 1);
        verify(counter).setInt(1, 8); verify(counter).setInt(2, 7);
        org.mockito.InOrder order = inOrder(insert, counter);
        order.verify(insert).executeUpdate(); order.verify(counter).executeUpdate();
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
        assertTrue(candidate.getTasks().isEmpty()); assertEquals(1, candidate.studentTaskFactory.getNextTaskUniqueId());
    }

    @ParameterizedTest @ValueSource(ints = {0, 7, 9})
    void invalidProposedUserCounterIsRejectedBeforeAnySqlStatement(int proposed) {
        assertEquals(StorageFailure.Operation.WRITE,
                assertThrows(StorageFailure.class, () -> repository.saveUser(candidateUser(), proposed)).operation);
        verifyNoInteractions(connection);
    }

    void assertTaskBindings(PreparedStatement statement) throws SQLException {
        verify(statement).setString(1, "Typed 'title'"); verify(statement).setString(2, "Description");
        verify(statement).setString(3, "2030-02-03"); verify(statement).setDouble(4, 12.5);
        verify(statement).setInt(5, 40); verify(statement).setString(6, "DIFFICULT");
        verify(statement).setInt(7, 7); verify(statement).setInt(8, 3);
    }

    @Test void creationBindsEveryTaskFieldAndAdvancesOnlyItsOwnersCounterInOneWrite() throws Exception {
        PreparedStatement insert = statement(connection, INSERT_TASK), counter = statement(connection, TASK_COUNTER);
        repository.saveTask(candidateTask(), 4);
        assertTaskBindings(insert);
        verify(counter).setInt(1, 4); verify(counter).setInt(2, 7); verify(counter).setInt(3, 3);
        org.mockito.InOrder order = inOrder(insert, counter);
        order.verify(insert).executeUpdate(); order.verify(counter).executeUpdate();
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
    }

    @ParameterizedTest @ValueSource(ints = {0, 3, 5})
    void invalidProposedTaskCounterIsRejectedBeforeAnySqlStatement(int proposed) {
        assertEquals(StorageFailure.Operation.WRITE,
                assertThrows(StorageFailure.class, () -> repository.saveTask(candidateTask(), proposed)).operation);
        verifyNoInteractions(connection);
    }

    @Test void updatingBindsAllFieldsAndScopesTheWhereClauseByOwnerAndTask() throws Exception {
        PreparedStatement update = statement(connection, UPDATE_TASK);
        repository.updateTask(candidateTask()); assertTaskBindings(update);
        verify(update).executeUpdate(); verify(update).close();
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
        verify(connection, times(1)).prepareStatement(UPDATE_TASK);
    }

    @Test void deletingBindsBothIdentifiersWithoutChangingAnyCounter() throws Exception {
        PreparedStatement delete = statement(connection, DELETE_TASK);
        repository.deleteTask(7, 3);
        verify(delete).setInt(1, 7); verify(delete).setInt(2, 3); verify(delete).executeUpdate(); verify(delete).close();
        verify(connection, times(1)).prepareStatement(DELETE_TASK);
        verify(database, times(1)).write(any()); verify(database, never()).read(any());
    }

    static Stream<Arguments> affectedRows() {
        return Stream.of("user_insert", "user_counter", "task_insert", "task_counter", "task_update", "task_delete")
                .flatMap(stage -> Stream.of(0, 2).map(count -> Arguments.of(stage, count)));
    }
    @ParameterizedTest @MethodSource("affectedRows")
    void everyMutationRequiresExactlyOneAffectedRow(String stage, int count) throws Exception {
        PreparedStatement user = statement(connection, INSERT_USER), userCounter = statement(connection, USER_COUNTER);
        PreparedStatement task = statement(connection, INSERT_TASK), taskCounter = statement(connection, TASK_COUNTER);
        PreparedStatement update = statement(connection, UPDATE_TASK), delete = statement(connection, DELETE_TASK);
        PreparedStatement rejected;
        switch (stage) {
            case "user_insert": rejected = user; break;
            case "user_counter": rejected = userCounter; break;
            case "task_insert": rejected = task; break;
            case "task_counter": rejected = taskCounter; break;
            case "task_update": rejected = update; break;
            default: rejected = delete;
        }
        when(rejected.executeUpdate()).thenReturn(count);
        StorageFailure failure = assertThrows(StorageFailure.class, () -> {
            if (stage.startsWith("user")) repository.saveUser(candidateUser(), 8);
            else if (stage.equals("task_update")) repository.updateTask(candidateTask());
            else if (stage.equals("task_delete")) repository.deleteTask(7, 3);
            else repository.saveTask(candidateTask(), 4);
        });
        assertEquals(StorageFailure.Operation.WRITE, failure.operation);
        verify(rejected).close();
        if (stage.equals("user_insert")) verify(userCounter, never()).executeUpdate();
        if (stage.equals("task_insert")) verify(taskCounter, never()).executeUpdate();
    }

    @Test void jdbcFailureClosesTheStatementAndPreservesItsCause() throws Exception {
        PreparedStatement update = statement(connection, UPDATE_TASK);
        SQLException cause = new SQLException("binding failed"); doThrow(cause).when(update).setString(1, "Typed 'title'");
        StorageFailure failure = assertThrows(StorageFailure.class, () -> repository.updateTask(candidateTask()));
        assertSame(cause, failure.getCause()); assertEquals(StorageFailure.Operation.WRITE, failure.operation);
        verify(update).close(); verify(update, never()).executeUpdate();
    }
}
