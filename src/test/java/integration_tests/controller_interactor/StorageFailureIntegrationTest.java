package integration_tests.controller_interactor;

import entity.*;
import frameworks_drivers.persistence.SqliteHolidayCache;
import interface_adapter.ViewModelManager;
import interface_adapter.create_task.CreateTaskState;
import interface_adapter.login.LoginState;
import interface_adapter.sign_up.SignUpState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import use_case.common.TaskFields;
import use_case.holiday.HolidayStatus;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StorageFailureIntegrationTest extends ControllerFixture {
    enum Action { SIGNUP, LOGIN, CREATE, LOAD, SAVE, DELETE, OPEN, UPDATE, HOLIDAY }

    void prepare(Action action) {
        authenticated(); task("Original", 3, "10", "30", DifficultyLevel.AVERAGE);
        edit.load(); editModel.setState(editModel.getState().select(1));
        switch (action) {
            case SIGNUP:
                signupModel.setState(new SignUpState("new", "secret", Country.US, null));
                navigation.setActiveView(ViewModelManager.Screen.SIGN_UP); break;
            case LOGIN:
                loginModel.setState(new LoginState("student", "password", "", null));
                navigation.setActiveView(ViewModelManager.Screen.LOGIN); break;
            case CREATE:
                createModel.setState(new CreateTaskState(fields("New", 2, "1", "0", DifficultyLevel.EASY), "", null));
                navigation.setActiveView(ViewModelManager.Screen.CREATE_TASK); break;
            case OPEN:
            case LOAD:
                navigation.setActiveView(ViewModelManager.Screen.BASE); break;
            case UPDATE:
            case HOLIDAY:
                monitoring.open();
                if (action == Action.HOLIDAY) sql("DELETE FROM holiday_years");
                break;
            default:
                editModel.setState(editModel.getState().withDraft(fields("Unsaved", 4, "2", "50", DifficultyLevel.EASY)));
        }
    }

    void execute(Action action) {
        switch (action) {
            case SIGNUP: signup.signUp("new", "secret", Country.US); break;
            case LOGIN: login.login("student", "password"); break;
            case CREATE: create.create(createModel.getState().draft); break;
            case LOAD: edit.load(); break;
            case SAVE: edit.save(1, editModel.getState().draft); break;
            case DELETE: delete.delete(1); break;
            case OPEN: monitoring.open(); break;
            default: monitoring.update(SortingStrategy.BY_DIFFICULTY_LEVEL, SortingStrategy.BY_DUE_DATE);
        }
    }

    @ParameterizedTest @CsvSource({
        "SIGNUP, users", "LOGIN, users", "LOGIN, app_meta", "LOGIN, tasks",
        "CREATE, tasks", "LOAD, tasks", "SAVE, tasks", "DELETE, tasks",
        "OPEN, tasks", "UPDATE, tasks", "UPDATE, holiday_years",
        "UPDATE, holiday_dates", "HOLIDAY, holiday_years"})
    void readFailuresPreserveEveryModelSessionAndNavigation(Action action, String table) {
        prepare(action);
        List<Object> before = states();
        ViewModelManager.Screen screen = navigation.getActiveView();
        int stateCount = stateEvents, navigationCount = navigationEvents, aiCount = prompts.size();
        sql("ALTER TABLE " + table + " RENAME TO unavailable_table");

        execute(action);

        assertEquals(List.of(READ_WARNING), warnings);
        assertUnchanged(before, screen, stateCount, navigationCount);
        assertEquals(1, session.getCurrentUserUniqueId());
        assertEquals(aiCount, prompts.size());
        sql("ALTER TABLE unavailable_table RENAME TO " + table);
        assertEquals("Original", users.loadUser(1).getTask(1).getTitle());
        assertEquals(30, users.loadUser(1).getTask(1).getCompletionProgress());
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, database.readNextUserId());
    }

    @ParameterizedTest @CsvSource({
        "SIGNUP, INSERT, users, false", "SIGNUP, INSERT, users, true",
        "SIGNUP, UPDATE, app_meta, false", "SIGNUP, UPDATE, app_meta, true",
        "CREATE, INSERT, tasks, false", "CREATE, INSERT, tasks, true",
        "CREATE, UPDATE, users, false", "CREATE, UPDATE, users, true",
        "SAVE, UPDATE, tasks, false", "SAVE, UPDATE, tasks, true",
        "DELETE, DELETE, tasks, false", "DELETE, DELETE, tasks, true",
        "HOLIDAY, INSERT, holiday_years, false", "HOLIDAY, INSERT, holiday_years, true",
        "HOLIDAY, INSERT, holiday_dates, false", "HOLIDAY, INSERT, holiday_dates, true"})
    void writeFailuresRollbackAndPreserveViewsThenAllowRetry(Action action, String event, String table,
            boolean atCommit) {
        prepare(action);
        // A nonempty response also exercises failure after the year marker was inserted.
        holidayApi = (country, year) -> java.util.Set.of(today.plusDays(3));
        List<Object> before = states();
        ViewModelManager.Screen screen = navigation.getActiveView();
        int stateCount = stateEvents, navigationCount = navigationEvents, aiCount = prompts.size();
        rejectWrite(event, table, atCommit);

        execute(action);

        assertEquals(List.of(WRITE_WARNING), warnings);
        assertUnchanged(before, screen, stateCount, navigationCount);
        assertEquals(aiCount, prompts.size());
        assertEquals(1, session.getCurrentUserUniqueId());
        assertEquals(2, database.readNextUserId());
        assertEquals(2, factory.getNextUniqueId());
        StudentTaskUser saved = users.loadUser(1);
        assertEquals(1, saved.getTasks().size());
        assertEquals("Original", saved.getTask(1).getTitle());
        assertEquals(30, saved.getTask(1).getCompletionProgress());
        assertEquals(2, saved.studentTaskFactory.getNextTaskUniqueId());
        assertNull(users.findByUsername("new"));
        if (action == Action.HOLIDAY) assertTrue(new frameworks_drivers.persistence.SqliteHolidayCache(database)
                .findCountryYears(Country.CA, java.util.Set.of(today.plusDays(3).getYear())).isEmpty());

        sql("DROP TRIGGER reject_write"); warnings.clear();
        execute(action);

        assertTrue(warnings.isEmpty());
        assertTrue(stateEvents > stateCount, "Retry must publish its success");
        switch (action) {
            case SIGNUP:
                assertEquals(2, users.findByUsername("new").userId);
                assertEquals(3, database.readNextUserId()); break;
            case CREATE:
                assertEquals("New", users.loadUser(1).getTask(2).getTitle());
                assertEquals(3, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId()); break;
            case SAVE: assertEquals("Unsaved", users.loadUser(1).getTask(1).getTitle()); break;
            case DELETE: assertTrue(users.loadUser(1).getTasks().isEmpty()); break;
            default: assertEquals(aiCount + 1, prompts.size());
        }
    }

    @ParameterizedTest @ValueSource(strings = {"country", "deadline", "progress", "task_counter"})
    void invalidSavedDataPreventsPartialLogin(String field) {
        authenticated(); task("Original", 2, "1", "0", DifficultyLevel.EASY);
        task("Later invalid", 3, "2", "30", DifficultyLevel.AVERAGE); logout.logOff();
        loginModel.setState(new LoginState("student", "password", "", null));
        navigation.setActiveView(ViewModelManager.Screen.LOGIN);
        switch (field) {
            case "country": sql("UPDATE users SET country='INVALID'"); break;
            // Task 1 is restored successfully before reconstruction of task 2 fails.
            case "deadline": sql("UPDATE tasks SET deadline='invalid' WHERE task_id=2"); break;
            case "progress":
                database.write(connection -> {
                    // Deliberately corrupt this temporary database beyond its normal SQL constraints.
                    try (java.sql.Statement statement = connection.createStatement()) {
                        statement.execute("PRAGMA ignore_check_constraints=ON");
                        statement.execute("UPDATE tasks SET progress=256 WHERE task_id=2");
                    }
                    return null;
                }); break;
            default: sql("UPDATE users SET next_task_id=2");
        }
        List<Object> before = states();
        int stateCount = stateEvents, navigationCount = navigationEvents;
        login.login("student", "password");
        assertEquals(List.of(READ_WARNING), warnings);
        assertUnchanged(before, ViewModelManager.Screen.LOGIN, stateCount, navigationCount);
        assertThrows(use_case.session.NotAuthenticated.class, session::getCurrentUserUniqueId);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void failedMultiYearHolidayBatchPreservesCachedYearsAndRetriesEveryMissingYear(boolean atCommit) {
        authenticated();
        LocalDate cached = LocalDate.of(today.getYear() + 1, 1, 1);
        LocalDate first = cached.plusYears(1), second = cached.plusYears(2);
        holidayApi = (country, year) -> Set.of(LocalDate.of(year, 1, 1));
        task("Cached", (int) ChronoUnit.DAYS.between(today, cached), "1", "0", DifficultyLevel.EASY);
        monitoring.open();
        task("First missing", (int) ChronoUnit.DAYS.between(today, first), "1", "0", DifficultyLevel.EASY);
        task("Second missing", (int) ChronoUnit.DAYS.between(today, second), "1", "0", DifficultyLevel.EASY);
        navigation.setActiveView(ViewModelManager.Screen.BASE);
        List<Object> before = states();
        int stateCount = stateEvents, navigationCount = navigationEvents, aiCount = prompts.size();
        if (atCommit) {
            sql("CREATE TABLE commit_failure (missing_user_id INTEGER REFERENCES users(user_id)"
                    + " DEFERRABLE INITIALLY DEFERRED)");
            sql("CREATE TRIGGER reject_write AFTER INSERT ON holiday_years WHEN NEW.year=" + second.getYear()
                    + " BEGIN INSERT INTO commit_failure VALUES(-1); END");
        } else {
            sql("CREATE TRIGGER reject_write BEFORE INSERT ON holiday_years WHEN NEW.year=" + second.getYear()
                    + " BEGIN SELECT RAISE(ABORT, 'second year'); END");
        }

        monitoring.open();

        assertEquals(List.of(WRITE_WARNING), warnings);
        assertUnchanged(before, ViewModelManager.Screen.BASE, stateCount, navigationCount);
        assertEquals(aiCount, prompts.size());
        SqliteHolidayCache cache = new SqliteHolidayCache(database);
        Set<Integer> years = Set.of(cached.getYear(), first.getYear(), second.getYear());
        assertEquals(Map.of(cached.getYear(), Set.of(cached)), cache.findCountryYears(Country.CA, years));
        assertEquals(List.of("CA/" + cached.getYear(), "CA/" + first.getYear(), "CA/" + second.getYear()), holidayRequests);

        sql("DROP TRIGGER reject_write"); warnings.clear();
        monitoring.open();

        assertTrue(warnings.isEmpty());
        assertEquals(aiCount + 1, prompts.size());
        assertEquals(List.of("Cached", "First missing", "Second missing"), titles());
        monitoringModel.getState().rows.forEach(row -> assertEquals(HolidayStatus.HOLIDAY, row.holidayStatus));
        assertEquals(Map.of(cached.getYear(), Set.of(cached), first.getYear(), Set.of(first),
                second.getYear(), Set.of(second)), cache.findCountryYears(Country.CA, years));
        assertEquals(List.of("CA/" + cached.getYear(), "CA/" + first.getYear(), "CA/" + second.getYear(),
                "CA/" + first.getYear(), "CA/" + second.getYear()), holidayRequests);
    }

    @Test void exhaustedUserIdsAreBusinessErrorsAndDoNotWrite() {
        sql("UPDATE app_meta SET next_user_id=" + Integer.MAX_VALUE);
        wire(); register("new", "", Country.CA);
        assertNotNull(signupModel.getState().error);
        assertTrue(warnings.isEmpty());
        assertNull(users.findByUsername("new"));
        assertEquals(Integer.MAX_VALUE, factory.getNextUniqueId());
        assertEquals(Integer.MAX_VALUE, database.readNextUserId());
    }

    @Test void exhaustedTaskIdsAreBusinessErrorsAndDoNotWrite() {
        authenticated(); sql("UPDATE users SET next_task_id=" + Integer.MAX_VALUE);
        TaskFields fields = fields("New", 2, "1", "0", DifficultyLevel.EASY);
        createModel.setState(new CreateTaskState(fields, "", null));
        create.create(fields);
        assertNotNull(createModel.getState().error);
        assertTrue(warnings.isEmpty());
        assertTrue(users.loadUser(1).getTasks().isEmpty());
        assertEquals(Integer.MAX_VALUE, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }
}
