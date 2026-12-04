package support;
import entity.*;
import use_case.common.StorageFailure;
import use_case.login.*;
import use_case.sign_up.SignUpUserDataAccessInterface;
import use_case.create_task.CreateTaskUserDataAccessInterface;
import use_case.edit_task.EditTaskUserDataAccessInterface;
import use_case.delete_task.DeleteTaskUserDataAccessInterface;
import use_case.monitoring.MonitoringDataAccessInterface;
import use_case.monitoring.MonitoringData;
import java.util.*;
/** A recording persistence double, deliberately separate from the real Entity graph. */
public final class FakeUsers implements LoginDataAccessInterface, SignUpUserDataAccessInterface,
        CreateTaskUserDataAccessInterface, EditTaskUserDataAccessInterface, DeleteTaskUserDataAccessInterface,
        MonitoringDataAccessInterface {
    public final Map<Integer, StudentTaskUser> accounts = new HashMap<>();
    public boolean failRead, failLoad, failWrite;
    public int reads, writes, savedCounter, deletedOwner, deletedId;
    public StudentTask writtenTask;
    public StudentTaskUser writtenUser;
    public final List<Integer> loadedUserIds = new ArrayList<>();
    public Runnable beforeWrite = () -> { };
    private void reading() { reads++; if (failRead) throw new StorageFailure(StorageFailure.Operation.READ, new Exception("read")); }
    private void writing() {
        writes++; beforeWrite.run();
        if (failWrite) throw new StorageFailure(StorageFailure.Operation.WRITE, new Exception("write"));
    }
    @Override public AccountCredentials findByUsername(String username) {
        reading();
        return accounts.values().stream().filter(user -> Objects.equals(username, user.getUsername()))
                .map(user -> new AccountCredentials(user.getUniqueUserId(), user.getPassword())).findFirst().orElse(null);
    }
    @Override public boolean existsByUsername(String username) { return findByUsername(username) != null; }
    @Override public StudentTaskUser loadUser(int userId) {
        loadedUserIds.add(userId);
        reading();
        if (failLoad || !accounts.containsKey(userId)) throw new StorageFailure(StorageFailure.Operation.READ, new Exception("restore"));
        return accounts.get(userId);
    }
    @Override public MonitoringData loadMonitoringData(int userId) {
        StudentTaskUser user = loadUser(userId);
        return new MonitoringData(user.getCountryCode(), user.getTasks());
    }
    @Override public void saveUser(StudentTaskUser candidate, int next) { writing(); writtenUser = candidate; savedCounter = next; accounts.put(candidate.getUniqueUserId(), candidate); }
    @Override public void saveTask(StudentTask candidate, int next) { writing(); writtenTask = candidate; savedCounter = next; }
    @Override public void updateTask(StudentTask candidate) { writing(); writtenTask = candidate; }
    @Override public void deleteTask(int userId, int taskId) { writing(); deletedOwner = userId; deletedId = taskId; }
}
