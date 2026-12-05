package usecase.monitoring;

import java.time.LocalDate;
import java.util.List;

/** Renders the configured Markdown template used for AI monitoring advice. */
public final class MonitoringPromptBuilder {
  private final String template;

  /** Creates a builder from a template containing the task placeholder. */
  public MonitoringPromptBuilder(String template) {
    if (template == null || !template.contains("{{tasks}}")) {
      throw new IllegalArgumentException("Prompt template requires {{tasks}}.");
    }
    this.template = template;
  }

  /** Renders current displayed task rows into an AI prompt. */
  public String render(List<MonitoringTaskData> rows, MonitoringInputData input, LocalDate today) {
    StringBuilder tasks = new StringBuilder();
    if (rows.isEmpty()) {
      tasks.append("No incomplete tasks to display.\n");
    }
    int index = 1;
    for (MonitoringTaskData row : rows) {
      String hours = row.workloadKind == MonitoringTaskData.WorkloadKind.FINITE
          ? row.suggestedHours.toPlainString() + " hours/day" : row.workloadKind.name();
      tasks.append(index++).append(". Title: ").append(text(row.task.title))
          .append("; description: ").append(text(row.task.description))
          .append("; deadline: ").append(row.task.deadline)
          .append("; estimated hours: ").append(row.task.estimatedHours)
          .append("; completion: ").append(row.task.progress).append("%")
          .append("; difficulty: ").append(row.task.difficulty.getDisplayName())
          .append("; workload: ").append(hours).append("; holiday: ")
          .append(row.holidayStatus).append("\n");
    }
    // Replace the task marker last so text inside a task is never interpreted as another marker.
    return template.replace("{{selection}}", input.selection.getDisplayName())
        .replace("{{ordering}}", input.ordering.getDisplayName())
        .replace("{{today}}", today.toString()).replace("{{tasks}}", tasks.toString());
  }

  private static String text(String value) {
    return value.replace('\n', ' ').replace('\r', ' ');
  }
}
