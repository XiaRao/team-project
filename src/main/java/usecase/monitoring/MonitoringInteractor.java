package usecase.monitoring;

import entity.SortingStrategy;
import entity.StudentTask;
import entity.StudentTaskCompletionClassification;
import entity.StudentTaskOverdueClassification;
import entity.StudentTaskSortingStrategyFactory;
import entity.SuggestedHoursToWorkPerDay;
import entity.TaskCompletion;
import entity.TaskDue;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import usecase.common.ApiFailure;
import usecase.common.ErrorOutputData;
import usecase.common.StorageFailure;
import usecase.common.StorageFailureOutputData;
import usecase.common.TaskData;
import usecase.holiday.HolidayLookupBoundary;
import usecase.holiday.HolidayLookupResult;
import usecase.holiday.HolidayStatus;
import usecase.session.NotAuthenticated;
import usecase.session.SessionManagerBoundary;

/** Prepares displayed tasks, holiday warnings, and AI advice for monitoring. */
public final class MonitoringInteractor implements MonitoringInputBoundary {
  public static final String AI_ERROR = "Error: Could not retrieve comments from AI.";
  private final MonitoringDataAccessInterface users;
  private final SessionManagerBoundary session;
  private final StudentTaskSortingStrategyFactory strategies;
  private final HolidayLookupBoundary holidays;
  private final AiCommentApiBoundary ai;
  private final MonitoringPromptBuilder prompt;
  private final Clock clock;
  private final MonitoringOutputBoundary output;

  /** Creates the monitoring use case with its required dependencies. */
  public MonitoringInteractor(MonitoringDataAccessInterface users, SessionManagerBoundary session,
                              StudentTaskSortingStrategyFactory strategies,
                              HolidayLookupBoundary holidays, AiCommentApiBoundary ai,
                              MonitoringPromptBuilder prompt, Clock clock,
                              MonitoringOutputBoundary output) {
    this.users = users;
    this.session = session;
    this.strategies = strategies;
    this.holidays = holidays;
    this.ai = ai;
    this.prompt = prompt;
    this.clock = clock;
    this.output = output;
  }

  @Override
  public void execute(MonitoringInputData input) {
    MonitoringOutputData result;
    try {
      int userId = session.getCurrentUserUniqueId();
      LocalDate today = LocalDate.now(clock);
      MonitoringData data = users.loadMonitoringData(userId);
      List<StudentTask> incomplete = new StudentTaskCompletionClassification(data.tasks)
          .getTasks(TaskCompletion.INCOMPLETE);
      StudentTaskOverdueClassification due = new StudentTaskOverdueClassification(
          incomplete, today);
      List<StudentTask> overdue = due.getTasks(TaskDue.OVERDUE);
      List<StudentTask> upcoming = due.getTasks(TaskDue.INCOMING);
      overdue.sort(strategies.createStrategy(SortingStrategy.BY_DUE_DATE));
      // Entity workload comparators retain the README's explicitly deferred reference-date
      // limitation.
      upcoming.sort(strategies.createStrategy(input.selection));
      List<StudentTask> selected = new ArrayList<>(
          upcoming.subList(0, Math.min(3, upcoming.size())));
      selected.sort(strategies.createStrategy(input.ordering));
      List<StudentTask> displayed = new ArrayList<>(overdue);
      displayed.addAll(selected);
      List<MonitoringTaskData> rows = new ArrayList<>();
      for (StudentTask task : displayed) {
        MonitoringTaskData.WorkloadKind kind;
        BigDecimal hours = null;
        if (!task.getDeadline().isAfter(today)) {
          kind = MonitoringTaskData.WorkloadKind.OVERDUE;
        } else if (task.getDeadline().equals(today.plusDays(1))) {
          SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDay(task, today);
          kind = MonitoringTaskData.WorkloadKind.URGENT;
        } else {
          kind = MonitoringTaskData.WorkloadKind.FINITE;
          hours = SuggestedHoursToWorkPerDay.getSuggestedHoursToWorkPerDayForDisplay(task, today);
        }
        rows.add(new MonitoringTaskData(TaskData.from(task), kind, hours, HolidayStatus.UNKNOWN));
      }
      HolidayLookupResult holidayResult = holidays.lookup(data.country, displayed.stream()
          .map(StudentTask::getDeadline).collect(Collectors.toList()));
      rows = rows.stream().map(row -> new MonitoringTaskData(row.task, row.workloadKind,
              row.suggestedHours, holidayResult.statusByDate.getOrDefault(
                  row.task.deadline, HolidayStatus.UNKNOWN)))
          .collect(Collectors.toList());
      String comment;
      try {
        comment = ai.generateComment(prompt.render(rows, input, today));
        if (comment == null || comment.trim().isEmpty()) {
          comment = AI_ERROR;
        }
      } catch (ApiFailure failure) {
        comment = AI_ERROR;
      }
      result = new MonitoringOutputData(rows, input, comment, holidayResult.unavailable);
    } catch (StorageFailure failure) {
      output.prepareStorageFailure(new StorageFailureOutputData(failure.operation));
      return;
    } catch (NotAuthenticated | IllegalArgumentException failure) {
      output.prepareFailView(new ErrorOutputData(failure.getMessage()));
      return;
    }
    output.prepareSuccessView(result);
  }
}
