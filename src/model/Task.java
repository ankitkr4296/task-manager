package model;

import java.util.Objects;

public final class Task {
    private final int id;
    private final String title;
    private final String description;
    private final boolean completed;
    private final String dueDate;
    private final Priority priority;
    private final Integer parentId;
    private final long createdAt;

    private Task(Builder builder) {
        id = builder.id;
        title = requiredText(builder.title);
        description = requiredText(builder.description);
        completed = builder.completed;
        dueDate = builder.dueDate;
        priority = Objects.requireNonNull(builder.priority);
        parentId = builder.parentId;
        createdAt = builder.createdAt;
    }

    private static String requiredText(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Task text is required");
        }
        return value;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public boolean isCompleted() { return completed; }
    public String getDueDate() { return dueDate; }
    public Priority getPriority() { return priority; }
    public Integer getParentId() { return parentId; }
    public long getCreatedAt() { return createdAt; }

    public static Builder builder(String title, String description) {
        return new Builder(title, description);
    }

    public Builder toBuilder() {
        return builder(title, description).id(id).completed(completed).dueDate(dueDate)
                .priority(priority).parentId(parentId).createdAt(createdAt);
    }

    public static final class Builder {
        private final String title;
        private final String description;
        private int id;
        private boolean completed;
        private String dueDate;
        private Priority priority = Priority.MEDIUM;
        private Integer parentId;
        private long createdAt = System.currentTimeMillis();

        private Builder(String title, String description) {
            this.title = title;
            this.description = description;
        }

        public Builder id(int value) { id = value; return this; }
        public Builder completed(boolean value) { completed = value; return this; }
        public Builder dueDate(String value) { dueDate = value; return this; }
        public Builder priority(Priority value) { priority = value; return this; }
        public Builder parentId(Integer value) { parentId = value; return this; }
        public Builder createdAt(long value) { createdAt = value; return this; }
        public Task build() { return new Task(this); }
    }
}
