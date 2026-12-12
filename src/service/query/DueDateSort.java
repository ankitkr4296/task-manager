package service.query;

import model.Task;
import model.SortStrategy;
import java.util.Comparator;

public record DueDateSort(boolean descending) implements SortStrategy {
    @Override
    public Comparator<Task> comparator() {
        Comparator<String> byDate = descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
        return Comparator.comparing(Task::getDueDate, Comparator.nullsLast(byDate));
    }
}
