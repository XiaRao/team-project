package integration_tests.controller_interactor;
import app.AppBuilder;
import entity.*;
import frameworksdrivers.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import usecase.support.OutputRecorder;
import usecase.common.StorageFailure;
import usecase.signup.*;
import java.lang.reflect.*;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
class SqliteRepositoryTest {
    @TempDir Path temp;
    String url; SqliteDatabase database; SqliteUserRepository users;
    @BeforeEach void setup() {
        url = "jdbc:sqlite:" + temp.resolve("planner.db"); database = new SqliteDatabase(url); database.initialize(); users = new SqliteUserRepository(database);
    }
    StudentTaskUser account(String name) {
        StudentUserFactory factory = new StudentUserFactory(database.readNextUserId());
        try (UserFactory.CounterMemento counter = factory.beginCounterChange()) {
            StudentTaskUser user = factory.createStudentUser(name, "", Country.CA);
            users.saveUser(user, counter.getProposedNextUniqueId()); counter.commit(); return user;
        }
    }
    StudentTask task(StudentTaskUser owner, String title) {
        try (TaskFactory.CounterMemento counter = owner.studentTaskFactory.beginCounterChange()) {
            StudentTask task = owner.studentTaskFactory.createStudentTask(title, "description", LocalDate.of(2027,1,1), 12.5, (byte) 40, DifficultyLevel.DIFFICULT);
            users.saveTask(task, counter.getProposedNextTaskUniqueId()); counter.commit(); owner.addTask(task); return task;
        }
    }
    void sql(String sql) { database.write(connection -> { try (Statement s = connection.createStatement()) { s.execute(sql); } return null; }); }
    @Test void rejectedNewSchemaWriteReportsWriteFailureAndLeavesNoPartialSchema() {
        String newUrl = "jdbc:sqlite:" + temp.resolve("new.db");
        SqliteDatabase readOnly = new SqliteDatabase(() -> {
            Connection connection = DriverManager.getConnection(newUrl);
            try (Statement statement = connection.createStatement()) { statement.execute("PRAGMA query_only = ON"); }
            return connection;
        });
        assertEquals(StorageFailure.Operation.WRITE, assertThrows(StorageFailure.class, readOnly::initialize).operation);
        SqliteDatabase retry = new SqliteDatabase(newUrl); retry.initialize(); assertEquals(1, retry.readNextUserId());
    }
    @Test void restartRestoresBothCountersCountryAndOwnedTasksWithoutAllocation() {
        StudentTaskUser owner = account("student"); task(owner,"First");
        SqliteDatabase reopened = new SqliteDatabase(url); reopened.initialize();
        StudentTaskUser restored = new SqliteUserRepository(reopened).loadUser(1);
        assertEquals(Country.CA, restored.getCountryCode()); assertEquals(2, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, reopened.readNextUserId()); assertEquals("First", restored.getTask(1).getTitle());
        assertEquals(40, restored.getTask(1).getCompletionProgress()); assertEquals(12.5, restored.getTask(1).getEstimatedHoursToCompleteTask());
        assertEquals("", restored.getPassword());
    }
    @Test void accountsCanShareTaskIdsAndMutationsAlwaysScopeTheOwner() {
        StudentTaskUser first = account("first"), second = account("second"); StudentTask a = task(first,"A"), b = task(second,"B");
        assertEquals(a.getUniqueTaskId(), b.getUniqueTaskId());
        users.updateTask(b.withUpdatedFields("Changed", "", b.getDeadline(), 1, (byte)100, DifficultyLevel.EASY));
        assertEquals("A", users.loadUser(1).getTask(1).getTitle()); assertEquals("Changed", users.loadUser(2).getTask(1).getTitle());
        users.deleteTask(2,1); assertNotNull(users.loadUser(1).getTask(1)); assertTrue(users.loadUser(2).getTasks().isEmpty());
    }
    @Test void deletionDoesNotReuseTaskIdsAfterRestart() {
        StudentTaskUser owner = account("student"); task(owner,"First"); users.deleteTask(1,1);
        StudentTaskUser restored = new SqliteUserRepository(new SqliteDatabase(url)).loadUser(1);
        assertEquals(2, task(restored,"Second").getUniqueTaskId()); assertEquals(3, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }
    @Test void failedAccountCounterUpdateRollsBackInsertionAndMemento() {
        sql("CREATE TRIGGER fail_counter BEFORE UPDATE ON app_meta BEGIN SELECT RAISE(ABORT, 'counter'); END");
        StudentUserFactory factory = new StudentUserFactory(1); OutputRecorder output = new OutputRecorder();
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertEquals(1, database.readNextUserId());
        assertEquals(1, factory.getNextUniqueId()); assertNull(users.findByUsername("new"));
    }
    @Test void failedTaskCounterUpdateRollsBackInsertedTaskAndAllocation() {
        StudentTaskUser owner = account("student");
        sql("CREATE TRIGGER fail_task_counter BEFORE UPDATE OF next_task_id ON users BEGIN SELECT RAISE(ABORT, 'counter'); END");
        StorageFailure failure = assertThrows(StorageFailure.class, () -> task(owner,"Task"));
        assertEquals(StorageFailure.Operation.WRITE, failure.operation); assertTrue(users.loadUser(1).getTasks().isEmpty());
        assertEquals(1, owner.studentTaskFactory.getNextTaskUniqueId()); assertEquals(1, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }
    @Test void failedUpdateAndDeletionLeaveStoredFieldsAndMembershipUnchanged() {
        StudentTaskUser owner = account("student"); StudentTask original = task(owner,"Original");
        sql("CREATE TRIGGER fail_edit BEFORE UPDATE ON tasks BEGIN SELECT RAISE(ABORT, 'edit'); END");
        assertThrows(StorageFailure.class, () -> users.updateTask(original.withUpdatedFields("Edited", "", original.getDeadline(), 1, (byte)100, DifficultyLevel.EASY)));
        assertEquals("Original", users.loadUser(1).getTask(1).getTitle());
        sql("CREATE TRIGGER fail_delete BEFORE DELETE ON tasks BEGIN SELECT RAISE(ABORT, 'delete'); END");
        assertThrows(StorageFailure.class, () -> users.deleteTask(1,1)); assertEquals(1, users.loadUser(1).getTasks().size());
    }
    @Test void zeroAffectedUpdateAndDeleteAreWriteFailures() {
        StudentTaskUser owner = account("student"); StudentTask task = task(owner,"Task"); users.deleteTask(1,1);
        assertEquals(StorageFailure.Operation.WRITE, assertThrows(StorageFailure.class, () -> users.updateTask(task)).operation);
        assertEquals(StorageFailure.Operation.WRITE, assertThrows(StorageFailure.class, () -> users.deleteTask(1,1)).operation);
    }
    @Test void usernameConstraintFailureIsAWriteFailureAndPreservesGlobalCounter() {
        account("same"); StudentTaskUser duplicate = new StudentUserFactory(2).createStudentUser("same", "different", Country.CA);
        StorageFailure failure = assertThrows(StorageFailure.class, () -> users.saveUser(duplicate,3));
        assertEquals(StorageFailure.Operation.WRITE, failure.operation); assertEquals(2, database.readNextUserId()); assertEquals(1, users.findByUsername("same").userId);
    }
    @Test void blankAndNullCredentialsArePreservedAndNullUsernameIsUnique() {
        account(""); assertNotNull(users.findByUsername(""));
        StudentTaskUser user = new StudentUserFactory(2).createStudentUser(null,null,Country.US); users.saveUser(user,3);
        assertNull(users.loadUser(2).getUsername()); assertNull(users.loadUser(2).getPassword()); assertEquals(Country.US, users.loadUser(2).getCountryCode());
        StudentTaskUser duplicate = new StudentUserFactory(3).createStudentUser(null,"",Country.CA);
        assertThrows(StorageFailure.class, () -> users.saveUser(duplicate,4)); assertEquals(3,database.readNextUserId());
    }
    @Test void successfulEmptyHolidayYearsSurviveRestartAndAreCountrySpecific() {
        SqliteHolidayCache cache = new SqliteHolidayCache(database); LocalDate date = LocalDate.of(2026,12,25);
        cache.saveAll(Country.CA, Map.of(2026, Set.of(date),2027,Set.of()));
        Map<Integer,Set<LocalDate>> restored = new SqliteHolidayCache(new SqliteDatabase(url)).findCountryYears(Country.CA,Set.of(2026,2027,2028));
        assertEquals(Set.of(date), restored.get(2026)); assertEquals(Set.of(),restored.get(2027)); assertFalse(restored.containsKey(2028));
        assertTrue(cache.findCountryYears(Country.US,Set.of(2026,2027)).isEmpty());
    }
    @Test void allHolidayYearsRollBackWhenTheSecondYearWriteFails() {
        sql("CREATE TRIGGER fail_year BEFORE INSERT ON holiday_years WHEN NEW.year=2027 BEGIN SELECT RAISE(ABORT, 'year'); END");
        SqliteHolidayCache cache = new SqliteHolidayCache(database); Map<Integer,Set<LocalDate>> staged = new LinkedHashMap<>();
        staged.put(2026,Set.of(LocalDate.of(2026,12,25))); staged.put(2027,Set.of());
        assertThrows(StorageFailure.class, () -> cache.saveAll(Country.CA,staged));
        assertTrue(cache.findCountryYears(Country.CA,Set.of(2026,2027)).isEmpty());
    }
    @Test void missingExistingCounterIsAReadFailureAndIsNeverReinitialized() {
        account("student"); sql("DELETE FROM app_meta");
        assertEquals(StorageFailure.Operation.READ,assertThrows(StorageFailure.class, database::initialize).operation);
        assertThrows(StorageFailure.class, () -> new AppBuilder(database));
        assertEquals(0, database.read(connection -> { try (Statement s=connection.createStatement(); ResultSet r=s.executeQuery("SELECT count(*) FROM app_meta")) { r.next(); return r.getInt(1); } }).intValue());
    }
    @Test void invalidSavedCountryTaskOrCounterIsAReadFailure() {
        StudentTaskUser owner = account("student"); task(owner,"Valid"); task(owner,"Later invalid");
        sql("UPDATE tasks SET deadline='invalid' WHERE task_id=2");
        assertEquals(StorageFailure.Operation.READ, assertThrows(StorageFailure.class, () -> users.loadUser(1)).operation);
        sql("UPDATE tasks SET deadline='2027-01-01' WHERE task_id=2"); sql("UPDATE users SET next_task_id=1 WHERE user_id=1");
        assertThrows(StorageFailure.class, () -> users.loadUser(1));
        sql("UPDATE users SET next_task_id=3,country='XX' WHERE user_id=1"); assertThrows(StorageFailure.class, () -> users.loadUser(1));
    }
    @Test void commitFailureRollsBackTheWholeTransaction() {
        AtomicBoolean rolledBack = new AtomicBoolean();
        SqliteDatabase failing = new SqliteDatabase(() -> proxy(DriverManager.getConnection(url), (method,args) -> {
            if (method.getName().equals("commit")) throw new SQLException("Commit rejected");
            if (method.getName().equals("rollback")) rolledBack.set(true);
        }));
        StudentTaskUser candidate = new StudentUserFactory().createStudentUser("new","",Country.CA);
        assertThrows(StorageFailure.class, () -> new SqliteUserRepository(failing).saveUser(candidate,2));
        assertTrue(rolledBack.get()); assertNull(users.findByUsername("new")); assertEquals(1,database.readNextUserId());
    }
    @Test void beginFailureDoesNotAttemptRollbackOnAnUnbegunTransaction() {
        AtomicBoolean rolledBack = new AtomicBoolean();
        SqliteDatabase failing = new SqliteDatabase(() -> proxy(DriverManager.getConnection(url), (method,args) -> {
            if (method.getName().equals("setAutoCommit") && Boolean.FALSE.equals(args[0])) throw new SQLException("Begin rejected");
            if (method.getName().equals("rollback")) rolledBack.set(true);
        }));
        assertThrows(StorageFailure.class, () -> failing.write(connection -> null)); assertFalse(rolledBack.get()); assertEquals(1,database.readNextUserId());
    }
    @Test void closingAfterSuccessfulCommitDoesNotReportAFailedWrite() {
        SqliteDatabase noisyClose = new SqliteDatabase(() -> proxy(DriverManager.getConnection(url), (method,args) -> {
            if (method.getName().equals("close")) { /* handled below after real close */ }
        }, true));
        StudentTaskUser candidate = new StudentUserFactory().createStudentUser("new","",Country.CA);
        new SqliteUserRepository(noisyClose).saveUser(candidate,2);
        assertNotNull(users.findByUsername("new")); assertEquals(2,database.readNextUserId());
    }
    @FunctionalInterface interface BeforeCall { void call(Method method, Object[] args) throws SQLException; }
    static Connection proxy(Connection real, BeforeCall before) { return proxy(real,before,false); }
    static Connection proxy(Connection real, BeforeCall before, boolean failClose) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),new Class<?>[]{Connection.class},(p,method,args) -> {
            before.call(method,args);
            try { Object result=method.invoke(real,args); if (failClose && method.getName().equals("close")) throw new SQLException("Close rejected"); return result; }
            catch (InvocationTargetException failure) { throw failure.getCause(); }
        });
    }
}
