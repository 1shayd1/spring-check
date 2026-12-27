package springcheck;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CircularReferencesRule implements Rule {
    private static final String KEY = "spring.main.allow-circular-references";
    private static final Pattern PROPERTY = Pattern.compile(
            "^[ \\t]*" + Pattern.quote(KEY) + "(?:[ \\t]*[=:][ \\t]*|[ \\t]+)true[ \\t]*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MAPPING = Pattern.compile("([A-Za-z0-9_.-]+)[ \\t]*:(?:[ \\t]+(.*))?");
    private static final Pattern TRUE = Pattern.compile("([\"']?)true\\1(?:[ \\t]+#.*)?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCUMENT = Pattern.compile("(?:---|\\.\\.\\.)(?:[ \\t]+#.*)?[ \\t]*");

    // A null path marks a scalar, sequence or unsupported mapping; its contents
    // must not be mistaken for configuration keys.
    private record Parent(int indent, String path) {}

    @Override
    public String name() {
        return "circular-references";
    }

    @Override
    public boolean checks(String file) {
        String name = file.substring(file.lastIndexOf('/') + 1);
        boolean settings = name.startsWith("application") || name.startsWith("bootstrap");
        return settings && (name.endsWith(".properties") || name.endsWith(".yaml") || name.endsWith(".yml"))
                && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        if (file.endsWith(".properties")) {
            return properties(file, lines);
        }
        List<Problem> problems = new ArrayList<>();
        Deque<Parent> parents = new ArrayDeque<>();
        // This is a line/indentation check of ordinary unquoted block mapping
        // keys (including dotted keys), not a full YAML parser.
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String content = line.stripLeading();
            if (content.isBlank() || content.startsWith("#")) {
                continue;
            }
            int indent = line.length() - content.length();
            if (indent == 0 && DOCUMENT.matcher(content).matches()) {
                parents.clear();
                continue;
            }
            while (!parents.isEmpty() && parents.peek().indent() >= indent) {
                parents.pop();
            }
            String prefix = parents.isEmpty() ? "" : parents.peek().path();
            Matcher mapping = MAPPING.matcher(content);
            String path = null;
            if (prefix != null && line.substring(0, indent).chars().allMatch(c -> c == ' ') && mapping.matches()) {
                path = prefix.isEmpty() ? mapping.group(1) : prefix + "." + mapping.group(1);
                String value = mapping.group(2) == null ? "" : mapping.group(2).strip();
                if (KEY.equalsIgnoreCase(path) && TRUE.matcher(value).matches()) {
                    problems.add(problem(file, i + 1));
                }
                if (!value.isEmpty() && !value.startsWith("#")) {
                    path = null;
                }
            }
            parents.push(new Parent(indent, path));
        }
        return problems;
    }

    private List<Problem> properties(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        boolean continued = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String content = line.stripLeading();
            if (!continued && (content.isBlank() || content.startsWith("#") || content.startsWith("!"))) {
                continue;
            }
            if (!continued && PROPERTY.matcher(line).matches()) {
                problems.add(problem(file, i + 1));
            }
            // A line after an odd number of trailing backslashes is part of the
            // previous property value, not a separate setting.
            int end = line.length();
            while (end > 0 && line.charAt(end - 1) == '\\') {
                end--;
            }
            continued = (line.length() - end) % 2 == 1;
        }
        return problems;
    }

    private Problem problem(String file, int line) {
        return new Problem(file, line, name(),
                "Allowing circular references can hide bean dependency cycles. Break the cycle and remove spring.main.allow-circular-references=true.");
    }
}
