package com.magictech.client;

import com.magictech.book.Paginator;
import com.magictech.book.StarterBookContent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * The Starter Book as a two-page spread. Page 1 is the cover and page 2 the contents. The text after them is
 * wrapped and split into pages when the screen opens, so it cannot run off the paper.
 */
public class StarterBookScreen extends Screen {
    private static final int PAD = 10;
    private static final int LINE = 10;          // 9 pixels of font plus 1 spacing
    private static final int MAX_PAGE_W = 180;
    private static final int MIN_PAGE_H = 170;   // room for the contents page with 10 sections
    private static final int MAX_PAGE_H = 210;
    private static final int TOC_TOP = 22;       // first contents entry, below the "Contents" heading
    private static final int TOC_STEP = 12;
    private static final int INK = 0xFF2B1B0E;
    private static final int HEADING_INK = 0xFF6B2D0F;
    private static final int PAPER = 0xFFEFE3C2;
    private static final int BINDING = 0xFF3B2A1A;
    private static final int DIM = 0xB0000000;

    /** One line on a page. A null text is a blank line. */
    private record Line(FormattedCharSequence text, boolean heading) {}

    private final List<List<Line>> pages = new ArrayList<>();
    private final List<Button> tocButtons = new ArrayList<>();
    private int[] sectionPage = new int[0];
    private int spread = 0;
    private int pageW;
    private int pageH;
    private int leftX;
    private int rightX;
    private int top;
    private Button back;
    private Button next;

    public StarterBookScreen() {
        super(Component.literal("Starter Book"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void init() {
        pageW = Math.min(MAX_PAGE_W, (this.width - 60) / 2);
        pageH = Math.max(MIN_PAGE_H, Math.min(MAX_PAGE_H, this.height - 70));
        leftX = (this.width - (pageW * 2 + 10)) / 2;
        rightX = leftX + pageW + 10;
        top = Math.max(4, (this.height - pageH - 28) / 2);

        buildPages();
        spread = Math.min(spread, maxSpread());

        int y = top + pageH + 8;
        back = addRenderableWidget(Button.builder(Component.literal("< Back"), b -> turn(-1))
                .bounds(leftX, y, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Contents"), b -> goTo(0))
                .bounds(this.width / 2 - 35, y, 70, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next >"), b -> turn(1))
                .bounds(rightX + pageW - 60, y, 60, 20).build());

        tocButtons.clear();
        for (int s = 0; s < StarterBookContent.SECTIONS.size(); s++) {
            int index = s;
            int ty = top + PAD + TOC_TOP + s * TOC_STEP;
            String title = StarterBookContent.SECTIONS.get(s).title();
            tocButtons.add(addRenderableWidget(Button.builder(Component.literal(title),
                            b -> goTo(sectionPage[index] / 2))
                    .bounds(rightX + PAD, ty, pageW - 2 * PAD - 26, 11).build()));
        }
        updateButtons();
    }

    private void buildPages() {
        pages.clear();
        int textW = pageW - 2 * PAD;
        int maxLines = (pageH - 2 * PAD) / LINE;

        List<Line> cover = new ArrayList<>();
        addWrapped(cover, StarterBookContent.COVER_TITLE, textW, true);
        cover.add(new Line(null, false));
        addWrapped(cover, StarterBookContent.COVER_TEXT, textW, false);

        List<List<Line>> sections = new ArrayList<>();
        for (StarterBookContent.Section sec : StarterBookContent.SECTIONS) {
            List<Line> block = new ArrayList<>();
            addWrapped(block, sec.title(), textW, true);
            block.add(new Line(null, false));
            for (String para : sec.paragraphs()) {
                addWrapped(block, para, textW, false);
                block.add(new Line(null, false));
            }
            sections.add(block);
        }
        Paginator.Result<Line> flow = Paginator.paginate(sections, maxLines, 3);

        pages.add(cover);
        pages.add(new ArrayList<>()); // contents: its entries are buttons, drawn with the page numbers
        pages.addAll(flow.pages());
        sectionPage = new int[flow.sectionStart().length];
        for (int s = 0; s < sectionPage.length; s++) {
            sectionPage[s] = 2 + flow.sectionStart()[s];
        }
    }

    private void addWrapped(List<Line> out, String text, int width, boolean heading) {
        Component c = heading
                ? Component.literal(text).withStyle(ChatFormatting.BOLD)
                : Component.literal(text);
        for (FormattedCharSequence seq : this.font.split(c, width)) {
            out.add(new Line(seq, heading));
        }
    }

    private int maxSpread() {
        return Math.max(0, (pages.size() - 1) / 2);
    }

    private void turn(int delta) {
        goTo(spread + delta);
    }

    private void goTo(int target) {
        spread = Math.max(0, Math.min(target, maxSpread()));
        updateButtons();
    }

    private void updateButtons() {
        back.active = spread > 0;
        next.active = spread < maxSpread();
        for (Button b : tocButtons) b.visible = spread == 0;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, DIM);
        drawPaper(g, leftX);
        drawPaper(g, rightX);
        super.render(g, mouseX, mouseY, partialTick);
        drawText(g, 2 * spread, leftX);
        drawText(g, 2 * spread + 1, rightX);
    }

    private void drawPaper(GuiGraphics g, int x) {
        g.fill(x - 3, top - 3, x + pageW + 3, top + pageH + 3, BINDING);
        g.fill(x, top, x + pageW, top + pageH, PAPER);
    }

    private void drawText(GuiGraphics g, int index, int x) {
        if (index >= pages.size()) return;
        int y = top + PAD;
        if (index == 1) {
            g.drawString(this.font, "Contents", x + PAD, y, HEADING_INK, false);
            for (int s = 0; s < sectionPage.length; s++) {
                String num = String.valueOf(sectionPage[s] - 1);
                int numY = y + TOC_TOP + s * TOC_STEP + 2;
                g.drawString(this.font, num, x + pageW - PAD - this.font.width(num), numY, INK, false);
            }
            return;
        }
        for (Line line : pages.get(index)) {
            if (line.text() != null) {
                g.drawString(this.font, line.text(), x + PAD, y, line.heading() ? HEADING_INK : INK, false);
            }
            y += LINE;
        }
        if (index >= 2) {
            String num = String.valueOf(index - 1);
            g.drawString(this.font, num, x + pageW - PAD - this.font.width(num), top + pageH - PAD + 1, INK, false);
        }
    }
}
