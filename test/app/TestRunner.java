package app;

import api.ApiResponse;
import api.TaskApi;
import event.AuditTrailListener;
import model.Priority;
import model.TaskQuery;
import model.TaskRequest;
import parser.LlmClient;
import parser.ParserFactory;
import parser.RuleBasedTaskParser;
import repository.InMemoryTaskRepository;
import service.DateHelper;
import service.TaskService;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class TestRunner {
    private static final InMemoryTaskRepository REPOSITORY = InMemoryTaskRepository.getInstance();
    private static final String VALID_REPLY = """
            {"title":"Water plants","description":"Water the plants","dueDate":"2028-02-29","recurrence":null}
            """;
    private static int failures;

    private TestRunner() {}

    public static void main(String[] args) {
        check("CRUD, immutable identity and defaults", TestRunner::crud);
        check("Multiple field issues and reusable failed key", TestRunner::validation);
        check("Unknown tasks use consistent errors", TestRunner::unknownTasks);
        check("Structured replay and conflict across operations", TestRunner::structuredReplay);
        check("AI uses today's date and replays without calling the model", TestRunner::aiReplay);
        check("Malformed, blank, typed and impossible model outputs save nothing", TestRunner::badModels);
        check("Missing API key returns 503", TestRunner::missingKey);
        check("Subtask depth and cascading deletion", TestRunner::subtasks);
        check("Breakdown validates the full batch and replays successful retry", TestRunner::breakdown);
        check("Combined filters, sorting and pagination", TestRunner::queries);
        check("Observer events, deletion and removal", TestRunner::events);
        check("Offline dates and recurrence", TestRunner::offlineDates);
        check("Concurrent retry calls the model once", TestRunner::concurrentReplay);
        if (failures != 0) {
            throw new AssertionError(failures + " test cases failed");
        }
    }

    private static void crud() {
        TaskApi api = api(ParserFactory.offline());
        ApiResponse created = api.createTask(request("First task"), null);
        status(201, created);
        int id = id(created);
        equal("MEDIUM", map(created).get("priority"));
        equal(created.getBody(), api.getTask(id).getBody());
        var updated = api.updateTask(id, new TaskRequest("Updated", "Changed", "true", "2028-02-29", "HIGH"));
        status(200, updated);
        equal(id, id(updated));
        equal(map(created).get("createdAt"), map(updated).get("createdAt"));
        equal(true, map(updated).get("completed"));
        status(200, api.deleteTask(id));
        error(404, "NOT_FOUND", api.getTask(id));
    }

    private static void validation() {
        TaskApi api = api(ParserFactory.offline());
        var response = api.createTask(new TaskRequest(" ", null, "TRUE", "2026-02-30", "urgent"), "validation");
        Map<?, ?> error = error(400, "VALIDATION_ERROR", response);
        equal(5, ((List<?>) error.get("details")).size());
        equal(0, REPOSITORY.findAll().size());
        status(201, api.createTask(request("Corrected"), "validation"));
        error(400, "VALIDATION_ERROR", api.createTask(null, null));
    }

    private static void unknownTasks() {
        TaskApi api = api(ParserFactory.offline());
        error(404, "NOT_FOUND", api.updateTask(-1, request("Unknown")));
        error(404, "NOT_FOUND", api.deleteTask(-1));
        error(404, "NOT_FOUND", api.createSubtask(-1, request("Unknown parent")));
        error(404, "NOT_FOUND", api.listSubtasks(-1));
        error(404, "NOT_FOUND", api.breakDownTask(-1, null));
    }

    private static void structuredReplay() {
        TaskApi api = api(ParserFactory.offline());
        var original = api.createTask(request("One"), "structured");
        equal(original, api.createTask(request("One"), "structured"));
        error(422, "CONFLICT", api.createTask(request("Different"), "structured"));
        error(422, "CONFLICT", api.createTaskFromText("One", "structured"));
        equal(1, REPOSITORY.findAll().size());
    }

    private static void aiReplay() {
        var client = new FakeLlmClient(VALID_REPLY);
        TaskApi api = api(ParserFactory.withClient(client));
        var created = api.createTaskFromText("Water plants", "text");
        status(201, created);
        equal("2028-02-29", map(created).get("dueDate"));
        equal(created, api.createTaskFromText("Water plants", "text"));
        error(422, "CONFLICT", api.createTaskFromText("Different", "text"));
        equal(1, client.calls());
        equal(1, REPOSITORY.findAll().size());
        equal(true, client.lastPrompt().contains(DateHelper.today()));
    }

    private static void badModels() {
        String[] badReplies = {
                "not json",
                VALID_REPLY.replace("Water plants", ""),
                VALID_REPLY.replace("2028-02-29", "2026-02-30"),
                VALID_REPLY.replace("\"2028-02-29\"", "20280229"),
                VALID_REPLY.replace("\"Water plants\"", "17"),
                VALID_REPLY + " trailing output",
                VALID_REPLY.replace("\"title\":", "\"title\":null,\"title\":")
        };
        for (String reply : badReplies) {
            TaskApi api = api(ParserFactory.withClient(new FaultyLlmClient(reply, false)));
            error(502, "BAD_GATEWAY", api.createTaskFromText("Water plants", "bad-model"));
        }
        TaskApi timeout = api(ParserFactory.withClient(new FaultyLlmClient(null, true)));
        error(502, "BAD_GATEWAY", timeout.createTaskFromText("Water plants", "bad-model"));
        equal(0, REPOSITORY.findAll().size());
        var client = new FakeLlmClient(VALID_REPLY);
        TaskApi api = api(ParserFactory.withClient(client));
        error(400, "VALIDATION_ERROR", api.createTaskFromText(" ", "bad-model"));
        equal(0, client.calls());
        status(201, api.createTaskFromText("Water plants", "bad-model"));
    }

    private static void missingKey() {
        String key = System.getenv("LLM_API_KEY");
        if (key != null && !key.isBlank()) {
            throw new AssertionError("Run tests with LLM_API_KEY unset or blank");
        }
        TaskApi api = api(ParserFactory.fromEnvironment());
        error(503, "SERVICE_UNAVAILABLE", api.createTaskFromText("Water plants", null));
        equal(0, REPOSITORY.findAll().size());
        int parent = id(api.createTask(request("Parent"), null));
        error(503, "SERVICE_UNAVAILABLE", api.breakDownTask(parent, null));
        equal(1, REPOSITORY.findAll().size());
    }

    private static void subtasks() {
        TaskApi api = api(ParserFactory.offline());
        int parent = id(api.createTask(request("Parent"), null));
        var child = api.createSubtask(parent, request("Child"));
        status(201, child);
        equal(parent, map(child).get("parentId"));
        equal(List.of(child.getBody()), api.listSubtasks(parent).getBody());
        error(400, "VALIDATION_ERROR", api.createSubtask(id(child), request("Grandchild")));
        error(400, "VALIDATION_ERROR", api.breakDownTask(id(child), null));
        status(200, api.deleteTask(parent));
        error(404, "NOT_FOUND", api.getTask(id(child)));
        equal(0, REPOSITORY.findAll().size());
    }

    private static void breakdown() {
        LlmClient faulty = new FaultyLlmClient("First|Looks valid\nSecond|", false);
        TaskApi api = api(ParserFactory.withClient(faulty));
        int parent = id(api.createTask(request("Parent"), null));
        error(502, "BAD_GATEWAY", api.breakDownTask(parent, "breakdown"));
        equal(List.of(), api.listSubtasks(parent).getBody());
        var client = new FakeLlmClient("First|Check budget\nSecond|Send payment");
        TaskApi retry = api(ParserFactory.withClient(client));
        var result = retry.breakDownTask(parent, "breakdown");
        status(201, result);
        equal(2, ((List<?>) result.getBody()).size());
        equal(result.getBody(), retry.listSubtasks(parent).getBody());
        equal(result, retry.breakDownTask(parent, "breakdown"));
        equal(1, client.calls());
        int other = id(api.createTask(request("Other"), null));
        error(422, "CONFLICT", retry.breakDownTask(other, "breakdown"));
    }

    private static void queries() {
        TaskApi api = api(ParserFactory.offline());
        var early = api.createTask(new TaskRequest("Rent", "Send", "false", "2026-12-01", "HIGH"), null);
        api.createTask(new TaskRequest("Housing", "Rent invoice", "false", "2026-12-04", "HIGH"), null);
        api.createTask(new TaskRequest("Rent", "Undated", "false", null, "HIGH"), null);
        api.createTask(new TaskRequest("Rent", "Done", "true", "2026-12-30", "HIGH"), null);
        api.createTask(request("Rent"), null);
        api.createTask(new TaskRequest("Other", "Other", "false", "2026-12-31", "HIGH"), null);
        var query = TaskQuery.builder().completed(false).priority(Priority.HIGH).search("RENT")
                .sortBy("dueDate").order("desc").page(2).pageSize(1).build();
        equal(List.of(early.getBody()), api.listTasks(query).getBody());
        equal(List.of(), api.listTasks(TaskQuery.builder().page(Integer.MAX_VALUE).pageSize(2).build()).getBody());
        equal(5, ((List<?>) api.listByPriority("HIGH").getBody()).size());
        equal(List.of(early.getBody()), api.listTasks(TaskQuery.builder().filter(task -> task.getId() == id(early))
                .sort(() -> java.util.Comparator.comparingInt(model.Task::getId)).build()).getBody());
        error(400, "VALIDATION_ERROR", api.listByPriority("urgent"));
        error(400, "VALIDATION_ERROR", api.listTasks(TaskQuery.builder().page(0).order("up").build()));
    }

    private static void events() {
        var strategies = ParserFactory.offline();
        var service = new TaskService(REPOSITORY, strategies.parser(), strategies.breakdown());
        var audit = new AuditTrailListener();
        var deleted = new AtomicInteger();
        service.addListener(audit);
        service.addListener((event, task) -> {
            if (TaskService.DELETED.equals(event)) {
                deleted.incrementAndGet();
            }
        });
        TaskApi api = new TaskApi(service);
        int id = id(api.createTask(request("Observe"), null));
        api.createSubtask(id, request("Child"));
        var done = new TaskRequest("Done", "Finished", "true", null, null);
        api.updateTask(id, done);
        api.updateTask(id, done);
        equal(2, audit.count(TaskService.CREATED));
        equal(2, audit.count(TaskService.UPDATED));
        equal(1, audit.count(TaskService.COMPLETED));
        service.removeListener(audit);
        api.deleteTask(id);
        equal(0, audit.count(TaskService.DELETED));
        equal(2, deleted.get());
    }

    private static void offlineDates() {
        var parser = new RuleBasedTaskParser();
        equal("2028-02-29", parser.parse("Water plants tomorrow", "2028-02-28").dueDate());
        var monthly = parser.parse("Pay rent on the 1st of every month", "2026-12-13");
        equal("2027-01-01", monthly.dueDate());
        equal("monthly", monthly.recurrence());
    }

    private static void concurrentReplay() throws Exception {
        var client = new FakeLlmClient(VALID_REPLY);
        TaskApi api = api(ParserFactory.withClient(client));
        var executor = Executors.newFixedThreadPool(4);
        try {
            Callable<ApiResponse> retry = () -> api.createTaskFromText("Water plants", "concurrent");
            var results = executor.invokeAll(List.of(retry, retry, retry, retry), 5, TimeUnit.SECONDS);
            var original = results.get(0).get();
            status(201, original);
            for (var result : results) {
                equal(original, result.get());
            }
            equal(1, client.calls());
            equal(1, REPOSITORY.findAll().size());
        } finally {
            executor.shutdownNow();
        }
    }

    private static TaskApi api(ParserFactory.Strategies strategies) {
        return new TaskApi(new TaskService(REPOSITORY, strategies.parser(), strategies.breakdown()));
    }

    private static TaskRequest request(String title) {
        return new TaskRequest(title, "Description", "false", null, null);
    }

    private static void check(String name, CheckedTest test) {
        REPOSITORY.findAll().forEach(task -> REPOSITORY.delete(task.getId()));
        try {
            test.run();
            System.out.println("PASS " + name);
        } catch (Exception | AssertionError failure) {
            failures++;
            System.out.println("FAIL " + name + " (" + failure + ")");
        }
    }

    private static Map<?, ?> error(int status, String code, ApiResponse response) {
        status(status, response);
        equal(1, map(response).size());
        var error = (Map<?, ?>) map(response).get("error");
        equal(3, error.size());
        equal(code, error.get("code"));
        equal(true, error.get("message") instanceof String);
        equal(true, error.get("details") instanceof List<?>);
        return error;
    }

    private static Map<?, ?> map(ApiResponse response) { return (Map<?, ?>) response.getBody(); }
    private static int id(ApiResponse response) { return (int) map(response).get("id"); }
    private static void status(int expected, ApiResponse response) { equal(expected, response.getStatus()); }

    private static void equal(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    @FunctionalInterface
    private interface CheckedTest {
        void run() throws Exception;
    }
}
