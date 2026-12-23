package com.magictech.book;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits book text into pages so that no page ever holds more lines than fit.
 * Pure Java with no Minecraft classes, so {@link #selfCheck()} can run on any server.
 */
public final class Paginator {
    private Paginator() {}

    /** The pages, and the page each section starts on. */
    public record Result<T>(List<List<T>> pages, int[] sectionStart) {}

    /**
     * @param sections     each section is its lines; the first line is its heading
     * @param maxLines     most lines one page can hold
     * @param headingLines a heading starts a new page unless this many lines fit below it on the same page
     */
    public static <T> Result<T> paginate(List<List<T>> sections, int maxLines, int headingLines) {
        List<List<T>> pages = new ArrayList<>();
        int[] starts = new int[sections.size()];
        List<T> page = new ArrayList<>();
        for (int s = 0; s < sections.size(); s++) {
            if (!page.isEmpty() && page.size() + headingLines > maxLines) {
                pages.add(page);
                page = new ArrayList<>();
            }
            starts[s] = pages.size();
            for (T line : sections.get(s)) {
                if (page.size() >= maxLines) {
                    pages.add(page);
                    page = new ArrayList<>();
                }
                page.add(line);
            }
        }
        if (!page.isEmpty()) pages.add(page);
        return new Result<>(pages, starts);
    }

    /** Runs the paginator on made-up sections and checks the rules it must keep. */
    public static List<String> selfCheck() {
        List<String> out = new ArrayList<>();
        runCase(out, "six lines a page", sample(new int[]{5, 12, 2, 7, 1, 9}), 6, 3);
        runCase(out, "three lines a page", sample(new int[]{1, 4, 2}), 3, 3);
        runCase(out, "fifteen lines a page", sample(new int[]{4, 20, 3, 11}), 15, 3);
        return out;
    }

    private static List<List<String>> sample(int[] sizes) {
        List<List<String>> sections = new ArrayList<>();
        for (int s = 0; s < sizes.length; s++) {
            List<String> block = new ArrayList<>();
            for (int i = 0; i < sizes[s]; i++) block.add("s" + s + "l" + i);
            sections.add(block);
        }
        return sections;
    }

    private static void runCase(List<String> out, String name, List<List<String>> sections, int maxLines, int headingLines) {
        Result<String> r = paginate(sections, maxLines, headingLines);

        boolean fits = true;
        for (List<String> p : r.pages()) if (p.size() > maxLines) fits = false;

        List<String> flat = new ArrayList<>();
        for (List<String> p : r.pages()) flat.addAll(p);
        List<String> expected = new ArrayList<>();
        for (List<String> s : sections) expected.addAll(s);
        boolean kept = flat.equals(expected);

        boolean headings = true;
        for (int s = 0; s < sections.size(); s++) {
            int page = r.sectionStart()[s];
            if (page < 0 || page >= r.pages().size()) {
                headings = false;
                continue;
            }
            int at = r.pages().get(page).indexOf(sections.get(s).get(0));
            if (at < 0 || (at != 0 && at + headingLines > maxLines)) headings = false;
        }

        out.add(verdict(fits, name + ": no page holds more than " + maxLines + " lines"));
        out.add(verdict(kept, name + ": no line is lost or reordered"));
        out.add(verdict(headings, name + ": every heading has room for " + headingLines + " lines below it"));
    }

    private static String verdict(boolean ok, String text) {
        return (ok ? "PASS " : "FAIL ") + text;
    }
}
