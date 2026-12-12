package repository;

import model.Task;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class InMemoryTaskRepository implements TaskRepository {
    private static final InMemoryTaskRepository INSTANCE = new InMemoryTaskRepository();
    private final Map<Integer, Task> tasks = new LinkedHashMap<>();
    private int nextId = 1;

    private InMemoryTaskRepository() {}
    public static InMemoryTaskRepository getInstance() { return INSTANCE; }

    @Override
    public synchronized Task save(Task task) {
        return saveAll(List.of(task)).get(0);
    }

    @Override
    public synchronized List<Task> saveAll(List<Task> batch) {
        int next = nextId;
        List<Task> saved = new ArrayList<>();
        for (Task task : batch) {
            saved.add(task.getId() == 0 ? task.toBuilder().id(next++).build() : task);
        }
        saved.forEach(task -> tasks.put(task.getId(), task));
        nextId = next;
        return List.copyOf(saved);
    }

    @Override
    public synchronized Optional<Task> findById(int id) {
        return Optional.ofNullable(tasks.get(id));
    }

    @Override
    public synchronized List<Task> findAll() {
        return List.copyOf(tasks.values());
    }

    @Override
    public synchronized void delete(int id) {
        tasks.remove(id);
        tasks.values().removeIf(task -> Objects.equals(task.getParentId(), id));
    }
}
