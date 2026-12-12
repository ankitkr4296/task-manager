package service.query;

import model.Task;
import model.TaskFilter;
import java.util.Locale;

public final class SearchFilter implements TaskFilter {
    private final String needle;

    public SearchFilter(String search) {
        needle = search.toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean matches(Task task) {
        return task.getTitle().toLowerCase(Locale.ROOT).contains(needle)
                || task.getDescription().toLowerCase(Locale.ROOT).contains(needle);
    }
}
