package use_case.monitoring;

import entity.Country;
import entity.StudentTask;

import java.util.List;

/** Complete input to monitoring; account credentials stay inside persistence. */
public final class MonitoringData {
    public final Country country;
    public final List<StudentTask> tasks;

    public MonitoringData(Country country, List<StudentTask> tasks) {
        this.country = country;
        this.tasks = List.copyOf(tasks);
    }
}
