package service;

import exception.FieldIssue;
import exception.ValidationException;
import model.Priority;
import model.SortStrategy;
import model.Task;
import model.TaskFilter;
import model.TaskQuery;
import service.query.CompletionFilter;
import service.query.CreatedAtSort;
import service.query.DueDateSort;
import service.query.PriorityFilter;
import service.query.SearchFilter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TaskQueries {
    private TaskQueries() {}

    static List<Task> execute(List<Task> tasks, TaskQuery query) {
        TaskQuery options = query == null ? TaskQuery.builder().build() : query;
        validate(options);
        List<TaskFilter> filters = new ArrayList<>(options.filters());
        if (options.completed() != null) {
            filters.add(new CompletionFilter(options.completed()));
        }
        if (options.priority() != null) {
            filters.add(new PriorityFilter(options.priority()));
        }
        if (options.search() != null) {
            filters.add(new SearchFilter(options.search()));
        }
        return tasks.stream()
                .filter(task -> filters.stream().allMatch(filter -> filter.matches(task)))
                .sorted(sort(options).comparator().thenComparingInt(Task::getId))
                .skip((long) (options.page() - 1) * options.pageSize())
                .limit(options.pageSize())
                .toList();
    }

    static List<Task> byPriority(List<Task> tasks, String level) {
        Priority priority;
        try {
            priority = Priority.valueOf(level == null ? "" : level);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("priority", "must be LOW, MEDIUM or HIGH");
        }
        TaskFilter filter = new PriorityFilter(priority);
        return tasks.stream().filter(filter::matches).sorted(Comparator.comparingInt(Task::getId)).toList();
    }

    private static SortStrategy sort(TaskQuery options) {
        if (options.sort() != null) {
            return options.sort();
        }
        boolean descending = "desc".equals(options.order());
        return "dueDate".equals(options.sortBy())
                ? new DueDateSort(descending) : new CreatedAtSort(descending);
    }

    private static void validate(TaskQuery options) {
        List<FieldIssue> issues = new ArrayList<>();
        if (options.page() < 1) {
            issues.add(new FieldIssue("page", "must be at least 1"));
        }
        if (options.pageSize() < 1) {
            issues.add(new FieldIssue("pageSize", "must be at least 1"));
        }
        if (options.sort() == null) {
            if (!"createdAt".equals(options.sortBy()) && !"dueDate".equals(options.sortBy())) {
                issues.add(new FieldIssue("sortBy", "must be createdAt or dueDate"));
            }
            if (!"asc".equals(options.order()) && !"desc".equals(options.order())) {
                issues.add(new FieldIssue("order", "must be asc or desc"));
            }
        }
        if (!issues.isEmpty()) {
            throw new ValidationException(issues);
        }
    }
}
