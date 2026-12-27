package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ReadOnlyWriteRule implements Rule {
    private static final Pattern ANNOTATION = Pattern.compile(
    "^@Transactional\\s*\\(\\s*"
    + "(?:[^)]*,\\s*)?"
    + "readOnly\\s*=\\s*true\\s*"
    + "(?:,[^)]*)?\\)(?:\\s+|$).*");
    
    private static final Pattern WRITE_METHOD = Pattern.compile(
    "^(?:@\\w+(?:\\([^)]*\\))?\\s+)*"
    + "(?:(?:public|private|protected|static|final|synchronized|abstract|native|default|strictfp)\\s+)*"
    + "[\\w.<>,?\\[\\] ]+\\s+"
    + "(?:save|update|delete|create|insert|remove)\\w*\\s*\\(.*$");

    @Override
    public String name() {
        return "readonly-write";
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
            if (ANNOTATION.matcher(line).matches()
                    && WRITE_METHOD.matcher(declaration(lines, i)).matches()) {
                problems.add(new Problem(file, i + 1, name(),
                        "@Transactional(readOnly = true) is on a method that may write data. "
                        + "Remove readOnly = true if the method performs write operations."));
            }
        }
        return problems;
    }

    private static String declaration(List<String> lines, int start) {
        String rest = lines.get(start).trim().replaceFirst("^@Transactional(?:\\s*\\([^)]*\\))?", "").trim();
        int next = start + 1;
        while (next < lines.size() &&
        (rest.isEmpty() || rest.matches("@\\w+(?:\\([^)]*\\))?"))) {
         rest = lines.get(next).trim();
        next++;
}
        return rest;
    }
}
