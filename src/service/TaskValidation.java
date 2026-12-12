package service;

import exception.FieldIssue;
import exception.ValidationException;
import model.Priority;
import model.Task;
import model.TaskRequest;
import java.util.ArrayList;
import java.util.List;

final class TaskValidation {
    private TaskValidation() {}

    static Task.Builder validate(TaskRequest request) {
        if (request == null) {
            throw new ValidationException("request", "must be provided");
        }
        List<FieldIssue> issues = new ArrayList<>();
        requireText(issues, "title", request.title());
        requireText(issues, "description", request.description());
        if (!"true".equals(request.completed()) && !"false".equals(request.completed())) {
            issues.add(new FieldIssue("completed", "must be true or false"));
        }
        if (request.dueDate() != null && !DateHelper.isValidDate(request.dueDate())) {
            issues.add(new FieldIssue("dueDate", "must be a real date in YYYY-MM-DD format"));
        }
        Priority priority = Priority.MEDIUM;
        if (request.priority() != null) {
            try {
                priority = Priority.valueOf(request.priority());
            } catch (IllegalArgumentException exception) {
                issues.add(new FieldIssue("priority", "must be LOW, MEDIUM or HIGH"));
            }
        }
        if (!issues.isEmpty()) {
            throw new ValidationException(issues);
        }
        return Task.builder(request.title(), request.description())
                .completed(Boolean.parseBoolean(request.completed()))
                .dueDate(request.dueDate())
                .priority(priority);
    }

    static void requireText(List<FieldIssue> issues, String field, String value) {
        if (value == null || value.isBlank()) {
            issues.add(new FieldIssue(field, "must not be empty"));
        }
    }
}
