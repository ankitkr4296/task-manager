package repository;

import model.Task;
import java.util.List;
import java.util.Optional;

/** Implementations synchronize task mutations and snapshots on the repository instance. */
public interface TaskRepository {
    Task save(Task task);
    List<Task> saveAll(List<Task> tasks);
    Optional<Task> findById(int id);
    List<Task> findAll();
    void delete(int id);
}
