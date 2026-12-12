package dev.superko.compat;

//? if >=1.19 {
import net.minecraft.core.registries.BuiltInRegistries;
//?} else {
/*import net.minecraft.core.Registry;
*///?}
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.Set;

/**
 * The block registry moved from the static {@code Registry.BLOCK} field to
 * {@code BuiltInRegistries.BLOCK} in 1.19. This keeps the config and command code free of
 * version conditionals.
 */
public final class RegistryCompat {
    private RegistryCompat() {
    }

    public static Set<ResourceLocation> blockKeys() {
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.keySet();
        //?} else {
        /*return Registry.BLOCK.keySet();
        *///?}
    }

    public static boolean containsBlock(ResourceLocation id) {
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.containsKey(id);
        //?} else {
        /*return Registry.BLOCK.containsKey(id);
        *///?}
    }

    public static ResourceLocation keyOf(Block block) {
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.getKey(block);
        //?} else {
        /*return Registry.BLOCK.getKey(block);
        *///?}
    }
}