package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class FinalTransactionalRule implements Rule {
    private static final Pattern ANNOTATION = Pattern.compile("^@Transactional(?:\\s*\\([^)]*\\))?(?:\\s+|$).*");
    private static final Pattern FINAL_METHOD = Pattern.compile(
            "^(?:@\\w+(?:\\([^)]*\\))?\\s+)*(?:(?:public|protected|static|synchronized)\\s+)*final\\s+[\\w.<>,?\\[\\] ]+\\s+\\w+\\s*\\(.*$");

    @Override
    public String name() {
        return "final-transactional";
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
                    && FINAL_METHOD.matcher(declaration(lines, i)).matches()) {
                problems.add(new Problem(file, i + 1, name(),
                        "@Transactional is on a final method, so Spring ignores it. Remove final, or move the method to another bean."));
            }
        }
        return problems;
    }

    private static String declaration(List<String> lines, int start) {
        String rest = lines.get(start).trim().replaceFirst("^@Transactional(?:\\s*\\([^)]*\\))?", "").trim();
        int next = start + 1;
        while (next < lines.size() && (rest.isEmpty() || rest.matches("@\\w+(?:\\([^)]*\\))?"))) {
            rest = lines.get(next).trim();
            next++;
        }
        return rest;
    }
}
