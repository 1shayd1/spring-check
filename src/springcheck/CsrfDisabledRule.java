package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class CsrfDisabledRule implements Rule {
    // CSRF protection turned off, in its three common forms:
    // http.csrf().disable()
    // http.csrf(csrf -> csrf.disable())
    // http.csrf(AbstractHttpConfigurer::disable)
    private static final Pattern DISABLED = Pattern.compile(
            "\\.csrf\\s*\\(\\s*\\)\\s*\\.disable\\s*\\("
                    + "|\\.csrf\\s*\\(\\s*\\w+\\s*->\\s*\\w+\\.disable\\s*\\(\\s*\\)\\s*\\)"
                    + "|\\.csrf\\s*\\(\\s*[\\w.]+\\s*::\\s*disable\\s*\\)");
    // Characters are matched too, so that '"' does not look like the start of a string.
    private static final Pattern TEXT = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])++'");
    private static final Pattern COMMENT = Pattern.compile("//.*|/\\*.*?(?:\\*/|$)");

    @Override
    public String name() {
        return "csrf-disabled";
    }

    @Override
    public boolean checks(String file) {
        return file.endsWith(".java") && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (DISABLED.matcher(code(lines.get(i))).find()) {
                problems.add(new Problem(file, i + 1, name(),
                        "CSRF protection is turned off here, so another site can make a logged-in "
                                + "user's browser send requests to this app. Keep it on unless this is "
                                + "a pure token-based API that does not use cookies."));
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
