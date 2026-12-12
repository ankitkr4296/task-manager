package service;

import event.TaskEventListener;
import exception.BadGatewayException;
import exception.FieldIssue;
import exception.NotFoundException;
import exception.ValidationException;
import model.Task;
import model.TaskQuery;
import model.TaskRequest;
import parser.BreakdownStrategy;
import parser.ParsedTask;
import parser.TaskParser;
import repository.TaskRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class TaskService {
    public static final String CREATED = "CREATED";
    public static final String UPDATED = "UPDATED";
    public static final String COMPLETED = "COMPLETED";
    public static final String DELETED = "DELETED";

    private static final System.Logger LOGGER = System.getLogger(TaskService.class.getName());
    private final TaskRepository repository;
    private final TaskParser parser;
    private final BreakdownStrategy breakdown;
    private final List<TaskEventListener> listeners = new CopyOnWriteArrayList<>();

    public TaskService(TaskRepository repository, TaskParser parser, BreakdownStrategy breakdown) {
        this.repository = Objects.requireNonNull(repository);
        this.parser = Objects.requireNonNull(parser);
        this.breakdown = Objects.requireNonNull(breakdown);
    }

    public void addListener(TaskEventListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    public void removeListener(TaskEventListener listener) {
        listeners.remove(listener);
    }

    public Task createTask(TaskRequest request) {
        return persist(TaskValidation.validate(request).build());
    }

    public Task createTaskFromText(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException("text", "must not be empty");
        }
        ParsedTask parsed = parser.parse(text, DateHelper.today());
        if (parsed == null) {
            throw new BadGatewayException("The parser returned no task");
        }
        return persist(validateOutput(new TaskRequest(parsed.title(), parsed.description(),
                "false", parsed.dueDate(), null)).build());
    }

    public Task getTask(int id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Task " + id + " was not found"));
    }

    public List<Task> listTasks(TaskQuery query) {
        return TaskQueries.execute(repository.findAll(), query);
    }

    public List<Task> listByPriority(String level) {
        return TaskQueries.byPriority(repository.findAll(), level);
    }

    public Task updateTask(int id, TaskRequest request) {
        Task previous;
        Task updated;
        synchronized (repository) {
            previous = getTask(id);
            updated = repository.save(TaskValidation.validate(request)
                    .id(id).parentId(previous.getParentId()).createdAt(previous.getCreatedAt()).build());
        }
        notifyListeners(UPDATED, updated);
        if (!previous.isCompleted() && updated.isCompleted()) {
            notifyListeners(COMPLETED, updated);
        }
        return updated;
    }

    public void deleteTask(int id) {
        Task task;
        List<Task> children;
        synchronized (repository) {
            task = getTask(id);
            children = childrenOf(id);
            repository.delete(id);
        }
        children.forEach(child -> notifyListeners(DELETED, child));
        notifyListeners(DELETED, task);
    }

    public Task createSubtask(int parentId, TaskRequest request) {
        Task child;
        synchronized (repository) {
            requireRoot(parentId);
            child = repository.save(TaskValidation.validate(request).parentId(parentId).build());
        }
        announceCreation(child);
        return child;
    }

    public List<Task> listSubtasks(int parentId) {
        synchronized (repository) {
            getTask(parentId);
            return childrenOf(parentId);
        }
    }

    public List<Task> breakDownTask(int id) {
        Task parent = requireRoot(id);
        List<TaskRequest> requests = breakdown.breakDown(parent);
        if (requests == null || requests.isEmpty()) {
            throw new BadGatewayException("No subtasks were produced");
        }
        List<Task> candidates = new ArrayList<>();
        for (TaskRequest request : requests) {
            candidates.add(validateOutput(request).parentId(id).build());
        }
        List<Task> saved;
        synchronized (repository) {
            requireRoot(id);
            saved = repository.saveAll(candidates);
        }
        saved.forEach(this::announceCreation);
        return saved;
    }

    private Task requireRoot(int id) {
        Task parent = getTask(id);
        if (parent.getParentId() != null) {
            throw new ValidationException("parentId", "subtasks cannot have children");
        }
        return parent;
    }

    private List<Task> childrenOf(int id) {
        return repository.findAll().stream().filter(task -> Objects.equals(task.getParentId(), id)).toList();
    }

    private Task persist(Task task) {
        Task saved = repository.save(task);
        announceCreation(saved);
        return saved;
    }

    private static Task.Builder validateOutput(TaskRequest request) {
        try {
            return TaskValidation.validate(request);
        } catch (ValidationException exception) {
            List<FieldIssue> issues = exception.getIssues();
            throw new BadGatewayException("Generated task failed validation", issues);
        }
    }

    private void announceCreation(Task task) {
        notifyListeners(CREATED, task);
        if (task.isCompleted()) {
            notifyListeners(COMPLETED, task);
        }
    }

    private void notifyListeners(String eventType, Task task) {
        for (TaskEventListener listener : listeners) {
            try {
                listener.onEvent(eventType, task);
            } catch (RuntimeException exception) {
                LOGGER.log(System.Logger.Level.WARNING, "Task listener failed for " + eventType, exception);
            }
        }
    }
}
