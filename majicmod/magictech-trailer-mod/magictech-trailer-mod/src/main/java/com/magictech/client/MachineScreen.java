package com.magictech.client;

import com.magictech.MagicTechMod;
import com.magictech.tech.MachineKind;
import com.magictech.tech.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The screen for every tech machine. The layout numbers match MachineMenu.
 *  left: energy bar (hover for the exact numbers)
 *  middle: craft or fuel progress arrow between the inputs and the output
 *  bottom: energy text and status
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final ResourceLocation BG = new ResourceLocation(MagicTechMod.MODID, "textures/gui/machine.png");

    private static final int BAR_X = 8, BAR_Y = 18, BAR_W = 12, BAR_H = 52;
    private static final int PROG_X = 82, PROG_Y = 37, PROG_W = 24, PROG_H = 14;
    private static final int TEXT_X = 28;

    private static final int COL_BAR_BACK = 0xFF1E1E1E;
    private static final int COL_ENERGY = 0xFF3FD17A;
    private static final int COL_PROGRESS = 0xFFFFB347;
    private static final int COL_SLOT_EDGE = 0xFF555555;
    private static final int COL_SLOT = 0xFF8B8B8B;
    private static final int COL_TEXT = 0x404040;

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        // The "Inventory" label would sit on the status text, so push it off the screen.
        this.inventoryLabelY = 10000;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);

        // energy bar, filled from the bottom
        int bx = leftPos + BAR_X, by = topPos + BAR_Y;
        g.fill(bx, by, bx + BAR_W, by + BAR_H, COL_BAR_BACK);
        int cap = menu.kind().capacity;
        int fill = cap > 0 ? (int) Math.round(BAR_H * (double) menu.energy() / cap) : 0;
        if (fill > 0) g.fill(bx, by + BAR_H - fill, bx + BAR_W, by + BAR_H, COL_ENERGY);

        // progress arrow (processors and generators)
        MachineKind.Role role = menu.kind().role;
        if (role == MachineKind.Role.PROCESSOR || role == MachineKind.Role.GENERATOR) {
            int px = leftPos + PROG_X, py = topPos + PROG_Y;
            g.fill(px, py, px + PROG_W, py + PROG_H, COL_BAR_BACK);
            int pw = (int) (PROG_W * menu.progressFraction());
            if (pw > 0) g.fill(px, py, px + pw, py + PROG_H, COL_PROGRESS);
        }

        // slot frames for the machine's own slots (the player's slots are drawn by the texture)
        for (int i = 0; i < menu.machineSlots; i++) {
            Slot s = menu.slots.get(i);
            int sx = leftPos + s.x - 1, sy = topPos + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_EDGE);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, Component.translatable("gui.magictech.energy", menu.energy(), menu.kind().capacity),
                TEXT_X, 58, COL_TEXT, false);
        g.drawString(font, status(), TEXT_X, 68, COL_TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int bx = leftPos + BAR_X, by = topPos + BAR_Y;
        if (mouseX >= bx && mouseX < bx + BAR_W && mouseY >= by && mouseY < by + BAR_H) {
            g.renderTooltip(font,
                    Component.translatable("gui.magictech.energy", menu.energy(), menu.kind().capacity),
                    mouseX, mouseY);
        }
    }

    private Component status() {
        MachineKind k = menu.kind();
        if (k.role == MachineKind.Role.PROCESSOR) {
            if (menu.working()) {
                return Component.translatable("gui.magictech.working", (int) (menu.progressFraction() * 100));
            }
            return Component.translatable("gui.magictech.idle");
        }
        if (k.role == MachineKind.Role.GENERATOR) {
            if (k == MachineKind.SOLAR_ARRAY) {
                return Component.translatable(menu.working() ? "gui.magictech.sunlight" : "gui.magictech.no_sun");
            }
            return Component.translatable(menu.working() ? "gui.magictech.burning" : "gui.magictech.no_fuel");
        }
        if (k.role == MachineKind.Role.STORAGE) {
            return Component.translatable(menu.energy() > 0 ? "gui.magictech.charged" : "gui.magictech.empty");
        }
        return Component.translatable("gui.magictech.ready");
    }
}
