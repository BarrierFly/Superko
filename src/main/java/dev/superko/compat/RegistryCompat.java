package dev.superko.compat;

//? if >=1.19 {
import net.minecraft.core.registries.BuiltInRegistries;
//?} else {
/*import net.minecraft.core.Registry;
*///?}
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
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

    //? if >=1.21.11 {
    /*public static Set<Identifier> blockKeys() {
    *///?} else {
    public static Set<ResourceLocation> blockKeys() {
    //?}
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.keySet();
        //?} else {
        /*return Registry.BLOCK.keySet();
        *///?}
    }

    //? if >=1.21.11 {
    /*public static boolean containsBlock(Identifier id) {
    *///?} else {
    public static boolean containsBlock(ResourceLocation id) {
    //?}
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.containsKey(id);
        //?} else {
        /*return Registry.BLOCK.containsKey(id);
        *///?}
    }

    //? if >=1.21.11 {
    /*public static Identifier keyOf(Block block) {
    *///?} else {
    public static ResourceLocation keyOf(Block block) {
    //?}
        //? if >=1.19 {
        return BuiltInRegistries.BLOCK.getKey(block);
        //?} else {
        /*return Registry.BLOCK.getKey(block);
        *///?}
    }
}
