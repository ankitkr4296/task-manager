package parser;

import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;

public final class RuleBasedTaskParser implements TaskParser {
    private static final Pattern TOMORROW = Pattern.compile("\\btomorrow\\b");
    private static final Pattern FIRST = Pattern.compile("\\b1st\\b");

    @Override
    public ParsedTask parse(String text, String today) {
        String lower = text.toLowerCase(Locale.ROOT);
        LocalDate date = LocalDate.parse(today);
        boolean monthly = lower.contains("every month");
        String dueDate = null;
        if (TOMORROW.matcher(lower).find()) {
            dueDate = date.plusDays(1).toString();
        } else if (FIRST.matcher(lower).find()) {
            dueDate = (date.getDayOfMonth() == 1 ? date : date.plusMonths(1).withDayOfMonth(1)).toString();
        }
        return new ParsedTask(text.strip(), text.strip(), dueDate, monthly ? "monthly" : null);
    }
}
