package com.magictech.command;

import com.magictech.MagicTechMod;
import com.magictech.ModRegistry;
import com.magictech.block.ManaAccumulatorBlockEntity;
import com.magictech.book.StarterBook;
import com.magictech.essence.Essence;
import com.magictech.essence.EssenceFx;
import com.magictech.essence.EssenceRoller;
import com.magictech.item.RuneBookItem;
import com.magictech.rank.Rank;
import com.magictech.rank.RankData;
import com.magictech.rank.RankLogic;
import com.magictech.rune.Diagram;
import com.magictech.rune.DiagramManager;
import com.magictech.rune.Runes;
import com.magictech.rune.logic.RuneDef;
import com.magictech.rune.ScrollCheck;
import com.magictech.rune.logic.RuneSelfCheck;
import com.magictech.world.WorldProps;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * /mtm  (also /magictech): filming and testing tools. Needs permission level 2 (cheats on in single player).
 */
@Mod.EventBusSubscriber(modid = MagicTechMod.MODID)
public final class MtmCommands {
    private MtmCommands() {}

    private static Stream<String> lower(Stream<String> s) {
        return s.map(x -> x.toLowerCase(Locale.ROOT));
    }

    private static final SuggestionProvider<CommandSourceStack> RANKS = (c, b) ->
            SharedSuggestionProvider.suggest(lower(Arrays.stream(Rank.values()).map(Enum::name)), b);
    private static final SuggestionProvider<CommandSourceStack> DISGUISES = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(
                    lower(Arrays.stream(Rank.values()).filter(r -> r.playerRank).map(Enum::name)),
                    Stream.of("hidden", "off")), b);
    private static final SuggestionProvider<CommandSourceStack> ESSENCES = (c, b) ->
            SharedSuggestionProvider.suggest(lower(Arrays.stream(Essence.values()).map(Enum::name)), b);
    private static final SuggestionProvider<CommandSourceStack> DIAGRAMS = (c, b) ->
            SharedSuggestionProvider.suggest(Diagram.ALL.stream().map(d -> d.id), b);
    private static final SuggestionProvider<CommandSourceStack> RUNE_IDS = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(ModRegistry.RUNES.keySet().stream(), Stream.of("all")), b);
    private static final SuggestionProvider<CommandSourceStack> ENTITIES = (c, b) ->
            SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), b);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("mtm")
                .requires(src -> src.hasPermission(2))

                .then(Commands.literal("rank").then(Commands.literal("set")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("rank", StringArgumentType.word()).suggests(RANKS)
                                        .executes(MtmCommands::rankSet)))))

                .then(Commands.literal("spawn")
                        .then(Commands.argument("rank", StringArgumentType.word()).suggests(RANKS)
                                .then(Commands.argument("entity", ResourceLocationArgument.id()).suggests(ENTITIES)
                                        .executes(ctx -> spawn(ctx, 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 20))
                                                .executes(ctx -> spawn(ctx, IntegerArgumentType.getInteger(ctx, "count")))))))

                .then(Commands.literal("disguise")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("mode", StringArgumentType.word()).suggests(DISGUISES)
                                        .executes(ctx -> disguise(ctx, 5))
                                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 600))
                                                .executes(ctx -> disguise(ctx, IntegerArgumentType.getInteger(ctx, "minutes")))))))

                .then(Commands.literal("essence")
                        .then(Commands.literal("give")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("essence", StringArgumentType.word()).suggests(ESSENCES)
                                                .executes(MtmCommands::essenceGive))))
                        .then(Commands.literal("roll")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(MtmCommands::essenceRoll)))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(MtmCommands::essenceClear)))
                        .then(Commands.literal("spawn")
                                .executes(ctx -> essenceSpawn(ctx, 1, 6))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                        .executes(ctx -> essenceSpawn(ctx, IntegerArgumentType.getInteger(ctx, "count"), 6))
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 24))
                                                .executes(ctx -> essenceSpawn(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                                                        IntegerArgumentType.getInteger(ctx, "radius")))))))

                .then(Commands.literal("world")
                        .executes(MtmCommands::worldInfo)
                        .then(Commands.literal("potential")
                                .then(Commands.argument("value", IntegerArgumentType.integer(1, 6))
                                        .executes(ctx -> worldSet(ctx, true))))
                        .then(Commands.literal("magic")
                                .then(Commands.argument("value", IntegerArgumentType.integer(1, 5))
                                        .executes(ctx -> worldSet(ctx, false)))))

                .then(Commands.literal("diagram")
                        .then(Commands.literal("project")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(DIAGRAMS)
                                        .executes(MtmCommands::diagramProject)))
                        .then(Commands.literal("draw")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(DIAGRAMS)
                                        .executes(ctx -> diagramDraw(ctx, null))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> diagramDraw(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("clear").executes(MtmCommands::diagramClear)))

                .then(Commands.literal("mana")
                        .then(Commands.literal("fill").executes(MtmCommands::manaFill)))

                .then(Commands.literal("runes")
                        .then(Commands.literal("check").executes(MtmCommands::runesCheck))
                        .then(Commands.literal("give")
                                .then(Commands.argument("rune", StringArgumentType.word()).suggests(RUNE_IDS)
                                        .executes(ctx -> runesGive(ctx, 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 16))
                                                .executes(ctx -> runesGive(ctx, IntegerArgumentType.getInteger(ctx, "count")))))))

                .then(Commands.literal("book")
                        .then(Commands.literal("give")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(MtmCommands::bookGive)))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(MtmCommands::bookReset)))
                        .then(Commands.literal("check").executes(MtmCommands::bookCheck)))

                .then(Commands.literal("kit").executes(MtmCommands::kit))
                .then(Commands.literal("status").executes(MtmCommands::status));

        LiteralCommandNode<CommandSourceStack> node = dispatcher.register(root);
        dispatcher.register(Commands.literal("magictech").requires(src -> src.hasPermission(2)).redirect(node));
    }

    // ------------------------------------------------------------------ runes

    /** Runs the rune logic's own checks and the five scroll designs, and prints every line in chat. Needs no world. */
    private static int runesCheck(CommandContext<CommandSourceStack> ctx) {
        List<String> lines = new java.util.ArrayList<>(RuneSelfCheck.run());
        lines.addAll(ScrollCheck.run());
        boolean anyFailed = false;
        for (String line : lines) {
            if (line.startsWith("FAIL")) {
                anyFailed = true;
                ctx.getSource().sendFailure(Component.literal(line));
            } else {
                ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            }
        }
        return anyFailed ? 0 : 1;
    }

    /** /mtm runes give <rune|all> [count]: hands runes to the player who runs it. */
    private static int runesGive(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(ctx, "rune").toLowerCase(Locale.ROOT);
        if (id.equals("all")) {
            for (RuneDef def : Runes.REGISTRY.runes()) {
                give(p, new ItemStack(ModRegistry.RUNES.get(def.id()).get(), count));
            }
            ctx.getSource().sendSuccess(() -> Component.literal("Gave " + count + " of each rune."), true);
            return 1;
        }
        RuneDef def = Runes.REGISTRY.rune(id);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown rune. Use: "
                    + String.join(", ", Runes.REGISTRY.runes().stream().map(RuneDef::id).toList()) + ", or all."));
            return 0;
        }
        give(p, new ItemStack(ModRegistry.RUNES.get(id).get(), count));
        ctx.getSource().sendSuccess(() -> Component.literal("Gave " + count + " " + def.name() + "."), true);
        return 1;
    }

    // ------------------------------------------------------------------ starter book

    private static int bookGive(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
            StarterBook.give(p);
            n++;
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Gave a Starter Book to " + count + " player(s)."), true);
        return n;
    }

    private static int bookReset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
            StarterBook.reset(p);
            n++;
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Reset the Starter Book for " + count
                + " player(s). They get one on their next join."), true);
        return n;
    }

    /** Runs the Starter Book's text checks and the page-splitting self-test. Needs no world. */
    private static int bookCheck(CommandContext<CommandSourceStack> ctx) {
        boolean anyFailed = false;
        for (String line : StarterBook.check()) {
            if (line.startsWith("FAIL")) {
                anyFailed = true;
                ctx.getSource().sendFailure(Component.literal(line));
            } else {
                ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            }
        }
        return anyFailed ? 0 : 1;
    }

    // ------------------------------------------------------------------ rank

    private static int rankSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Rank rank = Rank.byName(StringArgumentType.getString(ctx, "rank"));
        if (rank == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "Unknown rank. Use iron, bronze, silver, gold, diamond, transcendent (monsters can also be inferer)."));
            return 0;
        }
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            RankLogic.setRank(e, rank);
            n++;
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Set rank " + rank.display + " on " + count + " target(s)."), true);
        return n;
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        Rank rank = Rank.byName(StringArgumentType.getString(ctx, "rank"));
        if (rank == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown rank."));
            return 0;
        }
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "entity");
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        if (type.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Unknown entity: " + id));
            return 0;
        }
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 look = p.getLookAngle().multiply(1.0, 0.0, 1.0);
        look = look.lengthSqr() < 0.0001 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 base = p.position().add(look.scale(6.0));
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            Vec3 pos = base.add((level.random.nextDouble() - 0.5) * 4.0, 0.0, (level.random.nextDouble() - 0.5) * 4.0);
            if (RankLogic.spawnRanked(level, type.get(), pos, rank) != null) spawned++;
        }
        final int total = spawned;
        ctx.getSource().sendSuccess(() -> Component.literal("Spawned " + total + " x " + rank.display + " " + id.getPath()), true);
        return spawned;
    }

    private static int disguise(CommandContext<CommandSourceStack> ctx, int minutes) throws CommandSyntaxException {
        String mode = StringArgumentType.getString(ctx, "mode").toLowerCase(Locale.ROOT);
        int code;
        if (mode.equals("off")) {
            code = RankData.DIS_NONE;
        } else if (mode.equals("hidden")) {
            code = RankData.DIS_HIDDEN;
        } else {
            Rank r = Rank.byName(mode);
            if (r == null) {
                ctx.getSource().sendFailure(Component.literal("Use a rank, hidden, or off."));
                return 0;
            }
            code = r.ordinal();
        }
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            RankLogic.applyDisguise(e, code, minutes * 60 * 20);
            n++;
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Disguise '" + mode + "' applied to " + count + " target(s)."), true);
        return n;
    }

    // ------------------------------------------------------------------ essences

    private static int essenceGive(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Essence essence = Essence.byName(StringArgumentType.getString(ctx, "essence"));
        if (essence == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown essence. Press Tab to see the 30."));
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
            EssenceFx.awaken(p, essence);
            n++;
        }
        return n;
    }

    private static int essenceRoll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
            Essence e = EssenceRoller.roll((ServerLevel) p.level(), p.blockPosition(), p.getRandom());
            EssenceFx.awaken(p, e);
            n++;
        }
        return n;
    }

    private static int essenceClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
            RankData.clearEssences(p);
            n++;
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Cleared essences on " + count + " player(s)."), true);
        return n;
    }

    /**
     * Drops essence items on the ground around the player. Each is rolled at the spot it lands,
     * so each drop is a specific essence (Time, Space...). You can carry only 4 essence items at once.
     */
    private static int essenceSpawn(CommandContext<CommandSourceStack> ctx, int count, int radius) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        RandomSource rnd = level.getRandom();
        Map<Essence, Integer> tally = new EnumMap<>(Essence.class);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(rnd.nextDouble()) * radius;
            int x = Mth.floor(p.getX() + Math.cos(angle) * dist);
            int z = Mth.floor(p.getZ() + Math.sin(angle) * dist);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Essence e = EssenceRoller.roll(level, new BlockPos(x, top - 1, z), rnd);

            ItemEntity drop = new ItemEntity(level, x + 0.5, top + 0.2, z + 0.5,
                    new ItemStack(ModRegistry.ESSENCE_ITEMS.get(e).get()));
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);

            tally.merge(e, 1, Integer::sum);
            spawned++;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Essence, Integer> en : tally.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(en.getKey().display).append(" x").append(en.getValue());
        }
        final String summary = "Spawned " + spawned + " essence item(s) within " + radius + " blocks: "
                + (sb.length() == 0 ? "none" : sb.toString());
        ctx.getSource().sendSuccess(() -> Component.literal(summary), true);
        return spawned;
    }

    // ------------------------------------------------------------------ world

    private static int worldInfo(CommandContext<CommandSourceStack> ctx) {
        WorldProps w = WorldProps.get(ctx.getSource().getLevel());
        ctx.getSource().sendSuccess(() -> Component.literal("World Potential " + w.potential() + " / 6 (normal monster ceiling: "
                + w.ceiling().display + ")   World Magic Level " + w.magic() + " / 5 (" + w.manaPerSecond()
                + " mana per second per accumulator)"), false);
        return 1;
    }

    private static int worldSet(CommandContext<CommandSourceStack> ctx, boolean potential) {
        WorldProps w = WorldProps.get(ctx.getSource().getLevel());
        int v = IntegerArgumentType.getInteger(ctx, "value");
        if (potential) w.setPotential(v);
        else w.setMagic(v);
        return worldInfo(ctx);
    }

    // ------------------------------------------------------------------ diagrams and mana

    @Nullable
    private static BlockPos lookTarget(ServerPlayer p) {
        HitResult hit = p.pick(24.0, 1.0f, false);
        if (hit.getType() == HitResult.Type.BLOCK) {
            return ((BlockHitResult) hit).getBlockPos().above();
        }
        return null;
    }

    @Nullable
    private static Diagram diagramArg(CommandContext<CommandSourceStack> ctx) {
        Diagram d = Diagram.byId(StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT));
        if (d == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown diagram. Use "
                    + String.join(", ", Diagram.ALL.stream().map(x -> x.id).toList()) + "."));
        }
        return d;
    }

    private static int diagramProject(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Diagram d = diagramArg(ctx);
        if (d == null) return 0;
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        BlockPos at = lookTarget(p);
        if (at == null) {
            ctx.getSource().sendFailure(Component.literal("Look at the ground first."));
            return 0;
        }
        DiagramManager.project(p, d, at);
        return 1;
    }

    private static int diagramDraw(CommandContext<CommandSourceStack> ctx, @Nullable BlockPos given) throws CommandSyntaxException {
        Diagram d = diagramArg(ctx);
        if (d == null) return 0;
        BlockPos at = given;
        if (at == null) {
            at = lookTarget(ctx.getSource().getPlayerOrException());
            if (at == null) {
                ctx.getSource().sendFailure(Component.literal("Look at the ground first (or give a position)."));
                return 0;
            }
        }
        DiagramManager.drawInstant(ctx.getSource().getPlayerOrException(), d, at);
        final BlockPos shown = at;
        ctx.getSource().sendSuccess(() -> Component.literal("Drawing " + d.name + ". Place a Mana Accumulator at "
                + shown.getX() + " " + shown.getY() + " " + shown.getZ() + " (the middle cell)."), false);
        return 1;
    }

    private static int diagramClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        boolean had = DiagramManager.clearFor(ctx.getSource().getPlayerOrException().getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(had ? "Hologram cleared." : "No hologram was showing."), false);
        return 1;
    }

    private static int manaFill(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos c = p.blockPosition();
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-12, -6, -12), c.offset(12, 6, 12))) {
            BlockEntity be = level.getBlockEntity(q);
            if (be instanceof ManaAccumulatorBlockEntity acc) {
                acc.fill();
                n++;
            }
        }
        final int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal("Filled " + count + " Mana Accumulator(s) within 12 blocks."), false);
        return n;
    }

    // ------------------------------------------------------------------ kit and status

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static int kit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        give(p, RuneBookItem.full());
        give(p, new ItemStack(ModRegistry.SAND_BAG.get()));
        give(p, new ItemStack(ModRegistry.SAND_BAG.get()));
        for (int i = 0; i < 3; i++) {
            ItemStack charged = new ItemStack(ModRegistry.MANA_ACCUMULATOR_ITEM.get());
            charged.getOrCreateTagElement("BlockEntityTag").putInt("Mana", ManaAccumulatorBlockEntity.CAPACITY);
            charged.setHoverName(Component.literal("Charged Mana Accumulator"));
            give(p, charged);
        }
        give(p, new ItemStack(ModRegistry.ESSENCE_ORB.get(), 4));
        for (var machine : ModRegistry.MACHINE_ITEMS.values()) give(p, new ItemStack(machine.get()));
        for (var wire : ModRegistry.WIRE_ITEMS.values()) give(p, new ItemStack(wire.get(), 64));
        give(p, new ItemStack(ModRegistry.STEEL_INGOT.get(), 16));
        give(p, new ItemStack(ModRegistry.BRONZE_INGOT.get(), 16));
        ctx.getSource().sendSuccess(() -> Component.literal("Gave a Rune Book holding all 5 scrolls, 2 Sand Bags, 3 Charged Mana Accumulators, 4 Essence Orbs, "
                + "one of each tech machine, 64 of each wire and 16 steel and bronze ingots."), false);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Rank rank = RankData.getRank(p);
        int dis = RankData.getDisguiseCode(p);
        String disText = dis == RankData.DIS_NONE ? "none" : dis == RankData.DIS_HIDDEN ? "hidden" : "shows " + Rank.byIndex(dis).display;
        StringBuilder ess = new StringBuilder();
        for (Essence e : Essence.values()) {
            if (RankData.hasEssence(p, e)) {
                if (ess.length() > 0) ess.append(", ");
                ess.append(e.display);
            }
        }
        final String essText = ess.length() == 0 ? "none" : ess.toString();
        ctx.getSource().sendSuccess(() -> Component.literal("Rank: ").append(rank.colored())
                .append(Component.literal("   Disguise: " + disText + "   Essences: " + essText)), false);
        return worldInfo(ctx);
    }
}
