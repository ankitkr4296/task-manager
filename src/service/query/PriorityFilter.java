package service.query;

import model.Priority;
import model.Task;
import model.TaskFilter;

public record PriorityFilter(Priority priority) implements TaskFilter {
    @Override
    public boolean matches(Task task) {
        return task.getPriority() == priority;
    }
}
