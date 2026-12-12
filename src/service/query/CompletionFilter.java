package service.query;

import model.Task;
import model.TaskFilter;

public record CompletionFilter(boolean completed) implements TaskFilter {
    @Override
    public boolean matches(Task task) {
        return task.isCompleted() == completed;
    }
}
