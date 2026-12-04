package view;
import app.AppBuilder;
import entity.*;
import frameworks_drivers.persistence.*;
import interface_adapter.*;
import interface_adapter.create_task.*;
import interface_adapter.monitoring.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import support.FakeDialogs;
import use_case.common.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class SwingFlowsTest {
    @TempDir Path temp;
    SqliteDatabase database; AppBuilder.Application app; FakeDialogs dialogs; AtomicInteger aiCalls;
    @BeforeEach void setup() throws Exception {
        database=new SqliteDatabase("jdbc:sqlite:"+temp.resolve("planner.db")); database.initialize(); dialogs=new FakeDialogs(); aiCalls=new AtomicInteger();
        AppBuilder builder=new AppBuilder(database).withHolidayApi((country,year)->Set.of())
            .withAiApi(prompt->{aiCalls.incrementAndGet(); return "Work through the displayed tasks in order.";})
            .withPromptTemplate("Tasks in order:\n{{tasks}}").withActions(Runnable::run).withDialogs(dialogs);
        edt(()->app=builder.build());
    }
    @AfterEach void close(){app.close();}
    void edt(Runnable action) throws Exception {SwingUtilities.invokeAndWait(action);}
    void click(String name){find(app.views,name,JButton.class).doClick();}
    void text(String name,String value){find(app.views,name,JTextComponent.class).setText(value);}
    void signupAndLogin(String name){
        click("welcome.signup"); text("signup.username",name); text("signup.password",""); click("signup.submit");
        assertEquals(ViewModelManager.Screen.LOGIN,app.navigation.getActiveView()); text("login.username",name); text("login.password",""); click("login.submit");
        assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
    }
    void create(String title,int days,String progress){
        click("base.create"); text("create.title",title); text("create.description","A study task"); text("create.deadline",LocalDate.now().plusDays(days).toString());
        text("create.hours",""); text("create.progress",progress); click("create.submit"); click("create.cancel");
        assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
    }
    @Test void completeApplicationFlowHandlesCompletedTasksAndAccountSwitching() throws Exception {
        edt(()->{
            signupAndLogin("first"); create("Completed",3,"100"); click("base.monitoring");
            assertEquals(0,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); assertEquals(1,aiCalls.get()); click("monitoring.back");
            click("base.manage"); JList<?> tasks=find(app.views,"edit.tasks",JList.class); assertEquals(1,tasks.getModel().getSize()); tasks.setSelectedIndex(0);
            text("edit.progress","50"); click("edit.save"); click("edit.cancel"); click("base.monitoring");
            assertEquals(1,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); click("monitoring.back");
            int before=dialogs.confirmations; dialogs.answer=false; click("base.logout");
            assertEquals(before+1,dialogs.confirmations); assertEquals(ViewModelManager.Screen.BASE,app.navigation.getActiveView());
            dialogs.answer=true; before=dialogs.confirmations; click("base.logout");
            assertEquals(before+1,dialogs.confirmations); assertEquals(ViewModelManager.Screen.WELCOME,app.navigation.getActiveView());
            assertEquals(0,find(app.views,"login.password",JPasswordField.class).getPassword().length);
            assertEquals(0,find(app.views,"monitoring.tasks",JTable.class).getRowCount()); assertEquals("",find(app.views,"monitoring.comment",JTextArea.class).getText());
            signupAndLogin("second"); click("base.manage"); assertEquals(0,find(app.views,"edit.tasks",JList.class).getModel().getSize());
        });
        assertEquals(1,new SqliteUserRepository(database).loadUser(1).getTasks().size()); assertTrue(new SqliteUserRepository(database).loadUser(2).getTasks().isEmpty());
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
    @Test void confirmedDeletionUpdatesTheExistingManagementListWithoutAnotherRead() throws Exception {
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
        backgroundAction(busy, () -> {
            click("monitoring.back");
            click("base.logout");
        });
        edt(() -> {
            assertEquals(ViewModelManager.Screen.WELCOME, app.navigation.getActiveView());
            assertEquals(0, find(app.views, "monitoring.tasks", JTable.class).getRowCount());
            assertEquals("", find(app.views, "monitoring.comment", JTextArea.class).getText());
        });
        assertEquals(1, aiCalls.get());
        assertEquals("Saved in the background", new SqliteUserRepository(database).loadUser(1).getTask(1).getTitle());
    }
    void backgroundAction(BlockingQueue<Boolean> busy, Runnable action) throws Exception {
        edt(action);
        assertEquals(Boolean.TRUE, busy.poll(5, TimeUnit.SECONDS));
        assertEquals(Boolean.FALSE, busy.poll(5, TimeUnit.SECONDS));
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
