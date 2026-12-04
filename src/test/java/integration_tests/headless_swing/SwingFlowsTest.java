package integration_tests.headless_swing;
import view.*;
import app.AppBuilder;
import entity.*;
import frameworks_drivers.persistence.*;
import interface_adapter.*;
import interface_adapter.create_task.*;
import interface_adapter.monitoring.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import support.FakeDialogs;
import support.MutableClock;
import use_case.common.*;
import use_case.holiday.HolidayApiBoundary;
import use_case.monitoring.AiCommentApiBoundary;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class SwingFlowsTest {
    @TempDir Path temp;
    SqliteDatabase database; AppBuilder.Application app; FakeDialogs dialogs; AtomicInteger aiCalls;
    LocalDate today;
    Clock clock;
    final List<String> holidayRequests = new ArrayList<>(), prompts = new ArrayList<>();
    HolidayApiBoundary holidayApi = (country, year) -> Set.of();
    AiCommentApiBoundary aiApi = prompt -> "Work through the displayed tasks in order.";
    @BeforeEach void setup() throws Exception {
        database=new SqliteDatabase("jdbc:sqlite:"+temp.resolve("planner.db")); database.initialize(); dialogs=new FakeDialogs(); aiCalls=new AtomicInteger();
        today = LocalDate.now();
        clock = Clock.fixed(today.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        AppBuilder builder = builder();
        edt(()->app=builder.build());
    }
    AppBuilder builder() {
        return new AppBuilder(database).withHolidayApi((country, year) -> {
            holidayRequests.add(country.name() + "/" + year);
            return holidayApi.fetchCountryHolidays(country, year);
        }).withAiApi(prompt -> {
            aiCalls.incrementAndGet(); prompts.add(prompt); return aiApi.generateComment(prompt);
        }).withPromptTemplate("Tasks in order:\n{{tasks}}")
                .withClock(clock).withActions(Runnable::run).withDialogs(dialogs);
    }
    @AfterEach void close(){app.close();}
    void edt(Runnable action) throws Exception {SwingUtilities.invokeAndWait(action);}
    void click(String name){find(app.views,name,JButton.class).doClick(0);}
    void text(String name,String value){find(app.views,name,JTextComponent.class).setText(value);}
    void signupAndLogin(String name){
        click("welcome.signup"); text("signup.username",name); text("signup.password",""); click("signup.submit");
        assertEquals(ViewModelManager.Screen.LOGIN,app.navigation.getActiveView()); text("login.username",name); text("login.password",""); click("login.submit");
        assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
    }
    void create(String title,int days,String progress){
        click("base.create"); text("create.title",title); text("create.description","A study task"); text("create.deadline",today.plusDays(days).toString());
        text("create.hours",""); text("create.progress",progress); click("create.submit"); click("create.cancel");
        assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
    }
    @Test void completeApplicationFlowHandlesCompletedTasksAndAccountSwitching() throws Exception {
        edt(()->{
            signupAndLogin("first"); create("Completed",3,"100"); click("base.monitoring");
            assertEquals(0,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); assertEquals(1,aiCalls.get()); click("monitoring.back");
            assertTrue(holidayRequests.isEmpty(), "Completed tasks must not require holiday data");
            click("base.manage"); JList<?> tasks=find(app.views,"edit.tasks",JList.class); assertEquals(1,tasks.getModel().getSize()); tasks.setSelectedIndex(0);
            text("edit.progress","50"); click("edit.save"); click("edit.cancel"); click("base.monitoring");
            assertEquals(1,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); click("monitoring.back");
            int before=dialogs.confirmations; dialogs.answer=false; click("base.logout");
            assertEquals(before+1,dialogs.confirmations); assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
            AtomicInteger welcomeEvents = new AtomicInteger();
            app.navigation.addListener(new ViewModelManager.Listener() {
                @Override public void stateChanged() {
                    if (app.navigation.getActiveView() == ViewModelManager.Screen.WELCOME) {
                        assertEquals(0, find(app.views, "login.password", JPasswordField.class).getPassword().length);
                        assertEquals(0, find(app.views, "monitoring.tasks", JTable.class).getRowCount());
                        assertEquals("", find(app.views, "monitoring.comment", JTextArea.class).getText());
                        welcomeEvents.incrementAndGet();
                    }
                }
                @Override public void warningRaised(String message) { fail(message); }
                @Override public void busyChanged(boolean busy) { }
            });
            dialogs.answer=true; before=dialogs.confirmations; click("base.logout");
            assertEquals(before+1,dialogs.confirmations); assertEquals(ViewModelManager.Screen.WELCOME,app.navigation.getActiveView());
            assertEquals(1, welcomeEvents.get(), "Clear account views before notifying Welcome observers");
            assertEquals(0,find(app.views,"login.password",JPasswordField.class).getPassword().length);
            assertEquals(0,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); assertEquals("",find(app.views,"monitoring.comment",JTextArea.class).getText());
            signupAndLogin("second"); click("base.manage"); assertEquals(0,find(app.views,"edit.tasks",JList.class).getModel().getSize());
        });
        assertEquals(1,new SqliteUserRepository(database).loadUser(1).getTasks().size()); assertTrue(new SqliteUserRepository(database).loadUser(2).getTasks().isEmpty());
    }
    @Test void cancelingLogoutKeepsTheSessionUsableForCreationAndMonitoring() throws Exception {
        edt(() -> {
            signupAndLogin("student"); create("Before cancellation", 2, "");
            dialogs.answer = false;
            int confirmations = dialogs.confirmations;
            click("base.logout");
            assertEquals(confirmations + 1, dialogs.confirmations);
            assertEquals(ViewModelManager.Screen.BASE, app.navigation.getActiveView());

            dialogs.answer = true;
            create("After cancellation", 3, "");
            click("base.monitoring");
            JTable tasks = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(2, tasks.getRowCount());
            assertEquals("Before cancellation", tasks.getValueAt(0, 0));
            assertEquals("After cancellation", tasks.getValueAt(1, 0));
            assertEquals(1, aiCalls.get());
            assertTrue(dialogs.warnings.isEmpty());
        });
        StudentTaskUser saved = new SqliteUserRepository(database).loadUser(1);
        assertEquals(2, saved.getTasks().size());
        assertEquals("After cancellation", saved.getTask(2).getTitle());
        assertEquals(3, saved.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, database.readNextUserId());
    }
    @Test void overlappingTaskIdsStayPrivateDuringUiMutationsAndAfterRestart() throws Exception {
        edt(() -> {
            signupAndLogin("first"); create("First private task", 3, "20"); click("base.logout");
            signupAndLogin("second"); create("Second private task", 3, "30"); click("base.manage");
            JList<?> tasks = find(app.views, "edit.tasks", JList.class);
            assertEquals(1, tasks.getModel().getSize());
            tasks.setSelectedIndex(0);
            assertEquals("Second private task", find(app.views, "edit.title", JTextField.class).getText());
            text("edit.title", "Second edited"); click("edit.save");
            click("edit.cancel"); click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(1, table.getRowCount()); assertEquals("Second edited", table.getValueAt(0, 0));
            click("monitoring.back"); click("base.manage"); tasks.setSelectedIndex(0);
            int confirmations = dialogs.confirmations;
            click("edit.delete");
            assertEquals(confirmations + 1, dialogs.confirmations);
            assertEquals(0, tasks.getModel().getSize());
            click("edit.cancel"); click("base.monitoring"); assertEquals(0, table.getRowCount());
        });
        SqliteUserRepository users = new SqliteUserRepository(database);
        assertEquals("First private task", users.loadUser(1).getTask(1).getTitle());
        assertEquals(20, users.loadUser(1).getTask(1).getCompletionProgress());
        assertTrue(users.loadUser(2).getTasks().isEmpty());
        assertEquals(2, users.loadUser(2).studentTaskFactory.getNextTaskUniqueId());

        app.close(); AppBuilder restarted = builder(); edt(() -> app = restarted.build());
        edt(() -> {
            click("welcome.login"); text("login.username", "first"); click("login.submit");
            click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(1, table.getRowCount()); assertEquals("First private task", table.getValueAt(0, 0));
            click("monitoring.back"); click("base.logout");
            click("welcome.login"); text("login.username", "second"); click("login.submit");
            click("base.manage"); assertEquals(0, find(app.views, "edit.tasks", JList.class).getModel().getSize());
            click("edit.cancel"); create("Second after restart", 4, "");
            click("base.monitoring");
            assertEquals(1, table.getRowCount()); assertEquals("Second after restart", table.getValueAt(0, 0));
            assertTrue(dialogs.warnings.isEmpty());
        });
        assertEquals("Second after restart", users.loadUser(2).getTask(2).getTitle());
        assertEquals(3, users.loadUser(2).studentTaskFactory.getNextTaskUniqueId());
        assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }
    @Test void cancelingDeleteOrFormDiscardDoesNotChangeTaskDraftOrSelection() throws Exception {
        edt(()->{
            signupAndLogin("student"); create("Keep",3,""); click("base.manage"); find(app.views,"edit.tasks",JList.class).setSelectedIndex(0); text("edit.title","Unsaved");
            dialogs.answer=false; int before=dialogs.confirmations; click("edit.delete");
            assertEquals(before+1,dialogs.confirmations); assertEquals("Unsaved",find(app.views,"edit.title",JTextField.class).getText());
            assertEquals(0,find(app.views,"edit.tasks",JList.class).getSelectedIndex());
            click("edit.cancel"); assertEquals(ViewModelManager.Screen.EDIT_TASK,app.navigation.getActiveView());
            assertEquals("Unsaved",find(app.views,"edit.title",JTextField.class).getText());
        });
        assertEquals("Keep",new SqliteUserRepository(database).loadUser(1).getTask(1).getTitle());
    }
    @Test void confirmedDeletionUpdatesTheExistingManagementListAndStorage() throws Exception {
        edt(()->{signupAndLogin("student"); create("Delete",3,""); click("base.manage"); find(app.views,"edit.tasks",JList.class).setSelectedIndex(0); click("edit.delete");
            assertEquals(0,find(app.views,"edit.tasks",JList.class).getModel().getSize()); assertEquals("",find(app.views,"edit.title",JTextField.class).getText());});
        assertTrue(new SqliteUserRepository(database).loadUser(1).getTasks().isEmpty());
    }
    @Test void failedWriteLeavesTheDraftAndScreenUnchangedThenCanBeRetried() throws Exception {
        edt(()->{signupAndLogin("student"); click("base.create"); text("create.title","Keep draft"); text("create.deadline",LocalDate.now().toString());});
        database.write(connection->{try(var statement=connection.createStatement()){statement.execute("CREATE TRIGGER reject_task BEFORE INSERT ON tasks BEGIN SELECT RAISE(ABORT,'fail'); END");}return null;});
        edt(()->{
            click("create.submit"); assertEquals(ViewModelManager.Screen.CREATE_TASK,app.navigation.getActiveView()); assertEquals("Keep draft",find(app.views,"create.title",JTextField.class).getText());
            assertEquals(java.util.List.of("WARNING: Local-storage failure. Unable to properly save information."),dialogs.warnings);
        });
        assertTrue(new SqliteUserRepository(database).loadUser(1).getTasks().isEmpty());
        database.write(connection->{try(var statement=connection.createStatement()){statement.execute("DROP TRIGGER reject_task");}return null;});
        edt(()->{click("create.submit"); assertEquals("",find(app.views,"create.title",JTextField.class).getText());});
        assertEquals(1,new SqliteUserRepository(database).loadUser(1).getTask(1).getUniqueTaskId());
    }
    @Test void failedMonitoringOpenDoesNotNavigateOrGenerateAi() throws Exception {
        edt(()->signupAndLogin("student"));
        database.write(connection->{try(var statement=connection.createStatement()){statement.execute("DROP TABLE tasks");}return null;});
        edt(()->{click("base.monitoring"); assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView()); assertEquals(0,aiCalls.get());
            assertEquals(java.util.List.of("WARNING: Local-storage failure. Unable to properly display information."),dialogs.warnings);});
    }
    @Test void changingOrderingPreservesSelectionAndPresetRenderingMakesOnlyOneRequest() throws Exception {
        edt(()->{
            signupAndLogin("student"); create("Task",3,""); click("base.monitoring"); assertEquals(1,aiCalls.get());
            click("monitoring.BY_DIFFICULTY_LEVEL"); assertEquals(2,aiCalls.get());
            JComboBox<?> selection=find(app.views,"monitoring.selection",JComboBox.class),ordering=find(app.views,"monitoring.ordering",JComboBox.class);
            assertEquals(SortingStrategy.BY_DIFFICULTY_LEVEL,selection.getSelectedItem());
            ordering.setSelectedItem(SortingStrategy.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY); assertEquals(3,aiCalls.get());
            assertEquals(SortingStrategy.BY_DIFFICULTY_LEVEL,selection.getSelectedItem());
            click("monitoring.back"); click("base.monitoring"); assertEquals(4,aiCalls.get()); assertEquals(SortingStrategy.BY_DUE_DATE,selection.getSelectedItem()); assertEquals(SortingStrategy.BY_DUE_DATE,ordering.getSelectedItem());
        });
    }
    @Test void documentListenersSynchronizeDraftsAndRenderingDoesNotRewriteState() throws Exception {
        edt(()->{
            CreateTaskViewModel model=new CreateTaskViewModel(); AtomicInteger executions=new AtomicInteger();
            CreateTaskView view=new CreateTaskView(model,new CreateTaskController(input->executions.incrementAndGet(),Runnable::run),new ViewModelManager(),dialogs);
            find(view,"create.title",JTextField.class).setText("typed title"); find(view,"create.progress",JTextField.class).setText("1.5");
            assertEquals("typed title",model.getState().draft.title); assertEquals("1.5",model.getState().draft.progress);
            CreateTaskState prior=model.getState(); model.notifyStateChanged(); assertSame(prior,model.getState()); assertEquals(0,executions.get());
            MonitoringViewModel monitoring=new MonitoringViewModel(); AtomicInteger requests=new AtomicInteger();
            MonitoringView monitor=new MonitoringView(monitoring,new MonitoringController(input->requests.incrementAndGet(),Runnable::run),new ViewModelManager());
            monitoring.notifyStateChanged(); monitor.stateChanged(); assertEquals(0,requests.get());
        });
    }
    @Test void productionExecutorRunsTheWholeFlowOffEdtAndPublishesBeforeBecomingIdle() throws Exception {
        app.close();
        AppBuilder builder = new AppBuilder(database)
                .withHolidayApi((country, year) -> {
                    assertFalse(SwingUtilities.isEventDispatchThread());
                    return Set.of();
                })
                .withAiApi(prompt -> {
                    assertFalse(SwingUtilities.isEventDispatchThread());
                    aiCalls.incrementAndGet();
                    return "Study advice";
                })
                .withPromptTemplate("{{tasks}}")
                .withDialogs(dialogs);
        BlockingQueue<Boolean> busy = new LinkedBlockingQueue<>();
        edt(() -> {
            app = builder.build();
            app.navigation.addListener(new ViewModelManager.Listener() {
                public void stateChanged() { assertTrue(SwingUtilities.isEventDispatchThread()); }
                public void warningRaised(String message) { fail(message); }
                public void busyChanged(boolean value) {
                    assertTrue(SwingUtilities.isEventDispatchThread());
                    busy.add(value);
                }
            });
        });
        backgroundAction(busy, () -> {
            click("welcome.signup");
            text("signup.username", "background student");
            click("signup.submit");
        });
        edt(() -> assertEquals(ViewModelManager.Screen.LOGIN, app.navigation.getActiveView()));
        backgroundAction(busy, () -> {
            text("login.username", "background student");
            click("login.submit");
        });
        edt(() -> assertEquals(ViewModelManager.Screen.BASE, app.navigation.getActiveView()));
        backgroundAction(busy, () -> {
            click("base.create");
            text("create.title", "Saved in the background");
            text("create.deadline", LocalDate.now().plusDays(3).toString());
            click("create.submit");
        });
        edt(() -> assertEquals("", find(app.views, "create.title", JTextField.class).getText()));
        backgroundAction(busy, () -> {
            click("create.cancel");
            click("base.monitoring");
        });
        edt(() -> {
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
            assertEquals(1, find(app.views, "monitoring.tasks", JTable.class).getRowCount());
            assertEquals("Study advice", find(app.views, "monitoring.comment", JTextArea.class).getText());
        });
        backgroundAction(busy, () -> { click("monitoring.back"); click("base.manage"); });
        backgroundAction(busy, () -> {
            find(app.views, "edit.tasks", JList.class).setSelectedIndex(0);
            text("edit.title", "Edited in the background"); text("edit.progress", "50"); click("edit.save");
        });
        edt(() -> assertEquals("Edited in the background", find(app.views, "edit.title", JTextField.class).getText()));
        backgroundAction(busy, () -> { click("edit.cancel"); click("base.monitoring"); });
        backgroundAction(busy, () -> click("monitoring.BY_DIFFICULTY_LEVEL"));
        edt(() -> assertEquals("Edited in the background", find(app.views, "monitoring.tasks", JTable.class).getValueAt(0, 0)));
        backgroundAction(busy, () -> { click("monitoring.back"); click("base.manage"); });
        backgroundAction(busy, () -> {
            find(app.views, "edit.tasks", JList.class).setSelectedIndex(0); click("edit.delete");
        });
        edt(() -> assertEquals(0, find(app.views, "edit.tasks", JList.class).getModel().getSize()));
        backgroundAction(busy, () -> { click("edit.cancel"); click("base.monitoring"); });
        edt(() -> assertEquals(0, find(app.views, "monitoring.tasks", JTable.class).getRowCount()));
        backgroundAction(busy, () -> {
            click("monitoring.back");
            click("base.logout");
        });
        edt(() -> {
            assertEquals(ViewModelManager.Screen.WELCOME, app.navigation.getActiveView());
            assertEquals(0, find(app.views, "monitoring.tasks", JTable.class).getRowCount());
            assertEquals("", find(app.views, "monitoring.comment", JTextArea.class).getText());
        });
        assertEquals(4, aiCalls.get());
        assertTrue(new SqliteUserRepository(database).loadUser(1).getTasks().isEmpty());
        assertEquals(2, new SqliteUserRepository(database).loadUser(1).studentTaskFactory.getNextTaskUniqueId());
    }
    void backgroundAction(BlockingQueue<Boolean> busy, Runnable action) throws Exception {
        edt(action);
        assertEquals(Boolean.TRUE, busy.poll(5, TimeUnit.SECONDS));
        assertEquals(Boolean.FALSE, busy.poll(5, TimeUnit.SECONDS));
    }
    @ParameterizedTest @CsvSource({
        "signup, true", "signup, false", "login, true", "login, false",
        "create, true", "create, false", "edit, true", "edit, false"})
    void formCancellationConfirmsOnceAndDiscardsOnlyWhenConfirmed(String form, boolean confirm) throws Exception {
        edt(() -> {
            if (form.equals("signup") || form.equals("login")) {
                click("welcome." + form);
                text(form + ".username", "Unsaved"); text(form + ".password", "secret");
            } else {
                signupAndLogin("student");
                if (form.equals("edit")) {
                    create("Saved", 3, ""); click("base.manage");
                    find(app.views, "edit.tasks", JList.class).setSelectedIndex(0);
                } else click("base.create");
                text(form + ".title", "Unsaved");
            }
            ViewModelManager.Screen before = app.navigation.getActiveView();
            int confirmations = dialogs.confirmations;
            dialogs.answer = confirm;
            click(form + ".cancel");
            assertEquals(confirmations + 1, dialogs.confirmations);
            String field = form + (form.equals("login") || form.equals("signup") ? ".username" : ".title");
            assertEquals(confirm ? "" : "Unsaved", find(app.views, field, JTextComponent.class).getText());
            ViewModelManager.Screen destination = form.equals("login") || form.equals("signup")
                    ? ViewModelManager.Screen.WELCOME : ViewModelManager.Screen.BASE;
            assertEquals(confirm ? destination : before, app.navigation.getActiveView());
        });
        if (form.equals("signup")) assertNull(new SqliteUserRepository(database).findByUsername("Unsaved"));
        if (form.equals("create")) assertTrue(new SqliteUserRepository(database).loadUser(1).getTasks().isEmpty());
        if (form.equals("edit")) assertEquals("Saved", new SqliteUserRepository(database).loadUser(1).getTask(1).getTitle());
    }

    @Test void signupCountryAndDuplicateUsernameAndLoginErrorsRenderWithoutLosingCredentials() throws Exception {
        edt(() -> {
            click("welcome.signup"); text("signup.username", "student"); text("signup.password", "secret");
            JComboBox<?> country = find(app.views, "signup.country", JComboBox.class);
            country.setSelectedItem(null); click("signup.submit");
            assertMessage("Select a country.");
            assertEquals(ViewModelManager.Screen.SIGN_UP, app.navigation.getActiveView());
            assertEquals("student", find(app.views, "signup.username", JTextField.class).getText());
            country.setSelectedItem(Country.US); click("signup.submit");
            assertEquals(ViewModelManager.Screen.LOGIN, app.navigation.getActiveView());
            text("login.username", "student"); text("login.password", "wrong"); click("login.submit");
            assertMessage("Invalid username or password.");
            assertEquals("wrong", new String(find(app.views, "login.password", JPasswordField.class).getPassword()));
            click("login.cancel"); click("welcome.signup");
            text("signup.username", "student"); text("signup.password", "other"); click("signup.submit");
            assertMessage("Username already exists.");
            assertEquals(ViewModelManager.Screen.SIGN_UP, app.navigation.getActiveView());
        });
        assertEquals(Country.US, new SqliteUserRepository(database).loadUser(1).getCountryCode());
        assertEquals("secret", new SqliteUserRepository(database).loadUser(1).getPassword());
        assertEquals(2, database.readNextUserId());
    }

    @ParameterizedTest @CsvSource({
        "create, title, '', Title must not be empty.",
        "create, deadline, invalid, Deadline must be a valid date",
        "create, hours, NaN, Estimated hours must be finite",
        "create, hours, 0, Estimated hours must be finite",
        "create, progress, 0.5, Progress must be an integer",
        "create, progress, 256, Progress must be an integer",
        "edit, title, '', Title must not be empty.",
        "edit, deadline, invalid, Deadline must be a valid date",
        "edit, hours, '', Estimated hours must be finite",
        "edit, progress, '', Progress must be an integer",
        "edit, progress, 101, Progress must be an integer",
        "edit, progress, 0.5, Progress must be an integer"})
    void invalidTaskFieldsRenderErrorsAndKeepDraftsAndStoredTasks(String form, String field,
            String value, String message) throws Exception {
        edt(() -> {
            signupAndLogin("student");
            if (form.equals("edit")) {
                create("Original", 3, "30"); click("base.manage");
                find(app.views, "edit.tasks", JList.class).setSelectedIndex(0);
            } else {
                click("base.create"); text("create.title", "Draft");
                text("create.deadline", today.plusDays(3).toString());
            }
            text(form + "." + field, value);
            click(form.equals("edit") ? "edit.save" : "create.submit");
            assertMessage(message);
            assertEquals(value, find(app.views, form + "." + field, JTextComponent.class).getText());
            assertEquals(form.equals("edit") ? ViewModelManager.Screen.EDIT_TASK : ViewModelManager.Screen.CREATE_TASK,
                    app.navigation.getActiveView());
            assertTrue(dialogs.warnings.isEmpty());
        });
        StudentTaskUser saved = new SqliteUserRepository(database).loadUser(1);
        if (form.equals("edit")) {
            assertEquals("Original", saved.getTask(1).getTitle());
            assertEquals(30, saved.getTask(1).getCompletionProgress());
            assertEquals(2, saved.studentTaskFactory.getNextTaskUniqueId());
        } else {
            assertTrue(saved.getTasks().isEmpty());
            assertEquals(1, saved.studentTaskFactory.getNextTaskUniqueId());
        }
    }

    @Test void editingEveryFieldAndMarkingCompletedRefreshesMonitoringAndPersists() throws Exception {
        edt(() -> {
            signupAndLogin("student"); create("Original", 2, ""); click("base.manage");
            find(app.views, "edit.tasks", JList.class).setSelectedIndex(0);
            text("edit.title", "Updated"); text("edit.description", "Updated details");
            text("edit.deadline", today.plusDays(4).toString()); text("edit.hours", "12.5"); text("edit.progress", "40");
            find(app.views, "edit.difficulty", JComboBox.class).setSelectedItem(DifficultyLevel.DIFFICULT);
            click("edit.save"); assertMessage("Task saved successfully.");
            assertEquals("Updated", find(app.views, "edit.title", JTextField.class).getText());
            click("edit.cancel"); click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(1, table.getRowCount());
            assertEquals("Updated", table.getValueAt(0, 0));
            assertEquals("Updated details", table.getValueAt(0, 1));
            assertEquals(today.plusDays(4), table.getValueAt(0, 2));
            assertEquals(12.5, table.getValueAt(0, 3));
            assertEquals("40%", table.getValueAt(0, 4));
            assertEquals("Difficult", table.getValueAt(0, 5));
            assertEquals("2.5", table.getValueAt(0, 6));
            click("monitoring.back"); click("base.manage");
            find(app.views, "edit.tasks", JList.class).setSelectedIndex(0); click("edit.complete");
            assertEquals("100", find(app.views, "edit.progress", JTextField.class).getText());
            click("edit.cancel"); click("base.monitoring"); assertEquals(0, table.getRowCount());
            click("monitoring.back"); click("base.manage");
            assertEquals(1, find(app.views, "edit.tasks", JList.class).getModel().getSize());
        });
        StudentTask saved = new SqliteUserRepository(database).loadUser(1).getTask(1);
        assertEquals("Updated", saved.getTitle()); assertEquals("Updated details", saved.getDescription());
        assertEquals(12.5, saved.getEstimatedHoursToCompleteTask());
        assertEquals(100, saved.getCompletionProgress()); assertEquals(DifficultyLevel.DIFFICULT, saved.getDifficultyLevel());
    }

    @ParameterizedTest @CsvSource({
        "signup, users", "login, users", "login, app_meta", "login, tasks", "create, tasks",
        "load, tasks", "edit, tasks", "delete, tasks", "open, tasks", "update, tasks",
        "cache, holiday_years", "cache, holiday_dates"})
    void readFailuresPreserveAllRenderedViewsAndDoNotGenerateAi(String action, String table) throws Exception {
        edt(() -> prepareAction(action));
        final List<String> before = new ArrayList<>();
        edt(() -> snapshot(app.views, before));
        int calls = aiCalls.get();
        ViewModelManager.Screen screen = app.navigation.getActiveView();
        sql("ALTER TABLE " + table + " RENAME TO unavailable_table");
        edt(() -> {
            click(actionButton(action));
            assertEquals(List.of("WARNING: Local-storage failure. Unable to properly display information."), dialogs.warnings);
            List<String> after = new ArrayList<>(); snapshot(app.views, after);
            assertEquals(before, after);
            assertEquals(screen, app.navigation.getActiveView());
            assertEquals(calls, aiCalls.get());
        });
        sql("ALTER TABLE unavailable_table RENAME TO " + table);
    }

    @ParameterizedTest @CsvSource({
        "signup, INSERT, users, false", "signup, INSERT, users, true",
        "signup, UPDATE, app_meta, false", "signup, UPDATE, app_meta, true",
        "create, INSERT, tasks, false", "create, INSERT, tasks, true",
        "create, UPDATE, users, false", "create, UPDATE, users, true",
        "edit, UPDATE, tasks, false", "edit, UPDATE, tasks, true",
        "delete, DELETE, tasks, false", "delete, DELETE, tasks, true"})
    void failedWritesPreserveEveryRenderedViewAndAllowRetry(String action, String event, String table,
            boolean atCommit) throws Exception {
        edt(() -> prepareAction(action));
        List<String> before = new ArrayList<>(); edt(() -> snapshot(app.views, before));
        ViewModelManager.Screen screen = app.navigation.getActiveView();
        rejectWrite(event, table, atCommit);
        edt(() -> {
            click(actionButton(action));
            List<String> after = new ArrayList<>(); snapshot(app.views, after);
            assertEquals(before, after);
            assertEquals(screen, app.navigation.getActiveView());
            assertEquals(List.of("WARNING: Local-storage failure. Unable to properly save information."), dialogs.warnings);
        });
        SqliteUserRepository users = new SqliteUserRepository(database);
        if (action.equals("signup")) {
            assertNull(users.findByUsername("student")); assertEquals(1, database.readNextUserId());
        } else {
            assertEquals("Original", users.loadUser(1).getTask(1).getTitle());
            assertEquals(2, users.loadUser(1).studentTaskFactory.getNextTaskUniqueId());
        }
        sql("DROP TRIGGER reject_write"); dialogs.warnings.clear();
        edt(() -> click(actionButton(action)));
        assertTrue(dialogs.warnings.isEmpty());
        switch (action) {
            case "signup": assertEquals(1, users.findByUsername("student").userId); break;
            case "create": assertEquals("Unsaved", users.loadUser(1).getTask(2).getTitle()); break;
            case "edit": assertEquals("Unsaved", users.loadUser(1).getTask(1).getTitle()); break;
            default: assertTrue(users.loadUser(1).getTasks().isEmpty());
        }
    }

    void prepareAction(String action) {
        if (action.equals("signup")) {
            click("welcome.signup"); text("signup.username", "student"); return;
        }
        signupAndLogin("student"); create("Original", 3, "30");
        switch (action) {
            case "login":
                click("base.logout"); click("welcome.login"); text("login.username", "student"); break;
            case "create":
                click("base.create"); text("create.title", "Unsaved"); text("create.deadline", today.plusDays(3).toString()); break;
            case "edit":
            case "delete":
                click("base.manage"); find(app.views, "edit.tasks", JList.class).setSelectedIndex(0);
                text("edit.title", "Unsaved"); break;
            case "update":
            case "cache": click("base.monitoring"); break;
            default: break;
        }
    }

    String actionButton(String action) {
        switch (action) {
            case "signup": return "signup.submit";
            case "login": return "login.submit";
            case "create": return "create.submit";
            case "load": return "base.manage";
            case "edit": return "edit.save";
            case "delete": return "edit.delete";
            case "open": return "base.monitoring";
            default: return "monitoring.BY_DUE_DATE";
        }
    }

    void sql(String sql) {
        database.write(connection -> { try (var statement = connection.createStatement()) { statement.execute(sql); } return null; });
    }

    void rejectWrite(String event, String table, boolean atCommit) {
        if (atCommit) {
            // Statements succeed; the real SQLite COMMIT rejects this deferred foreign key.
            sql("CREATE TABLE commit_failure (missing_user_id INTEGER REFERENCES users(user_id)"
                    + " DEFERRABLE INITIALLY DEFERRED)");
            sql("CREATE TRIGGER reject_write AFTER " + event + " ON " + table
                    + " BEGIN INSERT INTO commit_failure VALUES(-1); END");
        } else {
            sql("CREATE TRIGGER reject_write BEFORE " + event + " ON " + table
                    + " BEGIN SELECT RAISE(ABORT, 'integration failure'); END");
        }
    }

    void createDetailed(String title, int days, String hours, String progress, DifficultyLevel difficulty) {
        click("base.create"); text("create.title", title); text("create.description", title + " details");
        text("create.deadline", today.plusDays(days).toString()); text("create.hours", hours); text("create.progress", progress);
        find(app.views, "create.difficulty", JComboBox.class).setSelectedItem(difficulty);
        click("create.submit"); assertMessage("Task created successfully."); click("create.cancel");
    }

    @ParameterizedTest @CsvSource({
        "BY_DUE_DATE, BY_DUE_DATE, A B C",
        "BY_DUE_DATE, BY_DIFFICULTY_LEVEL, C B A",
        "BY_DUE_DATE, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, A B C",
        "BY_DIFFICULTY_LEVEL, BY_DUE_DATE, B C D",
        "BY_DIFFICULTY_LEVEL, BY_DIFFICULTY_LEVEL, C D B",
        "BY_DIFFICULTY_LEVEL, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, B C D",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_DUE_DATE, A B E",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_DIFFICULTY_LEVEL, B A E",
        "BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, BY_SUGGESTED_HOURS_TO_WORK_PER_DAY, A E B"})
    void independentUiChoicesRenderTheExpectedRowsAndAiOrder(SortingStrategy selection,
            SortingStrategy ordering, String expected) throws Exception {
        edt(() -> {
            signupAndLogin("student");
            createDetailed("Overdue later", 0, "1", "0", DifficultyLevel.EASY);
            createDetailed("Overdue earlier", -1, "99", "0", DifficultyLevel.DIFFICULT);
            createDetailed("A", 1, "1", "0", DifficultyLevel.EASY);
            createDetailed("B", 2, "8", "0", DifficultyLevel.AVERAGE);
            createDetailed("C", 3, "12", "0", DifficultyLevel.DIFFICULT);
            createDetailed("D", 4, "3", "0", DifficultyLevel.DIFFICULT);
            createDetailed("E", 5, "40", "0", DifficultyLevel.EASY);
            createDetailed("Completed", 1, "100", "100", DifficultyLevel.DIFFICULT);
            click("base.monitoring");
            JComboBox<?> select = find(app.views, "monitoring.selection", JComboBox.class);
            JComboBox<?> order = find(app.views, "monitoring.ordering", JComboBox.class);
            select.setSelectedItem(selection); order.setSelectedItem(ordering);
            assertEquals(selection, select.getSelectedItem()); assertEquals(ordering, order.getSelectedItem());
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            List<String> titles = new ArrayList<>();
            for (int row = 0; row < table.getRowCount(); row++) titles.add(table.getValueAt(row, 0).toString());
            List<String> expectedTitles = new ArrayList<>(List.of("Overdue earlier", "Overdue later"));
            expectedTitles.addAll(java.util.Arrays.asList(expected.split(" ")));
            assertEquals(expectedTitles, titles);
            assertEquals("OVERDUE", table.getValueAt(0, 6));
            assertTrue(table.getValueAt(1, 7).toString().contains("OVERDUE"));
            String prompt = prompts.get(prompts.size() - 1);
            int previous = -1;
            for (String title : expectedTitles) {
                int index = prompt.indexOf("Title: " + title + ";");
                assertTrue(index > previous); previous = index;
            }
            assertFalse(prompt.contains("Title: Completed;"));
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
        });
    }

    @ParameterizedTest @EnumSource(SortingStrategy.class)
    void workloadLabelsHolidayWarningsAndDecimalFormattingRenderInEveryPreset(SortingStrategy strategy) throws Exception {
        holidayApi = (country, year) -> Set.of(today, today.plusDays(3));
        edt(() -> {
            signupAndLogin("student");
            createDetailed("Overdue", 0, "1", "0", DifficultyLevel.EASY);
            createDetailed("Urgent", 1, "1", "0", DifficultyLevel.EASY);
            createDetailed("Half up", 3, "2.5", "0", DifficultyLevel.EASY);
            createDetailed("Trailing zero", 4, "12", "50", DifficultyLevel.EASY);
            click("base.monitoring"); int before = aiCalls.get(); click("monitoring." + strategy.name());
            assertEquals(before + 1, aiCalls.get(), "Rendering a preset must not dispatch duplicate requests");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            java.util.Map<String, String> hours = new java.util.HashMap<>(), warnings = new java.util.HashMap<>();
            for (int row = 0; row < table.getRowCount(); row++) {
                hours.put(table.getValueAt(row, 0).toString(), table.getValueAt(row, 6).toString());
                warnings.put(table.getValueAt(row, 0).toString(), table.getValueAt(row, 7).toString());
            }
            assertEquals("OVERDUE", hours.get("Overdue")); assertEquals("URGENT", hours.get("Urgent"));
            assertEquals("1.3", hours.get("Half up")); assertEquals("2.0", hours.get("Trailing zero"));
            assertTrue(warnings.get("Overdue").contains("Public holiday"));
            assertTrue(warnings.get("Half up").contains("Public holiday"));
        });
    }

    @Test void tomorrowWorkloadTiesRenderThreeUrgentTasksInCaseInsensitiveTitleOrder() throws Exception {
        edt(() -> {
            signupAndLogin("student");
            createDetailed("Zebra", 1, "1000", "0", DifficultyLevel.DIFFICULT);
            createDetailed("beta", 1, "0.1", "99", DifficultyLevel.EASY);
            createDetailed("Alpha", 1, "1", "50", DifficultyLevel.AVERAGE);
            createDetailed("gamma", 1, "3", "0", DifficultyLevel.EASY);
            createDetailed("Later massive workload", 2, Double.toString(Double.MAX_VALUE), "0", DifficultyLevel.DIFFICULT);
            createDetailed("Completed tomorrow", 1, "1000", "100", DifficultyLevel.DIFFICULT);
            click("base.monitoring");
            click("monitoring.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY");

            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(3, table.getRowCount());
            List<String> expected = List.of("Alpha", "beta", "gamma");
            for (int row = 0; row < expected.size(); row++) {
                assertEquals(expected.get(row), table.getValueAt(row, 0));
                assertEquals("URGENT", table.getValueAt(row, 6));
            }
            assertEquals(2, aiCalls.get());
        });
    }

    @Test void workloadSelectionUsesExactValuesDespiteIdenticalRenderedHours() throws Exception {
        edt(() -> {
            signupAndLogin("student");
            createDetailed("A lower", 2, "1.21", "0", DifficultyLevel.EASY);
            createDetailed("Z higher", 2, "1.24", "0", DifficultyLevel.EASY);
            createDetailed("Z earlier equal", 3, "2.48", "0", DifficultyLevel.EASY);
            createDetailed("Alpha later equal", 4, "3.72", "0", DifficultyLevel.EASY);
            click("base.monitoring"); click("monitoring.BY_SUGGESTED_HOURS_TO_WORK_PER_DAY");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            List<String> expected = List.of("Z higher", "Z earlier equal", "Alpha later equal");
            assertEquals(expected.size(), table.getRowCount());
            for (int row = 0; row < expected.size(); row++) {
                assertEquals(expected.get(row), table.getValueAt(row, 0));
                assertEquals("1.2", table.getValueAt(row, 6));
            }
            assertEquals(2, aiCalls.get());
            assertTrue(dialogs.warnings.isEmpty());
        });
    }

    @Test void midnightDoesNotRefreshRenderedTasksWarningsOrAiUntilReopening() throws Exception {
        app.close();
        MutableClock time = new MutableClock(clock);
        clock = time;
        AppBuilder rebuilt = builder();
        edt(() -> app = rebuilt.build());
        holidayApi = (country, year) -> { throw new ApiFailure("offline"); };
        aiApi = prompt -> "Advice " + aiCalls.get();
        List<String> before = new ArrayList<>();
        edt(() -> {
            signupAndLogin("student");
            createDetailed("Becomes overdue", 1, "10", "0", DifficultyLevel.EASY);
            createDetailed("Becomes urgent", 2, "2", "0", DifficultyLevel.EASY);
            click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals("URGENT", table.getValueAt(0, 6));
            assertEquals("2.0", table.getValueAt(1, 6));
            snapshot(app.views, before);
        });

        time.setInstant(today.plusDays(1).atStartOfDay(clock.getZone()).toInstant());

        edt(() -> {
            app.navigation.notifyStateChanged();
            List<String> after = new ArrayList<>();
            snapshot(app.views, after);
            assertEquals(before, after);
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
            assertEquals(1, aiCalls.get());
            assertEquals(1, holidayRequests.size());
            assertEquals(List.of("Unable to Retrieve Holiday Data."), dialogs.warnings);

            // Reopening uses due-date defaults, avoiding the deferred comparator date limitation.
            click("monitoring.back");
            click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals("OVERDUE", table.getValueAt(0, 6));
            assertEquals("URGENT", table.getValueAt(1, 6));
            assertEquals("Advice 2", find(app.views, "monitoring.comment", JTextArea.class).getText());
            assertEquals(2, aiCalls.get());
            assertEquals(2, holidayRequests.size());
            assertEquals(List.of("Unable to Retrieve Holiday Data.", "Unable to Retrieve Holiday Data."), dialogs.warnings);
        });
    }

    @ParameterizedTest @ValueSource(strings = {"holiday", "ai", "both"})
    void apiFailuresKeepTasksVisibleAndDisplayRequiredWarningsOnEachRequest(String failure) throws Exception {
        if (!failure.equals("ai")) holidayApi = (country, year) -> { throw new ApiFailure("offline"); };
        if (!failure.equals("holiday")) aiApi = prompt -> { throw new ApiFailure("offline"); };
        edt(() -> {
            signupAndLogin("student"); create("Task", 2, ""); click("base.monitoring");
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(1, table.getRowCount()); assertEquals("Task", table.getValueAt(0, 0));
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
            if (!failure.equals("holiday")) assertEquals("Error: Could not retrieve comments from AI.",
                    find(app.views, "monitoring.comment", JTextArea.class).getText());
            if (!failure.equals("ai")) {
                assertTrue(table.getValueAt(0, 7).toString().contains("Holiday data unavailable"));
                assertEquals(List.of("Unable to Retrieve Holiday Data."), dialogs.warnings);
            } else assertTrue(dialogs.warnings.isEmpty());
            click("monitoring.BY_DIFFICULTY_LEVEL"); assertEquals(2, aiCalls.get());
            assertEquals(failure.equals("ai") ? 0 : 2, dialogs.warnings.size());
        });
    }

    @ParameterizedTest @CsvSource({
        "holiday_years, false", "holiday_years, true", "holiday_dates, false", "holiday_dates, true"})
    void holidayCacheWriteFailureRetainsPreviousRenderedResultAndDoesNotCallAi(String table,
            boolean atCommit) throws Exception {
        edt(() -> prepareAction("cache"));
        sql("DELETE FROM holiday_years");
        holidayApi = (country, year) -> Set.of(today.plusDays(3));
        rejectWrite("INSERT", table, atCommit);
        int beforeAi = aiCalls.get();
        List<String> before = new ArrayList<>(); edt(() -> snapshot(app.views, before));
        edt(() -> {
            click("monitoring.BY_DUE_DATE");
            List<String> after = new ArrayList<>(); snapshot(app.views, after);
            assertEquals(before, after);
            assertEquals(beforeAi, aiCalls.get());
            assertEquals(List.of("WARNING: Local-storage failure. Unable to properly save information."), dialogs.warnings);
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
        });
        assertTrue(new SqliteHolidayCache(database).findCountryYears(Country.CA, Set.of(today.plusDays(3).getYear())).isEmpty());
        sql("DROP TRIGGER reject_write");
        dialogs.warnings.clear();
        edt(() -> {
            click("monitoring.BY_DUE_DATE");
            assertEquals(beforeAi + 1, aiCalls.get());
            assertTrue(dialogs.warnings.isEmpty());
            assertTrue(find(app.views, "monitoring.tasks", JTable.class).getValueAt(0, 7).toString().contains("Public holiday"));
        });
        assertEquals(Set.of(today.plusDays(3)), new SqliteHolidayCache(database)
                .findCountryYears(Country.CA, Set.of(today.plusDays(3).getYear())).get(today.plusDays(3).getYear()));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void multiYearHolidayFailureKeepsBaseAndCachedResultsUntilTheWholeBatchCommits(boolean atCommit) throws Exception {
        LocalDate cached = LocalDate.of(today.getYear() + 1, 1, 1);
        LocalDate first = cached.plusYears(1), second = cached.plusYears(2);
        holidayApi = (country, year) -> Set.of(LocalDate.of(year, 1, 1));
        edt(() -> {
            signupAndLogin("student");
            create("Cached", (int) java.time.temporal.ChronoUnit.DAYS.between(today, cached), "");
            click("base.monitoring"); click("monitoring.back");
            create("First missing", (int) java.time.temporal.ChronoUnit.DAYS.between(today, first), "");
            create("Second missing", (int) java.time.temporal.ChronoUnit.DAYS.between(today, second), "");
        });
        List<String> before = new ArrayList<>(); edt(() -> snapshot(app.views, before));
        int beforeAi = aiCalls.get();
        if (atCommit) {
            sql("CREATE TABLE commit_failure (missing_user_id INTEGER REFERENCES users(user_id)"
                    + " DEFERRABLE INITIALLY DEFERRED)");
            sql("CREATE TRIGGER reject_write AFTER INSERT ON holiday_years WHEN NEW.year=" + second.getYear()
                    + " BEGIN INSERT INTO commit_failure VALUES(-1); END");
        } else {
            sql("CREATE TRIGGER reject_write BEFORE INSERT ON holiday_years WHEN NEW.year=" + second.getYear()
                    + " BEGIN SELECT RAISE(ABORT, 'second year'); END");
        }
        edt(() -> {
            click("base.monitoring");
            List<String> after = new ArrayList<>(); snapshot(app.views, after);
            assertEquals(before, after);
            assertEquals(ViewModelManager.Screen.BASE, app.navigation.getActiveView());
            assertEquals(beforeAi, aiCalls.get());
            assertEquals(List.of("WARNING: Local-storage failure. Unable to properly save information."), dialogs.warnings);
        });
        SqliteHolidayCache cache = new SqliteHolidayCache(database);
        Set<Integer> years = Set.of(cached.getYear(), first.getYear(), second.getYear());
        assertEquals(java.util.Map.of(cached.getYear(), Set.of(cached)), cache.findCountryYears(Country.CA, years));
        assertEquals(List.of("CA/" + cached.getYear(), "CA/" + first.getYear(), "CA/" + second.getYear()), holidayRequests);

        sql("DROP TRIGGER reject_write"); dialogs.warnings.clear();
        edt(() -> {
            click("base.monitoring");
            assertEquals(ViewModelManager.Screen.MONITORING, app.navigation.getActiveView());
            JTable table = find(app.views, "monitoring.tasks", JTable.class);
            assertEquals(3, table.getRowCount());
            List<String> expected = List.of("Cached", "First missing", "Second missing");
            for (int row = 0; row < expected.size(); row++) {
                assertEquals(expected.get(row), table.getValueAt(row, 0));
                assertTrue(table.getValueAt(row, 7).toString().contains("Public holiday"));
            }
            assertEquals(beforeAi + 1, aiCalls.get());
            assertTrue(dialogs.warnings.isEmpty());
        });
        assertEquals(java.util.Map.of(cached.getYear(), Set.of(cached), first.getYear(), Set.of(first),
                second.getYear(), Set.of(second)), cache.findCountryYears(Country.CA, years));
        assertEquals(List.of("CA/" + cached.getYear(), "CA/" + first.getYear(), "CA/" + second.getYear(),
                "CA/" + first.getYear(), "CA/" + second.getYear()), holidayRequests);
    }

    @Test void rebuildingApplicationRestoresCountryTaskCountersAndHolidayCache() throws Exception {
        holidayApi = (country, year) -> Set.of(today.plusDays(3));
        edt(() -> {
            click("welcome.signup"); text("signup.username", "student");
            find(app.views, "signup.country", JComboBox.class).setSelectedItem(Country.US); click("signup.submit");
            text("login.username", "student"); click("login.submit"); create("Saved", 3, "40"); click("base.monitoring");
            assertTrue(find(app.views, "monitoring.tasks", JTable.class).getValueAt(0, 7).toString().contains("Public holiday"));
        });
        app.close(); AppBuilder restarted = builder(); edt(() -> app = restarted.build());
        edt(() -> {
            click("welcome.login"); text("login.username", "student"); click("login.submit"); click("base.monitoring");
            assertEquals("Saved", find(app.views, "monitoring.tasks", JTable.class).getValueAt(0, 0));
            assertTrue(find(app.views, "monitoring.tasks", JTable.class).getValueAt(0, 7).toString().contains("Public holiday"));
            click("monitoring.back"); create("Next", 4, "");
        });
        assertEquals(List.of("US/" + today.plusDays(3).getYear()), holidayRequests);
        StudentTaskUser restored = new SqliteUserRepository(database).loadUser(1);
        assertEquals(Country.US, restored.getCountryCode()); assertEquals("Next", restored.getTask(2).getTitle());
        assertEquals(3, restored.studentTaskFactory.getNextTaskUniqueId());
    }

    void assertMessage(String message) { assertTrue(visibleMessage(app.views, message), "Missing visible message: " + message); }
    static boolean visibleMessage(Container root, String message) {
        for (Component component : root.getComponents()) {
            if (!component.isVisible()) continue;
            if (component instanceof JTextComponent && ((JTextComponent) component).getText().contains(message)) return true;
            if (component instanceof Container && visibleMessage((Container) component, message)) return true;
        }
        return false;
    }
    static void snapshot(Container root, List<String> values) {
        for (Component component : root.getComponents()) {
            if (component.getName() != null) values.add(component.getName() + ":visible="
                    + component.isVisible() + ":enabled=" + component.isEnabled());
            if (component instanceof JTextComponent) values.add(component.getName() + ":" + ((JTextComponent) component).getText());
            else if (component instanceof JLabel) values.add("label:" + ((JLabel) component).getText());
            else if (component instanceof JComboBox) values.add(component.getName() + ":" + ((JComboBox<?>) component).getSelectedItem());
            else if (component instanceof JList) {
                JList<?> list = (JList<?>) component;
                values.add(component.getName() + ":selection=" + list.getSelectedIndex());
                for (int index = 0; index < list.getModel().getSize(); index++) values.add(list.getModel().getElementAt(index).toString());
            } else if (component instanceof JTable) {
                JTable table = (JTable) component;
                values.add(component.getName() + ":rows=" + table.getRowCount() + ":columns="
                        + table.getColumnCount() + ":selection=" + table.getSelectedRow());
                for (int row = 0; row < table.getRowCount(); row++) for (int column = 0; column < table.getColumnCount(); column++)
                    values.add(String.valueOf(table.getValueAt(row, column)));
            }
            if (component instanceof Container) snapshot((Container) component, values);
        }
    }
    @Test void renderRepresentativeScreensToBuildArtifacts() throws Exception {
        edt(()->{
            try {
                signupAndLogin("student"); click("base.create"); text("create.title","Prepare literature review"); text("create.description","Read the assigned papers and draft an outline."); text("create.deadline",LocalDate.now().plusDays(3).toString());
                preview("create-task"); click("create.submit"); click("create.cancel");
                create("Finish overdue problem set",0,""); create("Prepare tomorrow's presentation",1,""); click("base.manage"); find(app.views,"edit.tasks",JList.class).setSelectedIndex(0); preview("manage-tasks"); click("edit.cancel");
                click("base.monitoring"); preview("monitoring");
            } catch(Exception failure){throw new IllegalStateException(failure);}
        });
    }
    void preview(String name) throws Exception {
        app.views.setSize(1180,760); layout(app.views);
        BufferedImage image=new BufferedImage(1180,760,BufferedImage.TYPE_INT_RGB); Graphics2D graphics=image.createGraphics();
        try{app.views.printAll(graphics);}finally{graphics.dispose();}
        Path directory=Path.of(System.getProperty("basedir"),"target","ui-previews"); Files.createDirectories(directory); ImageIO.write(image,"png",directory.resolve(name+".png").toFile());
    }
    static void layout(Container container){container.doLayout(); for(Component component:container.getComponents())if(component instanceof Container)layout((Container)component);}
    static <T extends Component> T find(Container root,String name,Class<T> type){
        for(Component component:root.getComponents()){
            if(name.equals(component.getName()) && type.isInstance(component))return type.cast(component);
            if(component instanceof Container){T found=search((Container)component,name,type);if(found!=null)return found;}
        }
        throw new AssertionError("Missing component "+name);
    }
    static <T extends Component> T search(Container root,String name,Class<T> type){
        for(Component component:root.getComponents()){
            if(name.equals(component.getName()) && type.isInstance(component))return type.cast(component);
            if(component instanceof Container){T found=search((Container)component,name,type);if(found!=null)return found;}
        }
        return null;
    }
}
