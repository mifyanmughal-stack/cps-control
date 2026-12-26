package com.cpscontrol;

import com.cpscontrol.mixin.MinecraftAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;
import java.util.concurrent.ThreadLocalRandom;

public class CpsControl implements ClientModInitializer {
    public static Config config;
    private static boolean openMenu;
    private double leftBudget, rightBudget;
    private KeyMapping menuKey, leftKey, rightKey, placeKey, upKey, downKey, onKey, offKey;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("cpscontrol", "main"));
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        leftKey = key("left", GLFW.GLFW_KEY_UNKNOWN, category);
        rightKey = key("right", GLFW.GLFW_KEY_UNKNOWN, category);
        placeKey = key("fastplace", GLFW.GLFW_KEY_UNKNOWN, category);
        upKey = key("cps_up", GLFW.GLFW_KEY_UNKNOWN, category);
        downKey = key("cps_down", GLFW.GLFW_KEY_UNKNOWN, category);
        onKey = key("all_on", GLFW.GLFW_KEY_UNKNOWN, category);
        offKey = key("all_off", GLFW.GLFW_KEY_UNKNOWN, category);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(ClientCommands.literal("cps").executes(ctx -> {
                openMenu = true; // opened next tick, after chat closes
                return 1;
            })));

        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("cpscontrol", "hud"), (g, delta) -> hud(g));
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.cpscontrol." + name, InputConstants.Type.KEYSYM, code, category));
    }

    /** Each mode has its own switch. Remote servers must also be on the allow list. */
    public static boolean allowed(Minecraft mc) {
        if (mc.hasSingleplayerServer()) {
            // a world opened to LAN is your own multiplayer server
            return mc.getSingleplayerServer().isPublished() ? config.multiplayer : config.singleplayer;
        }
        return config.multiplayer && mc.getCurrentServer() != null
            && config.allowedServers.contains(mc.getCurrentServer().ip.toLowerCase());
    }

    private static String blockReason(Minecraft mc) {
        if (mc.hasSingleplayerServer())
            return mc.getSingleplayerServer().isPublished() ? "Multiplayer is OFF" : "Singleplayer is OFF";
        return config.multiplayer ? "allow this server in /cps" : "Multiplayer is OFF";
    }

    private void tick(Minecraft mc) {
        if (openMenu) {
            openMenu = false;
            mc.setScreen(new CpsScreen());
        }
        while (menuKey.consumeClick()) mc.setScreen(new CpsScreen());
        if (mc.player == null || mc.level == null) return;

        while (leftKey.consumeClick()) { config.left = !config.left; changed(mc, "Left clicker: " + onOff(config.left)); }
        while (rightKey.consumeClick()) { config.right = !config.right; changed(mc, "Right clicker: " + onOff(config.right)); }
        while (placeKey.consumeClick()) { config.fastPlace = !config.fastPlace; changed(mc, "Fast Place: " + onOff(config.fastPlace)); }
        while (upKey.consumeClick()) shift(mc, 1);
        while (downKey.consumeClick()) shift(mc, -1);
        while (onKey.consumeClick()) { config.left = config.right = true; changed(mc, "Clickers ON"); }
        while (offKey.consumeClick()) { config.left = config.right = config.fastPlace = false; changed(mc, "All OFF"); }

        if (mc.screen != null || !mc.isWindowActive() || mc.player.isDeadOrDying() || mc.player.isSpectator() || !allowed(mc)) {
            leftBudget = rightBudget = 0;
            return;
        }

        boolean lookingAtBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        boolean weaponOk = !config.swordOnly || mc.player.getMainHandItem().is(ItemTags.SWORDS);
        if (config.left && weaponOk && mc.options.keyAttack.isDown() && !lookingAtBlock) {
            leftBudget = click(mc.options.keyAttack, leftBudget, config.leftMin, config.leftMax);
        } else leftBudget = 0;

        if (config.right && mc.options.keyUse.isDown()) {
            rightBudget = click(mc.options.keyUse, rightBudget, config.rightMin, config.rightMax);
        } else rightBudget = 0;

        if (config.fastPlace && (!config.blocksOnly || mc.player.getMainHandItem().getItem() instanceof BlockItem)) {
            MinecraftAccessor a = (MinecraftAccessor) mc;
            if (a.cpscontrol$getRightClickDelay() > config.placeDelay) a.cpscontrol$setRightClickDelay(config.placeDelay);
        }
    }

    private static double click(KeyMapping mapping, double budget, int min, int max) {
        budget += ThreadLocalRandom.current().nextInt(min, Math.max(min, max) + 1) / 20.0;
        while (budget >= 1) {
            KeyMapping.click(KeyMappingHelper.getBoundKeyOf(mapping));
            budget -= 1;
        }
        return budget;
    }

    private static void shift(Minecraft mc, int by) {
        config.leftMin = clamp(config.leftMin + by);
        config.leftMax = clamp(config.leftMax + by);
        config.rightMin = clamp(config.rightMin + by);
        config.rightMax = clamp(config.rightMax + by);
        changed(mc, "CPS L " + config.leftMin + "-" + config.leftMax + "  R " + config.rightMin + "-" + config.rightMax);
    }

    private static int clamp(int v) { return Math.max(1, Math.min(50, v)); }

    private static String onOff(boolean b) { return b ? "§aON" : "§cOFF"; }

    private static void changed(Minecraft mc, String text) {
        config.save();
        mc.player.sendOverlayMessage(Component.literal("[CPS] " + text));
    }

    private static void hud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!config.showHud || mc.player == null || !(config.left || config.right || config.fastPlace)) return;
        StringBuilder s = new StringBuilder();
        if (config.left) s.append("L ").append(config.leftMin).append('-').append(config.leftMax).append("  ");
        if (config.right) s.append("R ").append(config.rightMin).append('-').append(config.rightMax).append("  ");
        if (config.fastPlace) s.append("FastPlace");
        if (!allowed(mc)) s.append(" (").append(blockReason(mc)).append(')');
        String text = s.toString().trim();
        int w = mc.font.width(text) + 8;
        int x = (config.hudCorner % 2 == 0) ? 4 : g.guiWidth() - w - 4;
        int y = (config.hudCorner < 2) ? 4 : g.guiHeight() - 18;
        g.fill(x, y, x + w, y + 14, 0x90000000);
        g.text(mc.font, text, x + 4, y + 3, 0xFFFF4D4D);
    }
}
