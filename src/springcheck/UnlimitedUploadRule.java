package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class UnlimitedUploadRule implements Rule {
    private static final Pattern UNLIMITED = Pattern.compile(
            "^\\s*spring\\.servlet\\.multipart\\.max-(?:file|request)-size\\s*[=:]\\s*([\"']?)-1\\1\\s*(?:#.*)?$");
    private static final Pattern NESTED_YAML = Pattern.compile(
            "^\\s*max-(?:file|request)-size\\s*:\\s*([\"']?)-1\\1\\s*(?:#.*)?$");

    @Override
    public String name() {
        return "unlimited-upload";
    }

    @Override
    public boolean checks(String file) {
        String name = file.substring(file.lastIndexOf('/') + 1);
        return name.startsWith("application")
                && (name.endsWith(".properties") || isYaml(name))
                && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            boolean found = UNLIMITED.matcher(line).matches()
                    || (isYaml(file) && NESTED_YAML.matcher(line).matches() && inMultipart(lines, i));
            if (found) {
                problems.add(new Problem(file, i + 1, name(),
                        "The multipart upload limit is -1, so anyone can upload a file of any size and fill the disk or memory. Set a limit such as 10MB."));
            }
        }
        return problems;
    }

    private static boolean isYaml(String file) {
        return file.endsWith(".yml") || file.endsWith(".yaml");
    }

    private static boolean inMultipart(List<String> lines, int index) {
        int keyIndent = indent(lines.get(index));
        for (int i = index - 1; i >= 0; i--) {
            String line = lines.get(i);
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            if (indent(line) < keyIndent) {
                return trimmed.matches("multipart\\s*:(?:\\s*(?:#.*)?)?");
            }
        }
        return false;
    }

    private static int indent(String line) {
        int i = 0;
        while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
            i++;
        }
        return i;
    }
}
