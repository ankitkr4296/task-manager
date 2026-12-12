package event;

import model.Task;

public final class ConsoleLogListener implements TaskEventListener {
    @Override
    public void onEvent(String eventType, Task task) {
        System.out.printf("%s task %d%n", eventType, task.getId());
    }
}
