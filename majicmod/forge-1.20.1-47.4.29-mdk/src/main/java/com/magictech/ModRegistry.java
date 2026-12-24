package com.magictech;

import com.magictech.block.ManaAccumulatorBlock;
import com.magictech.block.ManaAccumulatorBlockEntity;
import com.magictech.item.EssenceOrbItem;
import com.magictech.item.RuneBookItem;
import com.magictech.item.RuneItem;
import com.magictech.item.SandBagItem;
import com.magictech.item.StarterBookItem;
import com.magictech.item.ScrollItem;
import com.magictech.item.EssenceItem;
import com.magictech.essence.Essence;
import com.magictech.rune.Diagram;
import com.magictech.rune.Runes;
import com.magictech.rune.logic.RuneDef;
import java.util.LinkedHashMap;
import com.magictech.power.WireBlock;
import com.magictech.power.WireTier;
import com.magictech.tech.MachineBlock;
import com.magictech.tech.MachineBlockEntity;
import com.magictech.tech.MachineKind;
import com.magictech.tech.MachineMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MagicTechMod.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MagicTechMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MagicTechMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MagicTechMod.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, MagicTechMod.MODID);

    // ---- blocks ----
    public static final RegistryObject<Block> MANA_ACCUMULATOR =
            BLOCKS.register("mana_accumulator", ManaAccumulatorBlock::new);

    // ---- items ----
    public static final RegistryObject<Item> MANA_ACCUMULATOR_ITEM =
            ITEMS.register("mana_accumulator", () -> new BlockItem(MANA_ACCUMULATOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> SAND_BAG =
            ITEMS.register("sand_bag", () -> new SandBagItem(new Item.Properties().durability(256)));
    public static final RegistryObject<Item> STARTER_BOOK =
            ITEMS.register("starter_book", () -> new StarterBookItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RUNE_BOOK =
            ITEMS.register("rune_book", () -> new RuneBookItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ESSENCE_ORB =
            ITEMS.register("essence_orb", () -> new EssenceOrbItem(new Item.Properties().stacksTo(16)));

    // ---- block entity ----
    public static final RegistryObject<BlockEntityType<ManaAccumulatorBlockEntity>> MANA_ACCUMULATOR_BE =
            BLOCK_ENTITIES.register("mana_accumulator", () ->
                    BlockEntityType.Builder.of(ManaAccumulatorBlockEntity::new, MANA_ACCUMULATOR.get()).build(null));

    // ---- tech (TRAILER PLACEHOLDERS: see MachineKind, WireTier and Recipes) ----
    public static final Map<MachineKind, RegistryObject<Block>> MACHINE_BLOCKS = new EnumMap<>(MachineKind.class);
    public static final Map<MachineKind, RegistryObject<Item>> MACHINE_ITEMS = new EnumMap<>(MachineKind.class);
    public static final Map<WireTier, RegistryObject<Block>> WIRE_BLOCKS = new EnumMap<>(WireTier.class);
    public static final Map<WireTier, RegistryObject<Item>> WIRE_ITEMS = new EnumMap<>(WireTier.class);
    // ---- diagram scrolls: one per diagram, the Rune Book holds five ----
    public static final Map<Diagram, RegistryObject<Item>> SCROLLS = new LinkedHashMap<>();

    static {
        for (Diagram d : Diagram.ALL) {
            SCROLLS.put(d, ITEMS.register("scroll_" + d.id, () -> new ScrollItem(d, new Item.Properties())));
        }
    }

    // ---- runes: one item per rune in rune.Runes.REGISTRY ----
    public static final Map<String, RegistryObject<Item>> RUNES = new LinkedHashMap<>();

    static {
        for (RuneDef def : Runes.REGISTRY.runes()) {
            String id = def.id();
            RUNES.put(id, ITEMS.register("rune_" + id, () -> new RuneItem(id, new Item.Properties().stacksTo(16))));
        }
    }

    // ---- one item per essence (30). Carrying is capped at 4 by EssenceCarry. ----
    public static final Map<Essence, RegistryObject<Item>> ESSENCE_ITEMS = new EnumMap<>(Essence.class);

    static {
        for (Essence e : Essence.values()) {
            String id = "essence_" + e.name().toLowerCase(java.util.Locale.ROOT);
            ESSENCE_ITEMS.put(e, ITEMS.register(id, () -> new EssenceItem(e, new Item.Properties())));
        }
    }

    public static final RegistryObject<Item> STEEL_INGOT =
            ITEMS.register("steel_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_INGOT =
            ITEMS.register("bronze_ingot", () -> new Item(new Item.Properties()));

    static {
        for (MachineKind k : MachineKind.values()) {
            RegistryObject<Block> b = BLOCKS.register(k.id, () -> new MachineBlock(k));
            MACHINE_BLOCKS.put(k, b);
            MACHINE_ITEMS.put(k, ITEMS.register(k.id, () -> new BlockItem(b.get(), new Item.Properties())));
        }
        for (WireTier t : WireTier.values()) {
            RegistryObject<Block> b = BLOCKS.register(t.id, () -> new WireBlock(t));
            WIRE_BLOCKS.put(t, b);
            WIRE_ITEMS.put(t, ITEMS.register(t.id, () -> new BlockItem(b.get(), new Item.Properties())));
        }
    }

    public static final RegistryObject<BlockEntityType<MachineBlockEntity>> MACHINE_BE =
            BLOCK_ENTITIES.register("machine", () ->
                    BlockEntityType.Builder.of(MachineBlockEntity::new, machineBlocks()).build(null));

    /** The machine screen. The client hooks it to MachineScreen in ClientSetup. */
    public static final RegistryObject<MenuType<MachineMenu>> MACHINE_MENU =
            MENUS.register("machine", () -> IForgeMenuType.create(MachineMenu::fromNetwork));

    private static Block[] machineBlocks() {
        return MACHINE_BLOCKS.values().stream().map(RegistryObject::get).toArray(Block[]::new);
    }

    // ---- creative tab ----
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.magictech"))
                    .icon(() -> new ItemStack(RUNE_BOOK.get()))
                    .displayItems((params, output) -> {
                        output.accept(STARTER_BOOK.get());
                        output.accept(RUNE_BOOK.get());
                        output.accept(SAND_BAG.get());
                        output.accept(MANA_ACCUMULATOR_ITEM.get());
                        ItemStack charged = new ItemStack(MANA_ACCUMULATOR_ITEM.get());
                        charged.getOrCreateTagElement("BlockEntityTag").putInt("Mana", ManaAccumulatorBlockEntity.CAPACITY);
                        charged.setHoverName(Component.literal("Charged Mana Accumulator"));
                        output.accept(charged);
                        output.accept(ESSENCE_ORB.get());
                        SCROLLS.values().forEach(s -> output.accept(s.get()));
                        RUNES.values().forEach(r -> output.accept(r.get()));
                        ESSENCE_ITEMS.values().forEach(s -> output.accept(s.get()));
                        MACHINE_ITEMS.values().forEach(i -> output.accept(i.get()));
                        WIRE_ITEMS.values().forEach(i -> output.accept(i.get()));
                        output.accept(STEEL_INGOT.get());
                        output.accept(BRONZE_INGOT.get());
                    })
                    .build());

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        MENUS.register(bus);
    }
}
