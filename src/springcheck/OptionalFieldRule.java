package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class OptionalFieldRule implements Rule {
    // A modifier other than final separates a field from a local variable.
    private static final Pattern FIELD = Pattern.compile(
            "^\\s*(?:@[\\w.]+(?:\\([^)]*\\))?\\s+)*(?:final\\s+)*"
                    + "(?:private|protected|public|static|volatile|transient)\\b(?:\\s+[\\w]+)*?\\s+"
                    + "Optional<[^;=(){}]*>\\s+\\w+\\s*[;=]");
    private static final Pattern PARAMETER =
            Pattern.compile("\\bOptional<[^;=(){}]*>\\s+\\w+\\s*[,)]");
    // Characters are matched too, so that '"' does not look like the start of a string.
    private static final Pattern TEXT = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])++'");
    private static final Pattern COMMENT = Pattern.compile("//.*|/\\*.*?(?:\\*/|$)");

    @Override
    public String name() {
        return "optional-field";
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
            if (FIELD.matcher(code).find()) {
                problems.add(new Problem(file, i + 1, name(),
                        "Optional as a field is not Serializable and adds an extra object. "
                                + "Use a plain nullable field and return Optional from the getter."));
            } else if (PARAMETER.matcher(code).find()) {
                problems.add(new Problem(file, i + 1, name(),
                        "Optional as a parameter forces every caller to wrap the value. "
                                + "Pass the plain value, or overload the method."));
            }
        }
        return problems;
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
