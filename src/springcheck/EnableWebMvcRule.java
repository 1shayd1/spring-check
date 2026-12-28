package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class EnableWebMvcRule implements Rule {
    private static final Pattern ENABLE_WEB_MVC = Pattern.compile(
            "@\\s*(?:org\\.springframework\\.web\\.servlet\\.config\\.annotation\\.)?EnableWebMvc(?![\\p{javaJavaIdentifierPart}.])");

    @Override
    public String name() {
        return "enable-web-mvc";
    }

    @Override
    public boolean checks(String file) {
        return file.endsWith(".java") && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        boolean blockComment = false;
        boolean textBlock = false;
        for (int lineNumber = 0; lineNumber < lines.size(); lineNumber++) {
            String line = lines.get(lineNumber);
            boolean found = false;
            for (int i = 0; i < line.length();) {
                char c = line.charAt(i);
                if (blockComment) {
                    int end = line.indexOf("*/", i);
                    if (end < 0) {
                        break;
                    }
                    blockComment = false;
                    i = end + 2;
                } else if (textBlock) {
                    if (c == '\\') {
                        i += 2;
                    } else if (line.startsWith("\"\"\"", i)) {
                        textBlock = false;
                        i += 3;
                    } else {
                        i++;
                    }
                } else if (line.startsWith("//", i)) {
                    break;
                } else if (line.startsWith("/*", i)) {
                    blockComment = true;
                    i += 2;
                } else if (line.startsWith("\"\"\"", i)) {
                    textBlock = true;
                    i += 3;
                } else if (c == '"' || c == '\'') {
                    i = afterQuote(line, i);
                } else {
                    if (c == '@' && ENABLE_WEB_MVC.matcher(line).region(i, line.length()).lookingAt()) {
                        found = true;
                    }
                    i++;
                }
            }
            if (found) {
                problems.add(new Problem(file, lineNumber + 1, name(),
                        "@EnableWebMvc takes over Spring Boot's MVC auto-configuration. Remove the annotation and keep WebMvcConfigurer to customize MVC."));
            }
        }
        return problems;
    }

    /** Skip an ordinary string or character literal, including escaped quotes. */
    private static int afterQuote(String line, int open) {
        char quote = line.charAt(open);
        for (int i = open + 1; i < line.length(); i++) {
            if (line.charAt(i) == '\\') {
                i++;
            } else if (line.charAt(i) == quote) {
                return i + 1;
            }
        }
        return line.length();
    }
}
