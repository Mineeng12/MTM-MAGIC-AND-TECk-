package com.magictech.item;

import com.magictech.rune.Diagram;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A diagram scroll. One item per diagram. A Rune Book holds up to five of them and projects the selected one.
 */
public class ScrollItem extends Item {
    public final Diagram diagram;

    public ScrollItem(Diagram diagram, Properties properties) {
        super(properties.stacksTo(1));
        this.diagram = diagram;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Diagram: " + diagram.name));
        tooltip.add(Component.literal("Temple " + diagram.size.width + "x" + diagram.size.width + ", "
                + diagram.runes.size() + " runes, " + diagram.accumulators.size() + " accumulator(s)"));
        tooltip.add(Component.literal("Put it in a Rune Book (hold it in your other hand and right-click the book)."));
    }
}
