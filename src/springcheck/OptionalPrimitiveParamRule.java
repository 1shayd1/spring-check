package springcheck;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OptionalPrimitiveParamRule implements Rule {
    private static final Pattern REQUEST_PARAM =
            Pattern.compile("@(?:org\\.springframework\\.web\\.bind\\.annotation\\.)?RequestParam\\b");
    private static final Pattern REQUIRED_FALSE =
            Pattern.compile("\\brequired\\s*=\\s*false\\b");
    private static final Pattern DEFAULT_VALUE =
            Pattern.compile("\\bdefaultValue\\s*=");
    private static final Pattern ANNOTATION = Pattern.compile("@[\\w.]+");
    // Not boolean: Spring uses false for a missing boolean parameter.
    private static final Pattern PRIMITIVE =
            Pattern.compile("(int|long|short|byte|double|float|char)\\b");

    @Override
    public String name() {
        return "optional-primitive-param";
    }

    @Override
    public boolean checks(String file) {
        return file.endsWith(".java") && !file.contains("src/test/");
    }

    @Override
    public List<Problem> run(String file, List<String> lines) {
        String code = code(String.join("\n", lines));
        List<Problem> problems = new ArrayList<>();
        Matcher matcher = REQUEST_PARAM.matcher(code);
        while (matcher.find()) {
            int index = skipWhitespace(code, matcher.end());
            String arguments = "";
            if (index < code.length() && code.charAt(index) == '(') {
                int end = closingParen(code, index);
                if (end == -1) {
                    continue;
                }
                arguments = code.substring(index + 1, end);
                index = end + 1;
            }
            if (!REQUIRED_FALSE.matcher(arguments).find()
                    || DEFAULT_VALUE.matcher(arguments).find()) {
                continue;
            }
            String type = parameterType(code, index);
            if (type != null) {
                problems.add(new Problem(file, line(code, matcher.start()), name(),
                        "@RequestParam(required = false) on a primitive " + type
                                + " fails when the parameter is missing, because null cannot go into a "
                                + type + ". Use the wrapper type or add a defaultValue."));
            }
        }
        return problems;
    }

    /** The primitive type after the annotation, or null if it is not primitive. */
    private static String parameterType(String code, int index) {
        index = skipWhitespace(code, index);
        // Other annotations and final can sit between @RequestParam and the type.
        while (index < code.length()) {
            if (code.charAt(index) == '@') {
                Matcher annotation = ANNOTATION.matcher(code);
                annotation.region(index, code.length());
                if (!annotation.lookingAt()) {
                    return null;
                }
                index = skipWhitespace(code, annotation.end());
                if (index < code.length() && code.charAt(index) == '(') {
                    int end = closingParen(code, index);
                    if (end == -1) {
                        return null;
                    }
                    index = skipWhitespace(code, end + 1);
                }
            } else if (code.startsWith("final", index) && index + 5 < code.length()
                    && !Character.isJavaIdentifierPart(code.charAt(index + 5))) {
                index = skipWhitespace(code, index + 5);
            } else {
                break;
            }
        }
        Matcher primitive = PRIMITIVE.matcher(code);
        primitive.region(index, code.length());
        if (!primitive.lookingAt()) {
            return null;
        }
        int after = skipWhitespace(code, primitive.end());
        // int[] and int... are arrays, which can be null.
        if (code.startsWith("[]", after) || code.startsWith("...", after)) {
            return null;
        }
        // So is the C-style int pages[].
        Matcher name = Pattern.compile("[A-Za-z_$][\\w$]*").matcher(code);
        name.region(after, code.length());
        if (name.lookingAt() && code.startsWith("[]", skipWhitespace(code, name.end()))) {
            return null;
        }
        return primitive.group(1);
    }

    private static int closingParen(String code, int open) {
        int depth = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private static int skipWhitespace(String code, int index) {
        while (index < code.length() && Character.isWhitespace(code.charAt(index))) {
            index++;
        }
        return index;
    }

    private static int line(String code, int index) {
        int line = 1;
        for (int i = 0; i < index; i++) {
            if (code.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }

    /** The code with strings and comments blanked out, keeping line breaks. */
    private static String code(String text) {
        StringBuilder result = new StringBuilder(text);
        int i = 0;
        while (i < text.length()) {
            int end;
            if (text.startsWith("\"\"\"", i)) {
                end = text.indexOf("\"\"\"", i + 3);
                end = end == -1 ? text.length() : end + 3;
            } else if (text.startsWith("//", i)) {
                end = text.indexOf('\n', i);
                end = end == -1 ? text.length() : end;
            } else if (text.startsWith("/*", i)) {
                end = text.indexOf("*/", i + 2);
                end = end == -1 ? text.length() : end + 2;
            } else if (text.charAt(i) == '"' || text.charAt(i) == '\'') {
                end = quotedEnd(text, i);
            } else {
                i++;
                continue;
            }
            for (int j = i; j < end; j++) {
                if (result.charAt(j) != '\n') {
                    result.setCharAt(j, ' ');
                }
            }
            i = end;
        }
        return result.toString();
    }

    private static int quotedEnd(String text, int start) {
        char quote = text.charAt(start);
        for (int i = start + 1; i < text.length(); i++) {
            if (text.charAt(i) == '\\') {
                i++;
            } else if (text.charAt(i) == quote || text.charAt(i) == '\n') {
                return i + 1;
            }
        }
        return text.length();
    }
}
