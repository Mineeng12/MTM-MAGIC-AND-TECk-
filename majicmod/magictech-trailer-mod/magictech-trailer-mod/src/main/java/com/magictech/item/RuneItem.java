package com.magictech.item;

import com.magictech.rune.Runes;
import com.magictech.rune.logic.RuneDef;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** One rune. A temple drawing is made of runes placed on its spots. */
public class RuneItem extends Item {
    public final String runeId;

    public RuneItem(String runeId, Properties properties) {
        super(properties);
        this.runeId = runeId;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        RuneDef def = Runes.REGISTRY.rune(runeId);
        tooltip.add(Component.literal("Rune: " + (def == null ? runeId : def.name())));
        tooltip.add(Component.literal("Place it on a temple spot with a Sand Bag."));
    }
}
