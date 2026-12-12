package api;

import exception.ApiException;
import model.Task;
import model.TaskQuery;
import model.TaskRequest;
import repository.IdempotencyStore;
import service.TaskService;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class TaskApi {
    private static final System.Logger LOGGER = System.getLogger(TaskApi.class.getName());
    private final TaskService service;
    private final IdempotencyStore idempotency = IdempotencyStore.getInstance();

    private record Fingerprint(String operation, Object input) {}

    public TaskApi(TaskService service) {
        this.service = service;
    }

    public ApiResponse createTask(TaskRequest request, String idempotencyKey) {
        return run(() -> idempotency.execute(idempotencyKey, new Fingerprint("createTask", request),
                () -> new ApiResponse(201, body(service.createTask(request)))));
    }

    public ApiResponse getTask(int id) {
        return run(() -> new ApiResponse(200, body(service.getTask(id))));
    }

    public ApiResponse listTasks(TaskQuery query) {
        return run(() -> tasks(200, service.listTasks(query)));
    }

    public ApiResponse updateTask(int id, TaskRequest request) {
        return run(() -> new ApiResponse(200, body(service.updateTask(id, request))));
    }

    public ApiResponse deleteTask(int id) {
        return run(() -> {
            service.deleteTask(id);
            return new ApiResponse(200, Map.of("deleted", true, "id", id));
        });
    }

    public ApiResponse createTaskFromText(String text, String idempotencyKey) {
        return run(() -> idempotency.execute(idempotencyKey, new Fingerprint("createTaskFromText", text),
                () -> new ApiResponse(201, body(service.createTaskFromText(text)))));
    }

    public ApiResponse createSubtask(int parentId, TaskRequest request) {
        return run(() -> new ApiResponse(201, body(service.createSubtask(parentId, request))));
    }

    public ApiResponse listSubtasks(int parentId) {
        return run(() -> tasks(200, service.listSubtasks(parentId)));
    }

    public ApiResponse breakDownTask(int id, String idempotencyKey) {
        return run(() -> idempotency.execute(idempotencyKey, new Fingerprint("breakDownTask", id),
                () -> tasks(201, service.breakDownTask(id))));
    }

    public ApiResponse listByPriority(String level) {
        return run(() -> tasks(200, service.listByPriority(level)));
    }

    private static ApiResponse run(Supplier<ApiResponse> operation) {
        try {
            return operation.get();
        } catch (ApiException exception) {
            return ErrorResponseFactory.from(exception);
        } catch (Exception exception) {
            LOGGER.log(System.Logger.Level.ERROR, "Task API operation failed", exception);
            return ErrorResponseFactory.fromUnexpected();
        }
    }

    private static ApiResponse tasks(int status, List<Task> tasks) {
        return new ApiResponse(status, tasks.stream().map(TaskApi::body).toList());
    }

    private static Map<String, Object> body(Task task) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", task.getId());
        body.put("title", task.getTitle());
        body.put("description", task.getDescription());
        body.put("completed", task.isCompleted());
        body.put("dueDate", task.getDueDate());
        body.put("priority", task.getPriority().name());
        body.put("parentId", task.getParentId());
        body.put("createdAt", task.getCreatedAt());
        return Collections.unmodifiableMap(body);
    }
}
