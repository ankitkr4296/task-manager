package service.query;

import model.Task;
import model.SortStrategy;
import java.util.Comparator;

public record CreatedAtSort(boolean descending) implements SortStrategy {
    @Override
    public Comparator<Task> comparator() {
        Comparator<Task> byTime = Comparator.comparingLong(Task::getCreatedAt);
        return descending ? byTime.reversed() : byTime;
    }
}
