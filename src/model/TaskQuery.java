package model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TaskQuery {
    private final Boolean completed;
    private final Priority priority;
    private final String search;
    private final String sortBy;
    private final String order;
    private final int page;
    private final int pageSize;
    private final List<TaskFilter> filters;
    private final SortStrategy sort;

    private TaskQuery(Builder builder) {
        completed = builder.completed;
        priority = builder.priority;
        search = builder.search;
        sortBy = builder.sortBy;
        order = builder.order;
        page = builder.page;
        pageSize = builder.pageSize;
        filters = List.copyOf(builder.filters);
        sort = builder.sort;
    }

    public Boolean completed() { return completed; }
    public Priority priority() { return priority; }
    public String search() { return search; }
    public String sortBy() { return sortBy; }
    public String order() { return order; }
    public int page() { return page; }
    public int pageSize() { return pageSize; }
    public List<TaskFilter> filters() { return filters; }
    public SortStrategy sort() { return sort; }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private Boolean completed;
        private Priority priority;
        private String search;
        private String sortBy = "createdAt";
        private String order = "asc";
        private int page = 1;
        private int pageSize = 10;
        private final List<TaskFilter> filters = new ArrayList<>();
        private SortStrategy sort;

        public Builder completed(Boolean value) { completed = value; return this; }
        public Builder priority(Priority value) { priority = value; return this; }
        public Builder search(String value) { search = value; return this; }
        public Builder sortBy(String value) { sortBy = value; return this; }
        public Builder order(String value) { order = value; return this; }
        public Builder page(int value) { page = value; return this; }
        public Builder pageSize(int value) { pageSize = value; return this; }

        public Builder filter(TaskFilter filter) {
            filters.add(Objects.requireNonNull(filter));
            return this;
        }

        public Builder sort(SortStrategy strategy) {
            sort = Objects.requireNonNull(strategy);
            return this;
        }

        public TaskQuery build() { return new TaskQuery(this); }
    }
}
