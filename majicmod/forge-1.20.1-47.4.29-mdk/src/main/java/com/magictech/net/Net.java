package com.magictech.net;

import com.magictech.MagicTechMod;
import com.magictech.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** One tiny packet: "entity N should be drawn at size S". Used for monsters that outgrew their species. */
public final class Net {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MagicTechMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private Net() {}

    public static void init() {
        CHANNEL.registerMessage(0, ScalePacket.class,
                ScalePacket::encode, ScalePacket::decode, ScalePacket::handle);
    }

    /** Tell everyone who can see this entity. */
    public static void sendScale(Entity e, float scale) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), new ScalePacket(e.getId(), scale));
    }

    /** Tell one player (used when they start seeing an already-big monster). */
    public static void sendScaleTo(ServerPlayer player, Entity e, float scale) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ScalePacket(e.getId(), scale));
    }

    public static final class ScalePacket {
        final int entityId;
        final float scale;

        public ScalePacket(int entityId, float scale) {
            this.entityId = entityId;
            this.scale = scale;
        }

        static void encode(ScalePacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.entityId);
            buf.writeFloat(msg.scale);
        }

        static ScalePacket decode(FriendlyByteBuf buf) {
            return new ScalePacket(buf.readVarInt(), buf.readFloat());
        }

        static void handle(ScalePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onScale(msg.entityId, msg.scale)));
            ctx.get().setPacketHandled(true);
        }
    }
}
