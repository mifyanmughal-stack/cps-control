package com.cpscontrol;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Fully custom-drawn menu: translucent cards, switches and thin sliders. */
public class CpsScreen extends Screen {
    private static final String[] CORNERS = {"Top left", "Top right", "Bottom left", "Bottom right"};
    private static final int CARD = 0xB822090C, ROW = 0x38FFFFFF, HOVER = 0x70FFFFFF;
    private static final int ACCENT = 0xFFFF4D4D, ON = 0xFFE11D2E, GREY = 0xFF6B7280;
    private static final int WHITE = 0xFFFFFFFF, MUTED = 0xFFF0C4C4;
    private static final int SELECTED = 0xFFB91C1C;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }
    private record Slider(int x, int y, int w, int min, int max, IntConsumer set) {
        boolean has(double mx, double my) { return mx >= x - 3 && mx <= x + w + 3 && my >= y && my < y + 18; }
        void drag(double mx) {
            double t = Math.max(0, Math.min(1, (mx - x) / w));
            set.accept(min + (int) Math.round(t * (max - min)));
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private GuiGraphicsExtractor g;
    private int mx, my;

    public CpsScreen() { super(Component.literal("CPS Control")); }

    // no blur or dark overlay: the game stays visible behind the menu
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        g = graphics; mx = mouseX; my = mouseY;
        hits.clear(); sliders.clear();
        Config c = CpsControl.config;
        int x = width / 2 - 160, y = Math.max(4, height / 2 - 118);

        card(x, y, 320, 20);
        round(x + 4, y + 5, 3, 10, 1, ACCENT);
        g.text(font, "CPS CONTROL", x + 10, y + 6, ACCENT);
        button(x + 262, y + 3, 54, 14, "Done", this::onClose);

        int l = x, r = x + 162, top = y + 24;
        card(l, top, 158, 84);
        card(r, top, 158, 84);

        toggle(l, top + 2, "Left clicker", () -> c.left, () -> c.left = !c.left);
        slider(l, top + 22, "Min CPS", 1, 50, () -> c.leftMin, v -> { c.leftMin = v; c.leftMax = Math.max(v, c.leftMax); });
        slider(l, top + 42, "Max CPS", 1, 50, () -> c.leftMax, v -> { c.leftMax = v; c.leftMin = Math.min(v, c.leftMin); });
        choice(l + 6, top + 64, "Sword only", c.swordOnly, () -> c.swordOnly = true, () -> c.swordOnly = false);

        toggle(r, top + 2, "Right clicker", () -> c.right, () -> c.right = !c.right);
        slider(r, top + 22, "Min CPS", 1, 50, () -> c.rightMin, v -> { c.rightMin = v; c.rightMax = Math.max(v, c.rightMax); });
        slider(r, top + 42, "Max CPS", 1, 50, () -> c.rightMax, v -> { c.rightMax = v; c.rightMin = Math.min(v, c.rightMin); });
        g.centeredText(font, "Hold right mouse", r + 79, top + 68, MUTED);

        int fp = top + 88;
        card(x, fp, 320, 44);
        toggle(l, fp + 2, "Fast Place", () -> c.fastPlace, () -> c.fastPlace = !c.fastPlace);
        choice(l + 6, fp + 24, "Blocks only", c.blocksOnly, () -> c.blocksOnly = true, () -> c.blocksOnly = false);
        slider(r, fp + 12, "Delay (ticks)", 0, 4, () -> c.placeDelay, v -> c.placeDelay = v);

        int hud = fp + 48;
        card(x, hud, 320, 44);
        toggle(l, hud + 2, "HUD", () -> c.showHud, () -> c.showHud = !c.showHud);
        button(r + 6, hud + 4, 146, 16, CORNERS[Math.floorMod(c.hudCorner, 4)], () -> c.hudCorner = Math.floorMod(c.hudCorner + 1, 4));
        button(x + 6, hud + 24, 308, 16, serverLabel(), this::toggleServer);

        int mode = hud + 48;
        card(x, mode, 320, 24);
        toggle(l, mode + 3, "Singleplayer", () -> c.singleplayer, () -> c.singleplayer = !c.singleplayer);
        toggle(r, mode + 3, "Multiplayer", () -> c.multiplayer, () -> c.multiplayer = !c.multiplayer);
    }

    private void card(int x, int y, int w, int h) { round(x, y, w, h, 8, CARD); }

    /** Filled rectangle with rounded corners, drawn one pixel row at a time. */
    private void round(int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    private void button(int x, int y, int w, int h, String label, Runnable action) {
        Hit hit = new Hit(x, y, w, h, action);
        hits.add(hit);
        round(x, y, w, h, 7, hit.has(mx, my) ? HOVER : ROW);
        g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, WHITE);
    }

    /** Two buttons side by side; the selected one is highlighted. */
    private void choice(int x, int y, String only, boolean onlySelected, Runnable pickOnly, Runnable pickAll) {
        segment(x, y, only, onlySelected, pickOnly);
        segment(x + 74, y, "All items", !onlySelected, pickAll);
    }

    private void segment(int x, int y, String label, boolean selected, Runnable action) {
        Hit hit = new Hit(x, y, 72, 16, action);
        hits.add(hit);
        round(x, y, 72, 16, 7, selected ? SELECTED : hit.has(mx, my) ? HOVER : ROW);
        g.centeredText(font, label, x + 36, y + 4, selected ? WHITE : MUTED);
    }

    private void toggle(int x, int y, String label, BooleanSupplier on, Runnable action) {
        Hit hit = new Hit(x + 4, y, 150, 18, action);
        hits.add(hit);
        if (hit.has(mx, my)) round(x + 4, y, 150, 18, 7, 0x30FFFFFF);
        g.text(font, label, x + 8, y + 5, WHITE);
        boolean v = on.getAsBoolean();
        int sx = x + 126;
        round(sx, y + 3, 26, 12, 6, v ? ON : GREY);
        int knob = v ? sx + 16 : sx + 2;
        round(knob, y + 5, 8, 8, 4, WHITE);
    }

    private void slider(int x, int y, String label, int min, int max, IntSupplier get, IntConsumer set) {
        int value = get.getAsInt(), bx = x + 8, bw = 142;
        sliders.add(new Slider(bx, y, bw, min, max, set));
        g.text(font, label, bx, y + 2, MUTED);
        String n = String.valueOf(value);
        g.text(font, n, bx + bw - font.width(n), y + 2, ACCENT);
        int fill = (int) Math.round((value - min) / (double) (max - min) * bw);
        round(bx, y + 13, bw, 3, 1, ROW);
        round(bx, y + 13, fill, 3, 1, ACCENT);
        round(bx + fill - 3, y + 11, 7, 7, 3, WHITE);
    }

    private String serverLabel() {
        if (minecraft.hasSingleplayerServer()) {
            String world = minecraft.getSingleplayerServer().isPublished() ? "LAN world: " : "Singleplayer: ";
            return world + (CpsControl.allowed(minecraft) ? "allowed" : "switched off");
        }
        if (minecraft.getCurrentServer() == null) return "Not in a world";
        boolean listed = CpsControl.config.allowedServers.contains(minecraft.getCurrentServer().ip.toLowerCase());
        return listed ? "§aServer allowed§r (click to remove)" : "Allow server (only if rules permit)";
    }

    private void toggleServer() {
        if (minecraft.hasSingleplayerServer() || minecraft.getCurrentServer() == null) return;
        String ip = minecraft.getCurrentServer().ip.toLowerCase();
        List<String> list = CpsControl.config.allowedServers;
        if (!list.remove(ip)) list.add(ip);
        CpsControl.config.save();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Slider s : sliders) if (s.has(event.x(), event.y())) { dragging = s; s.drag(event.x()); return true; }
            for (Hit h : hits) if (h.has(event.x(), event.y())) { h.action().run(); return true; }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        dragging.drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public void removed() { CpsControl.config.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
