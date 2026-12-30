package dev.superko.compat;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
//? if <1.19 {
/*import net.minecraft.network.chat.TextComponent;
*///?}

/**
 * {@code Component.literal} only exists from 1.19; older versions construct a
 * {@code TextComponent} directly. {@code CommandSourceStack.sendSuccess} takes a
 * {@code Component} before 1.20 and a {@code Supplier<Component>} from 1.20 on.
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

    public static void sendSuccess(CommandSourceStack source, Component message, boolean broadcastToOps) {
        //? if >=1.20 {
        /*source.sendSuccess(() -> message, broadcastToOps);
        *///?} else {
        source.sendSuccess(message, broadcastToOps);
        //?}
    }
}
