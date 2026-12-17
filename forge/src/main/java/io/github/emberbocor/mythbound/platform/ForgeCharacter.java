package io.github.emberbocor.mythbound.platform;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

/** The Forge capability holding a player's character. */
@AutoRegisterCapability
public final class ForgeCharacter {
    public static final Identifier ID = Mythbound.id("character");
    public static final Capability<ForgeCharacter> CAPABILITY = CapabilityManager.get(new Token());

    private final CharacterData data = new CharacterData();

    public static CharacterData get(Player player) {
        return player.getCapability(CAPABILITY).map(character -> character.data).orElseGet(CharacterData::new);
    }

    private static final class Token extends CapabilityToken<ForgeCharacter> {
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final ForgeCharacter character = new ForgeCharacter();
        private final LazyOptional<ForgeCharacter> optional = LazyOptional.of(() -> character);

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            return capability == CAPABILITY ? optional.cast() : LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider registries) {
            var encoded = CharacterData.STORAGE_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), character.data)
                    .getOrThrow(error -> new IllegalStateException("Could not encode Mythbound character data"));
            if (encoded instanceof CompoundTag tag) {
                return tag;
            }
            throw new IllegalStateException("Expected a compound for Mythbound character data");
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
            CharacterData.STORAGE_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
                    .ifSuccess(character.data::copyFrom)
                    .ifError(error -> Mythbound.LOGGER.error("Could not read Mythbound character data"));
        }
    }
}
