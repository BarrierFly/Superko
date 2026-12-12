package dev.superko.compat;

import net.minecraft.network.chat.Component;
//? if <1.19 {
/*import net.minecraft.network.chat.TextComponent;
*///?}

/**
 * {@code Component.literal} only exists from 1.19; older versions construct a
 * {@code TextComponent} directly.
 */
public final class ComponentCompat {
    private ComponentCompat() {
    }

    public static Component literal(String text) {
        //? if >=1.19 {
        return Component.literal(text);
        //?} else {
        /*return new TextComponent(text);
        *///?}
    }
}