package org.bmp.displaymusic.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.bmp.displaymusic.config.ConfigEnums.Element;

/**
 * Разобранные {@code layout.lines}: обычный текст, {@code {плейсхолдеры}} и {@code [необязательные группы]}.
 */
public final class LayoutTemplate {
    public record Segment(String text, Element element) {}

    private sealed interface Part permits Literal, Placeholder, Group {}

    private record Literal(String text) implements Part {}

    private record Placeholder(Element element) implements Part {}

    private record Group(List<Part> parts) implements Part {}

    private final List<List<Part>> lines;

    private LayoutTemplate(List<List<Part>> lines) {
        this.lines = lines;
    }

    public static LayoutTemplate parse(List<? extends String> source) {
        List<List<Part>> lines = new ArrayList<>();
        for (String line : source) {
            lines.add(parseParts(line, new int[] {0}, false));
        }
        return new LayoutTemplate(lines);
    }

    private static List<Part> parseParts(String s, int[] pos, boolean inGroup) {
        List<Part> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        while (pos[0] < s.length()) {
            char c = s.charAt(pos[0]++);
            if (c == '\\' && pos[0] < s.length()) {
                literal.append(s.charAt(pos[0]++));
            } else if (c == '{') {
                int end = s.indexOf('}', pos[0]);
                Element element = end < 0 ? null : Element.byPlaceholder(s.substring(pos[0], end).trim());
                if (element == null) {
                    literal.append(c);
                    continue;
                }
                flush(parts, literal);
                parts.add(new Placeholder(element));
                pos[0] = end + 1;
            } else if (c == '[' && !inGroup) {
                flush(parts, literal);
                parts.add(new Group(parseParts(s, pos, true)));
            } else if (c == ']' && inGroup) {
                break;
            } else {
                literal.append(c);
            }
        }
        flush(parts, literal);
        return parts;
    }

    private static void flush(List<Part> parts, StringBuilder literal) {
        if (!literal.isEmpty()) {
            parts.add(new Literal(literal.toString()));
            literal.setLength(0);
        }
    }

    /**
     * @param values текст каждого плейсхолдера, пустая строка, если его нет
     */
    public List<List<Segment>> expand(Function<Element, String> values) {
        List<List<Segment>> result = new ArrayList<>();
        for (List<Part> line : lines) {
            int[] counts = new int[2]; // [плейсхолдеры, непустые плейсхолдеры]
            List<Segment> segments = new ArrayList<>();
            expandParts(line, values, segments, counts);
            boolean allPlaceholdersEmpty = counts[0] > 0 && counts[1] == 0;
            boolean blank = segments.stream().allMatch(seg -> seg.text().isBlank());
            if (!allPlaceholdersEmpty && !blank) {
                result.add(segments);
            }
        }
        return result;
    }

    private static void expandParts(List<Part> parts, Function<Element, String> values, List<Segment> out, int[] counts) {
        for (Part part : parts) {
            switch (part) {
                case Literal literal -> out.add(new Segment(literal.text(), Element.TEXT));
                case Placeholder placeholder -> {
                    String text = values.apply(placeholder.element());
                    counts[0]++;
                    if (!text.isEmpty()) {
                        counts[1]++;
                        out.add(new Segment(text, placeholder.element()));
                    }
                }
                case Group group -> {
                    List<Segment> inner = new ArrayList<>();
                    int[] innerCounts = new int[2];
                    expandParts(group.parts(), values, inner, innerCounts);
                    if (innerCounts[0] == innerCounts[1]) {
                        out.addAll(inner);
                        counts[0] += innerCounts[0];
                        counts[1] += innerCounts[1];
                    } else {
                        counts[0] += innerCounts[0];
                    }
                }
            }
        }
    }
}
