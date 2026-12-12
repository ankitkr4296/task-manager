# Task API contract

Every `TaskApi` method returns an `ApiResponse` with a numeric status and a JSON-compatible body. `ApiResponse.toJson()` wraps these as `{"status":201,"body":{...}}`. Task objects contain `id`, `title`, `description`, `completed`, `dueDate`, `priority`, `parentId`, and `createdAt`. IDs start at 1. `createdAt` is epoch milliseconds. An absent date or parent is JSON null.

## Shared parameters

| Parameter | Type | Rules |
|---|---|---|
| `title` | String | Required, nonblank |
| `description` | String | Required, nonblank |
| `completed` | String | Required, exactly `"true"` or `"false"` |
| `dueDate` | String | Optional. Use null or a real `YYYY-MM-DD` date |
| `priority` | String | Optional. Use null for MEDIUM or supply LOW, MEDIUM, or HIGH |
| `id`, `parentId` | int | ID of an existing task for operations that accept it |
| `idempotencyKey` | String | Optional. Pass null to run without replay protection |

The three idempotent operations share a key namespace. A key and exact request replay the original successful response, even if the task later changes or is deleted. The fingerprint includes the operation and all raw request values. A different operation or request with the same key returns 422. Failed requests leave the key available to retry.

## Operations

The examples below show the status and response body. The full task JSON is shown for `createTask`. Subsequent examples use task IDs in prose to identify the task objects returned.

### Create a task

`ApiResponse createTask(TaskRequest request, String idempotencyKey)`

Creates a root task from the shared `TaskRequest` fields.

- Example call `api.createTask(new TaskRequest("Pay rent", "Monthly rent", "false", "2027-01-01", "HIGH"), "rent-001")`
- **201** returns the created task.

```json
{"status":201,"body":{"id":1,"title":"Pay rent","description":"Monthly rent","completed":false,"dueDate":"2027-01-01","priority":"HIGH","parentId":null,"createdAt":1797101608337}}
```

- **400**, **422**, **500**. A blank title returns 400 with a `title` field issue, as shown in the error example.

### Read a task

`ApiResponse getTask(int id)`

- Example call `api.getTask(1)`
- **200** returns task 1 as an object.
- **404**, **500**. An unknown ID such as 99 returns 404 `NOT_FOUND`, with message `Task 99 was not found`.

### List tasks

`ApiResponse listTasks(TaskQuery query)`

Returns root tasks and subtasks. A null query uses the defaults.

| Query field | Type | Rules |
|---|---|---|
| `completed` | Boolean | Optional exact status filter |
| `priority` | Priority | Optional exact priority filter |
| `search` | String | Optional case-insensitive substring of title or description |
| `sortBy` | String | `createdAt` (default) or `dueDate` |
| `order` | String | `asc` (default) or `desc` |
| `page` | int | Minimum 1, default 1 |
| `pageSize` | int | Minimum 1, default 10 |
| `filter(...)` | TaskFilter | Optional additional filter. All configured filters must match |
| `sort(...)` | SortStrategy | Optional override for `sortBy` and `order` |

Sorting occurs before pagination. Date sorts place undated tasks last in either direction. Ties break by ascending task ID.

- Example call `api.listTasks(TaskQuery.builder().search("rent").page(1).pageSize(5).build())`
- **200** returns an array of matching task objects. A page beyond the results returns `{"status":200,"body":[]}`.
- **400**, **500**. A page of 0 returns 400 `VALIDATION_ERROR` with a `page` field issue.

### Update a task

`ApiResponse updateTask(int id, TaskRequest request)`

Replaces the editable fields using the shared request rules. ID, creation time, and parent link are preserved. Null optional fields clear the date and reset priority to MEDIUM.

- Example call `api.updateTask(1, new TaskRequest("Pay rent", "Monthly rent", "true", "2027-01-01", "HIGH"))`
- **200** returns task 1 with `completed: true`.
- **400**, **404**, **500**. A completed value of `"TRUE"` returns 400 `VALIDATION_ERROR` with a `completed` field issue.

### Delete a task

`ApiResponse deleteTask(int id)`

Deletes the specified task along with its subtasks.

- Example call `api.deleteTask(1)`
- **200** returns `{"status":200,"body":{"id":1,"deleted":true}}`.
- **404**, **500**. A second delete of the same ID returns 404 `NOT_FOUND`.

### Create a task from text

`ApiResponse createTaskFromText(String text, String idempotencyKey)`

Parses nonblank text into a root task. Tasks created this way start open with MEDIUM priority. The parser may identify recurrence metadata. The task uses the extracted due date.

- Example call `api.createTaskFromText("Water the plants tomorrow", "plants-001")`
- **201** returns a task object with a due date one day after the reference date for this example.
- **400**, **422**, **500**, **502**, **503**. A model reply with an impossible date returns 502 `BAD_GATEWAY` with a `dueDate` field issue.

### Create a subtask

`ApiResponse createSubtask(int parentId, TaskRequest request)`

Creates a child of an existing root task using the shared request fields.

- Example call `api.createSubtask(1, new TaskRequest("Find lease", "Open lease", "false", null, null))`
- **201** returns the child object with `parentId: 1`.
- **400**, **404**, **500**. Passing a subtask's ID as the parent returns 400 `VALIDATION_ERROR` with a `parentId` field issue.

### List subtasks

`ApiResponse listSubtasks(int parentId)`

Lists the direct children of an existing task.

- Example call `api.listSubtasks(1)`
- **200** returns an array of child task objects in creation order. An existing task with zero children returns `{"status":200,"body":[]}`.
- **404**, **500**. An unknown parent ID returns 404 `NOT_FOUND`.

### Break down a task

`ApiResponse breakDownTask(int id, String idempotencyKey)`

Generates children for an existing root task. The service validates the complete batch before saving it.

- Example call `api.breakDownTask(1, "plan-001")`
- **201** returns an array of created child objects. A task described as `Check balance and send payment` produces two children in offline mode.
- **400**, **404**, **422**, **500**, **502**, **503**. A generated line with a blank description returns 502 `BAD_GATEWAY` with a `description` field issue and creates zero children.

### List by priority

`ApiResponse listByPriority(String level)`

Returns all tasks at the requested level in ascending ID order. Use exactly `LOW`, `MEDIUM`, or `HIGH`.

- Example call `api.listByPriority("HIGH")`
- **200** returns an array of matching task objects. An empty result returns `{"status":200,"body":[]}`.
- **400**, **500**. The value `"urgent"` returns 400 `VALIDATION_ERROR` with a `priority` field issue.

## Errors

```json
{
  "status": 400,
  "body": {
    "error": {
      "code": "VALIDATION_ERROR",
      "message": "Validation failed",
      "details": [{"field": "title", "issue": "must not be empty"}]
    }
  }
}
```

`code` and `message` are strings. `details` is always an array and is empty for errors without field issues. Each field issue has string values for `field` and `issue`.

| Status | Code | Meaning |
|---:|---|---|
| 400 | `VALIDATION_ERROR` | An input or subtask nesting rule failed |
| 404 | `NOT_FOUND` | The requested task or parent is missing |
| 422 | `CONFLICT` | The key belongs to a different successful request |
| 500 | `INTERNAL_ERROR` | An unexpected failure occurred |
| 502 | `BAD_GATEWAY` | The model call failed, timed out, or yielded invalid output |
| 503 | `SERVICE_UNAVAILABLE` | `LLM_API_KEY` is missing in model mode |
