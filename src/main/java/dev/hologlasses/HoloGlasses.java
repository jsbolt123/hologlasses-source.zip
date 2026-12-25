package dev.hologlasses;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class HoloGlasses implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("hologlasses");
    public static Config config;

    private static String toast = "";
    private static int toastTicks;

    @SuppressWarnings("unchecked")
    @Override
    public void onInitializeClient() {
        config = Config.load();

        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hologlasses.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, KeyMapping.Category.MISC));
        KeyMapping mini = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hologlasses.mini", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    config.glassesOn = true;
                    config.save();
                    mc.setScreen(new PanelScreen());
                }
            }
            while (mini.consumeClick()) {
                if (config.glassesOn) {
                    config.mini = !config.mini;
                    config.save();
                }
            }
            if (toastTicks > 0) toastTicks--;
            Photos.tick(mc);
            Net.tick(mc);
        });

        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, time) ->
                !Net.receive(message.getString(), sender == null ? null : sender.name()));
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) ->
                overlay || !Net.receive(message.getString(), null));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Net.reset());

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?>) {
                helper.register(new GlassesLayer((RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) renderer));
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("hologlasses", "hud"),
                (g, delta) -> hud(g));
    }

    public static void toast(String text) {
        toast = text;
        toastTicks = 80;
    }

    public static void sound(boolean ring) {
        Minecraft.getInstance().getSoundManager().play(ring
                ? SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.2F)
                : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
    }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int w = g.guiWidth();
        int h = g.guiHeight();
        int accent = config.accent();

        if (config.glassesOn && config.frameInView) {
            int c = 0xE0101014;
            g.fill(0, 0, w, 10, c);
            g.fill(0, h - 4, w, h, c);
            g.fill(0, 10, 8, h - 4, c);
            g.fill(w - 8, 10, w, h - 4, c);
            g.fill(w / 2 - 6, 10, w / 2 + 6, 20, c);
        }

        if (config.glassesOn && config.mini && mc.screen == null) {
            float s = config.miniSize / 100F;
            int mw = 120;
            int mh = 46;
            float x = (config.miniCorner % 2 == 0) ? 10 : w - mw * s - 10;
            float y = (config.miniCorner < 2) ? 14 : h - mh * s - 48;
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(s, s);
            g.fill(0, 0, mw, mh, 0xA0101418);
            g.fill(0, 0, mw, 2, accent);
            g.drawString(mc.font, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), 8, 8, 0xFFFFFFFF);
            g.drawString(mc.font, "Unread: " + Net.unread, 8, 20, accent);
            g.drawString(mc.font, "Press U to use", 8, 32, 0xFFAAAAAA);
            g.pose().popMatrix();
        }

        if (Net.ringingFrom != null && mc.screen == null) {
            banner(g, mc, Net.ringingFrom + " is calling - press U", accent, 30);
        }
        if (toastTicks > 0) {
            banner(g, mc, toast, accent, 12);
        }
    }

    static void banner(GuiGraphics g, Minecraft mc, String text, int accent, int y) {
        int tw = mc.font.width(text) + 16;
        int x = (g.guiWidth() - tw) / 2;
        g.fill(x, y, x + tw, y + 16, 0xC0101418);
        g.fill(x, y + 15, x + tw, y + 16, accent);
        g.drawString(mc.font, text, x + 8, y + 4, 0xFFFFFFFF);
    }
}
