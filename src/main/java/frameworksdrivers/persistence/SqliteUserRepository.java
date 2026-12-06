package frameworksdrivers.persistence;

import entity.Country;
import entity.DifficultyLevel;
import entity.StudentTask;
import entity.StudentTaskUser;
import entity.StudentUserFactory;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import usecase.createtask.CreateTaskUserDataAccessInterface;
import usecase.deletetask.DeleteTaskUserDataAccessInterface;
import usecase.edittask.EditTaskUserDataAccessInterface;
import usecase.login.AccountCredentials;
import usecase.login.LoginDataAccessInterface;
import usecase.monitoring.MonitoringData;
import usecase.monitoring.MonitoringDataAccessInterface;
import usecase.signup.SignUpUserDataAccessInterface;

/**
 * Implements small use-case ports; reads construct complete private graphs, without a second cache.
 */
public final class SqliteUserRepository implements LoginDataAccessInterface,
    SignUpUserDataAccessInterface, CreateTaskUserDataAccessInterface,
    EditTaskUserDataAccessInterface, DeleteTaskUserDataAccessInterface,
    MonitoringDataAccessInterface {
  private final SqliteDatabase database;

  /** Creates the repository using the application's SQLite database. */
  public SqliteUserRepository(SqliteDatabase database) {
    this.database = database;
  }

  @Override
  public MonitoringData loadMonitoringData(int userId) {
    StudentTaskUser owner = loadUser(userId);
    return new MonitoringData(owner.getCountryCode(), owner.getTasks());
  }

  @Override
  public boolean existsByUsername(String username) {
    return findByUsername(username) != null;
  }

  @Override
  public AccountCredentials findByUsername(String username) {
    return database.read(connection -> {
      try (PreparedStatement statement = connection.prepareStatement(
          "SELECT user_id, password FROM users WHERE username IS ?")) {
        statement.setString(1, username);
        try (ResultSet rows = statement.executeQuery()) {
          return rows.next()
              ? new AccountCredentials(SqliteDatabase.integer(rows, 1), rows.getString(2)) : null;
        }
      }
    });
  }

  @Override
  public StudentTaskUser loadUser(int userId) {
    return database.read(connection -> {
      int nextUserId = SqliteDatabase.readNextUserId(connection);
      StudentTaskUser user;
      try (PreparedStatement statement = connection.prepareStatement(
          "SELECT username, password, country, next_task_id FROM users WHERE user_id=?")) {
        statement.setInt(1, userId);
        try (ResultSet rows = statement.executeQuery()) {
          if (!rows.next()) {
            throw new SQLException("Account not found");
          }
          user = new StudentUserFactory(nextUserId).restoreStudentUser(userId, rows.getString(1),
              rows.getString(2), Country.valueOf(rows.getString(3)), Collections.emptyList(),
              SqliteDatabase.integer(rows, 4));
        }
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "SELECT task_id, title, description, deadline, estimated_hours, progress, "
              + "difficulty FROM tasks WHERE user_id=? ORDER BY task_id")) {
        statement.setInt(1, userId);
        try (ResultSet rows = statement.executeQuery()) {
          while (rows.next()) {
            int progress = SqliteDatabase.integer(rows, 6);
            if (progress < 0 || progress > 100) {
              throw new SQLException("Invalid saved progress");
            }
            user.addTask(user.studentTaskFactory.restoreStudentTask(SqliteDatabase.integer(rows, 1),
                rows.getString(2), rows.getString(3), LocalDate.parse(rows.getString(4)),
                rows.getDouble(5),
                (byte) progress, DifficultyLevel.valueOf(rows.getString(7))));
          }
        }
      }
      return user;
    });
  }

  @Override
  public void saveUser(StudentTaskUser candidate, int proposedNextUserId) {
    database.write(connection -> {
      if (proposedNextUserId != candidate.getUniqueUserId() + 1) {
        throw new SQLException("Invalid proposed user counter");
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "INSERT INTO users(user_id, username, password, country, next_task_id) "
              + "VALUES(?,?,?,?,?)")) {
        statement.setInt(1, candidate.getUniqueUserId());
        statement.setString(2, candidate.getUsername());
        statement.setString(3, candidate.getPassword());
        statement.setString(4, candidate.getCountryCode().name());
        statement.setInt(5, candidate.studentTaskFactory.getNextTaskUniqueId());
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE app_meta SET next_user_id=? WHERE id=1 AND next_user_id=?")) {
        statement.setInt(1, proposedNextUserId);
        statement.setInt(2, candidate.getUniqueUserId());
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      return null;
    });
  }

  @Override
  public void saveTask(StudentTask candidate, int proposedNextTaskId) {
    database.write(connection -> {
      if (proposedNextTaskId != candidate.getUniqueTaskId() + 1) {
        throw new SQLException("Invalid proposed task counter");
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "INSERT INTO tasks(title, description, deadline, estimated_hours, progress, "
              + "difficulty, user_id, task_id) VALUES(?,?,?,?,?,?,?,?)")) {
        bindTask(statement, candidate);
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE users SET next_task_id=? WHERE user_id=? AND next_task_id=?")) {
        statement.setInt(1, proposedNextTaskId);
        statement.setInt(2, candidate.getUniqueUserId());
        statement.setInt(3, candidate.getUniqueTaskId());
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      return null;
    });
  }

  @Override
  public void updateTask(StudentTask candidate) {
    database.write(connection -> {
      try (PreparedStatement statement = connection.prepareStatement(
          "UPDATE tasks SET title=?, description=?, deadline=?, estimated_hours=?, progress=?, "
              + "difficulty=? WHERE user_id=? AND task_id=?")) {
        bindTask(statement, candidate);
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      return null;
    });
  }

  @Override
  public void deleteTask(int userId, int taskId) {
    database.write(connection -> {
      try (PreparedStatement statement = connection.prepareStatement(
          "DELETE FROM tasks WHERE user_id=? AND task_id=?")) {
        statement.setInt(1, userId);
        statement.setInt(2, taskId);
        SqliteDatabase.requireOne(statement.executeUpdate());
      }
      return null;
    });
  }

  private static void bindTask(PreparedStatement statement, StudentTask task) throws SQLException {
    statement.setString(1, task.getTitle());
    statement.setString(2, task.getDescription());
    statement.setString(3, task.getDeadline().toString());
    statement.setDouble(4, task.getEstimatedHoursToCompleteTask());
    statement.setInt(5, task.getCompletionProgress());
    statement.setString(6, task.getDifficultyLevel().name());
    statement.setInt(7, task.getUniqueUserId());
    statement.setInt(8, task.getUniqueTaskId());
  }
}
