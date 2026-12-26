package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class HealthDetailsRule implements Rule {
    private static final Pattern PROPERTY = setting(
            "management\\.endpoint\\.health\\.show-?details");
    private static final Pattern YAML = setting(
            "(?:(?:(?:management\\.)?endpoint\\.)?health\\.)?show-?details");

    @Override
    public String name() {
        return "health-details";
    }

    @Override
    public boolean checks(String file) {
        String name = file.substring(file.lastIndexOf('/') + 1);
        boolean settings = name.startsWith("application") || name.startsWith("bootstrap");
        return settings && (name.endsWith(".properties") || isYaml(name)) && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        // In YAML the setting is usually nested, so its own line has only the last part of the name.
        Pattern setting = isYaml(file) ? YAML : PROPERTY;
        List<Problem> problems = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (setting.matcher(lines.get(i)).matches()) {
                problems.add(new Problem(file, i + 1, name(),
                        "Health details show anyone who calls /actuator/health your database type, disk space and the state of every service you depend on. Use when-authorized, or never."));
            }
        }
        return problems;
    }

    private static boolean isYaml(String file) {
        return file.endsWith(".yml") || file.endsWith(".yaml");
    }

    private static Pattern setting(String name) {
        return Pattern.compile("^\\s*" + name + "\\s*[=:]\\s*([\"']?)always\\1\\s*(?:#.*)?$",
                Pattern.CASE_INSENSITIVE);
    }
}
