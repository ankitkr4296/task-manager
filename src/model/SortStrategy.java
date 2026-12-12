package model;

import model.Task;
import java.util.Comparator;

@FunctionalInterface
public interface SortStrategy {
    Comparator<Task> comparator();
}
