package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ObjectMapperInMethodRule implements Rule {
    private static final Pattern NEW_MAPPER = Pattern.compile("\\bnew\\s+ObjectMapper\\s*\\(");
    // A field is created once, so it is fine: a modifier before the type, or a
    // package-private field declaration at class level (four spaces or less).
    private static final Pattern FIELD = Pattern.compile(
            "^\\s*(?:private|protected|public|static|final)\\b[^=;]*\\bObjectMapper\\s+\\w+\\s*="
                    + "|^ {0,4}ObjectMapper\\s+\\w+\\s*=");
    // The first line of a constructor, or a static block. Both run once for a bean.
    private static final Pattern RUNS_ONCE = Pattern.compile(
            "^\\s*(?:(?:public|protected|private)\\s+)?[A-Z]\\w*\\s*\\(|^\\s*static\\s*\\{");
    private static final Pattern BLOCK = Pattern.compile("^\\s*(?:\\}\\s*)?(?:if|else|for|while|do|try|catch|finally|switch|synchronized|case|default)\\b|->");
    private static final Pattern BEAN = Pattern.compile("^\\s*@Bean\\b");
    private static final Pattern TEXT = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])++'");
    private static final Pattern COMMENT = Pattern.compile("//.*|/\\*.*?(?:\\*/|$)");

    @Override
    public String name() {
        return "object-mapper-in-method";
    }

    @Override
    public boolean checks(String file) {
        return file.endsWith(".java") && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String code = code(lines.get(i));
            if (NEW_MAPPER.matcher(code).find() && !FIELD.matcher(code).find() && !runsOnce(lines, i)) {
                problems.add(new Problem(file, i + 1, name(),
                        "This creates a new ObjectMapper on every call and ignores the one Spring Boot "
                                + "configures. Inject the ObjectMapper bean instead."));
            }
        }
        return problems;
    }

    /** Whether the line is in a constructor, a static block or a @Bean method, which create the mapper only once. */
    private static boolean runsOnce(List<String> lines, int index) {
        int head = methodHead(lines, index);
        if (head == -1) {
            return false;
        }
        if (RUNS_ONCE.matcher(code(lines.get(head))).find()) {
            return true;
        }
        // The annotations are above the method, up to a blank line or the end of the code before it.
        for (int i = head; i >= 0; i--) {
            String code = code(lines.get(i)).trim();
            if (BEAN.matcher(code).find()) {
                return true;
            }
            if (i < head && (lines.get(i).isBlank() || code.endsWith(";") || code.endsWith("{") || code.endsWith("}"))) {
                return false;
            }
        }
        return false;
    }

    /** The line where the method around the given line starts, found by its smaller indentation, or -1. */
    private static int methodHead(List<String> lines, int index) {
        int indentation = indentation(lines.get(index));
        for (int i = index - 1; i >= 0; i--) {
            String code = code(lines.get(i));
            if (code.isBlank() || indentation(lines.get(i)) >= indentation) {
                continue;
            }
            indentation = indentation(lines.get(i));
            if (!BLOCK.matcher(code).find() && code.contains("(") || RUNS_ONCE.matcher(code).find()) {
                return i;
            }
        }
        return -1;
    }

    private static int indentation(String line) {
        return line.length() - line.stripLeading().length();
    }

    /** The line without strings and comments. */
    private static String code(String line) {
        if (line.trim().startsWith("*")) {
            return ""; // inside a block comment
        }
        String withoutText = TEXT.matcher(line).replaceAll("\"\"");
        return COMMENT.matcher(withoutText).replaceAll("");
    }
}
