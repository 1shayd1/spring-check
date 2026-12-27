package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class OpenCorsRule implements Rule {
    private static final Pattern ANNOTATION = Pattern.compile("@CrossOrigin\\b");
    // Arguments that say nothing about the origin, such as allowedHeaders = "*" or methods = {GET, POST}.
    private static final Pattern OTHER_ARGUMENT = Pattern.compile(
            "\\b(?:allowedHeaders|exposedHeaders|methods|allowCredentials|allowPrivateNetwork|maxAge)\\s*=\\s*"
                    + "(?:\\{[^}]*\\}|\"[^\"]*\"|[^,{\"]+)");
    private static final Pattern STAR_ORIGIN = Pattern.compile("\"\\*\"");

    @Override
    public String name() {
        return "open-cors";
    }

    @Override
    public boolean checks(String file) {
        return file.endsWith(".java") && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.startsWith("//") || line.startsWith("*")) {
                continue; // comment
            }
            var matcher = ANNOTATION.matcher(lines.get(i));
            if (!matcher.find() || inString(lines.get(i), matcher.start())) {
                continue;
            }
            // Without the other arguments, only the origins are left: "*", trusted ones or none.
            String origins = OTHER_ARGUMENT.matcher(arguments(lines, i, matcher.end())).replaceAll("");
            boolean open = origins.replace(",", "").isBlank() || STAR_ORIGIN.matcher(origins).find();
            if (open) {
                problems.add(new Problem(file, i + 1, name(),
                        "@CrossOrigin here lets any website call this API. "
                                + "Name the origins you trust, for example @CrossOrigin(origins = \"https://example.com\")."));
            }
        }
        return problems;
    }

    /** The text between the parentheses after the annotation, which can cover several lines. Empty without them. */
    private static String arguments(List<String> lines, int index, int from) {
        String text = lines.get(index).substring(from);
        if (!text.strip().startsWith("(")) {
            return "";
        }
        StringBuilder arguments = new StringBuilder();
        boolean inString = false;
        int depth = 0;
        for (int line = index; line < lines.size(); line++) {
            text = line == index ? text : lines.get(line);
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '"') {
                    inString = !inString;
                } else if (!inString && text.startsWith("//", i)) {
                    break;
                } else if (!inString && c == '(' && depth++ == 0) {
                    continue; // the first parenthesis
                } else if (!inString && c == ')' && --depth == 0) {
                    return arguments.toString();
                }
                arguments.append(c);
            }
            arguments.append(' ');
        }
        return arguments.toString();
    }

    private static boolean inString(String line, int index) {
        return line.substring(0, index).chars().filter(c -> c == '"').count() % 2 == 1;
    }
}
