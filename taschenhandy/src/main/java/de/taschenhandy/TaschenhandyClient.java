package de.taschenhandy;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.ChatType;
import org.lwjgl.glfw.GLFW;

public class TaschenhandyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // GLFW_KEY_Y ist auf deutschen Tastaturen die Taste "Z"
        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.taschenhandy.open", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_Y, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    mc.setScreen(new PhoneScreen());
                }
            }
        });

        ClientReceiveMessageEvents.CHAT.register((message, signed, profile, params, time) -> {
            // oeffentlichen Chat ignorieren
            if (params.chatType().is(ChatType.CHAT)) return;
            Messages.receive(message.getString(), params.name().getString());
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Messages.receive(message.getString(), null);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> Messages.clear());
    }
}
