package api;

import exception.ApiException;
import exception.BadGatewayException;
import exception.FieldIssue;
import exception.ValidationException;
import java.util.List;
import java.util.Map;

public final class ErrorResponseFactory {
    private ErrorResponseFactory() {}

    public static ApiResponse from(ApiException exception) {
        List<FieldIssue> issues = List.of();
        if (exception instanceof ValidationException validation) {
            issues = validation.getIssues();
        } else if (exception instanceof BadGatewayException upstream) {
            issues = upstream.getIssues();
        }
        return error(exception.getStatus(), exception.getCode(), exception.getMessage(), issues);
    }

    public static ApiResponse fromUnexpected() {
        return error(500, "INTERNAL_ERROR", "An unexpected error occurred", List.of());
    }

    private static ApiResponse error(int status, String code, String message, List<FieldIssue> issues) {
        return new ApiResponse(status, Map.of("error", Map.of("code", code, "message", message,
                "details", issues.stream()
                        .map(issue -> Map.of("field", issue.getField(), "issue", issue.getIssue()))
                        .toList())));
    }
}
