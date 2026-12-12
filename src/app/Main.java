package app;

import api.ApiResponse;
import api.TaskApi;
import event.AuditTrailListener;
import event.ConsoleLogListener;
import model.Priority;
import model.TaskQuery;
import model.TaskRequest;
import parser.ParserFactory;
import repository.InMemoryTaskRepository;
import service.TaskService;
import java.util.Map;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        System.out.println("Task Manager started");
        boolean useLlm = args.length > 0 && "--llm".equals(args[0]);
        ParserFactory.Strategies strategies = useLlm ? ParserFactory.fromEnvironment() : ParserFactory.offline();
        var repository = InMemoryTaskRepository.getInstance();
        var service = new TaskService(repository, strategies.parser(), strategies.breakdown());
        var audit = new AuditTrailListener();
        service.addListener(new ConsoleLogListener());
        service.addListener(audit);
        var api = new TaskApi(service);

        var rent = new TaskRequest("Pay rent", "Check balance and send payment", "false", "2027-01-01", "HIGH");
        var created = api.createTask(rent, "rent-001");
        show("createTask", created);
        show("createTask replay", api.createTask(rent, "rent-001"));
        show("Repository after replay", api.listTasks(null));

        int id = (int) ((Map<?, ?>) created.getBody()).get("id");
        show("getTask", api.getTask(id));
        show("listTasks", api.listTasks(TaskQuery.builder().completed(false).priority(Priority.HIGH)
                .search("RENT").sortBy("dueDate").order("desc").page(1).pageSize(1).build()));
        show("listByPriority", api.listByPriority("HIGH"));
        show("updateTask", api.updateTask(id, new TaskRequest(rent.title(), rent.description(),
                "true", rent.dueDate(), rent.priority())));
        show("createTaskFromText", api.createTaskFromText("Water the plants tomorrow", "plants-001"));
        show("createSubtask", api.createSubtask(id, new TaskRequest("Find lease", "Open lease",
                "false", null, null)));
        show("breakDownTask", api.breakDownTask(id, "plan-001"));
        show("listSubtasks", api.listSubtasks(id));
        show("Validation error", api.createTask(new TaskRequest("", "Monthly rent", "false", null, null), null));
        show("Repository before cascade", api.listTasks(null));

        int deletedBefore = audit.count(TaskService.DELETED);
        service.removeListener(audit);
        show("deleteTask", api.deleteTask(id));
        show("Repository after cascade", api.listTasks(null));
        System.out.printf("Removed audit listener delete count before and after: %d, %d%n",
                deletedBefore, audit.count(TaskService.DELETED));
    }

    private static void show(String operation, ApiResponse response) {
        System.out.println(operation + " " + response.toJson());
    }
}
