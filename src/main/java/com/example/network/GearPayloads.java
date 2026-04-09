package com.example.gearview.network;

import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import java.util.List;
import java.util.UUID;

public class GearPayloads {
    public static final String MOD_ID = "gearview";

    public record OpenGearC2S(UUID targetUuid) implements CustomPayload {
        public static final Id<OpenGearC2S> ID = new Id<>(Identifier.of(MOD_ID, "open_gear_c2s"));
        public static final PacketCodec<RegistryByteBuf, OpenGearC2S> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, OpenGearC2S::targetUuid, OpenGearC2S::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record GearDataS2C(String targetName, List<ItemStack> items) implements CustomPayload {
        public static final Id<GearDataS2C> ID = new Id<>(Identifier.of(MOD_ID, "gear_data_s2c"));
        public static final PacketCodec<RegistryByteBuf, GearDataS2C> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, GearDataS2C::targetName,
                ItemStack.PACKET_CODEC.collect(PacketCodecs.toList()), GearDataS2C::items,
                GearDataS2C::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
}