package dev.hologlasses;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The floating screen. Everything is drawn in a 400x230 space, then scaled and placed. */
public class PanelScreen extends Screen {
    private static final int W = 400;
    private static final int H = 230;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFAAB0B8;

    private enum App { HOME, BLOCKGRAM, MESSAGES, CHAT, PHONE, GALLERY, ARCADE, SETTINGS }

    private record Hit(int x, int y, int w, int h, Runnable action) {
    }

    private final List<Hit> hits = new ArrayList<>();
    private App app = App.HOME;
    private float scale;
    private float left;
    private float top;
    private int mx;
    private int my;
    private boolean dragging;
    private double dragX;
    private double dragY;
    private String chatWith = "";
    private final StringBuilder typing = new StringBuilder();
    private int page;
    private Path viewing;
    private Snake snake;
    private int ticks;

    public PanelScreen() {
        super(Component.literal("Holo Glasses"));
        if (Net.ringingFrom != null || Net.callWith != null) app = App.PHONE;
    }

    private Config cfg() {
        return HoloGlasses.config;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // no blur: you keep seeing the world behind the hologram
    }

    @Override
    public void tick() {
        ticks++;
        if (app == App.ARCADE && snake != null && ticks % 3 == 0) snake.step();
    }

    @Override
    public void removed() {
        Photos.release();
        cfg().save();
    }

    private void layout() {
        scale = Math.min((float) width / W, (float) height / H) * cfg().size / 100F;
        float x = (width - W * scale) / 2 + cfg().panelX;
        float y = (height - H * scale) / 2 + cfg().panelY;
        left = Math.max(0, Math.min(width - W * scale, x));
        top = Math.max(0, Math.min(height - H * scale, y));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        layout();
        hits.clear();
        mx = (int) ((mouseX - left) / scale);
        my = (int) ((mouseY - top) / scale);
        int accent = cfg().accent();

        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);

        int alpha = Math.max(20, cfg().background) * 255 / 100;
        g.fill(0, 0, W, H, (alpha << 24) | 0x0E1218);
        g.fill(0, 0, W, 1, accent);
        g.fill(0, H - 1, W, H, accent);
        g.fill(0, 0, 1, H, accent);
        g.fill(W - 1, 0, W, H, accent);

        g.drawString(font, time(), 8, 6, WHITE);
        String title = app == App.CHAT ? chatWith
                : app == App.HOME ? "" : app.name().charAt(0) + app.name().substring(1).toLowerCase(Locale.ROOT);
        g.drawCenteredString(font, title, W / 2, 6, WHITE);
        if (app != App.HOME) button(g, W - 74, 3, 48, 14, "Home", 0x80303844, () -> open(App.HOME));
        button(g, W - 22, 3, 18, 14, "x", 0x80803038, this::onClose);

        switch (app) {
            case HOME -> home(g);
            case BLOCKGRAM -> blockgram(g);
            case MESSAGES -> contacts(g, false);
            case CHAT -> chat(g);
            case PHONE -> phone(g);
            case GALLERY -> gallery(g);
            case ARCADE -> arcade(g);
            case SETTINGS -> settings(g);
        }

        if (cfg().scanlines) {
            for (int y = 2; y < H - 1; y += 3) g.fill(1, y, W - 1, y + 1, 0x22000000);
        }
        g.fill(W / 2 - 30, H + 4, W / 2 + 30, H + 7, 0xC0FFFFFF);
        g.pose().popMatrix();
    }

    private static String time() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private void open(App next) {
        app = next;
        page = 0;
        viewing = null;
        typing.setLength(0);
        if (next == App.MESSAGES) Net.unread = 0;
        if (next == App.ARCADE) snake = new Snake();
    }

    private boolean over(int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int color, Runnable action) {
        g.fill(x, y, x + w, y + h, over(x, y, w, h) ? (color | 0xFF000000) : color);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, WHITE);
        hits.add(new Hit(x, y, w, h, action));
    }

    // ---- home

    private void home(GuiGraphics g) {
        g.pose().pushMatrix();
        g.pose().translate(14, 30);
        g.pose().scale(3, 3);
        g.drawString(font, time(), 0, 0, WHITE);
        g.pose().popMatrix();
        g.drawString(font, LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)), 14, 60, WHITE);
        g.drawString(font, minecraft.getUser().getName(), 14, 74, cfg().accent());

        button(g, 14, 98, 110, 18, "YouTube", 0x80A02028, () -> browse("https://www.youtube.com"));
        button(g, 14, 120, 110, 18, "TikTok", 0x80107878, () -> browse("https://www.tiktok.com"));
        button(g, 14, 142, 110, 18, "Take a photo", 0x80505868, Photos::takePhoto);

        icon(g, 0, 0, "Browser", "B", 0xFF1E7BFF, () -> browse("https://www.google.com"));
        icon(g, 1, 0, "Blockgram", "#", 0xFF7BC618, () -> open(App.BLOCKGRAM));
        icon(g, 2, 0, "Messages" + (Net.unread > 0 ? " (" + Net.unread + ")" : ""), "M", 0xFF1FD13A, () -> open(App.MESSAGES));
        icon(g, 3, 0, "Phone", "P", 0xFF22D644, () -> open(App.PHONE));
        icon(g, 0, 1, "Camera", "O", 0xFF77706A, Photos::takePhoto);
        icon(g, 1, 1, "Gallery", "G", 0xFFFF2D5E, () -> open(App.GALLERY));
        icon(g, 2, 1, "Arcade", "A", 0xFFC64CF0, () -> open(App.ARCADE));
        icon(g, 3, 1, "Settings", "S", 0xFFA8A29A, () -> open(App.SETTINGS));
    }

    private void icon(GuiGraphics g, int col, int row, String label, String letter, int color, Runnable action) {
        int x = 152 + col * 60;
        int y = 44 + row * 64;
        boolean hover = over(x, y, 44, 52);
        int grow = hover ? 2 : 0;
        // rounded tile
        g.fill(x + 8 - grow, y - grow, x + 36 + grow, y + 36 + grow, color);
        g.fill(x + 4 - grow, y + 4, x + 40 + grow, y + 32, color);
        g.drawCenteredString(font, letter, x + 22, y + 14, WHITE);
        g.drawCenteredString(font, label, x + 22, y + 42, WHITE);
        hits.add(new Hit(x, y, 44, 52, action));
    }

    private void browse(String url) {
        if (!FabricLoader.getInstance().isModLoaded("mcef-modern")) {
            HoloGlasses.toast("Install MCEF Modern to use the browser");
            return;
        }
        // separate class so nothing from MCEF loads when it is not installed
        minecraft.setScreen(new BrowserScreen(url));
    }

    // ---- friends, messages, calls

    private void contacts(GuiGraphics g, boolean calling) {
        List<String> names = new ArrayList<>(Net.online());
        List<String> friends = cfg().friends;
        for (String f : friends) if (!names.contains(f)) names.add(f);
        names.sort((a, b) -> Boolean.compare(!friends.contains(a), !friends.contains(b)));
        List<String> online = Net.online();
        if (names.isEmpty()) g.drawCenteredString(font, "Nobody else is online", W / 2, 100, GREY);

        int per = 8;
        page = Math.max(0, Math.min(page, (names.size() - 1) / per));
        for (int i = 0; i < per && page * per + i < names.size(); i++) {
            String name = names.get(page * per + i);
            int y = 26 + i * 21;
            boolean friend = friends.contains(name);
            boolean on = online.contains(name);
            g.fill(10, y, W - 10, y + 18, 0x60303844);
            g.drawString(font, (friend ? "* " : "") + name + (on ? "" : " (offline)"), 16, y + 5, on ? WHITE : GREY);
            button(g, W - 82, y + 2, 68, 14, friend ? "Remove" : "Add friend", 0x80505868, () -> {
                if (!friends.remove(name)) friends.add(name);
                cfg().save();
            });
            if (on) {
                button(g, W - 134, y + 2, 48, 14, calling ? "Call" : "Chat", 0x80208838, () -> {
                    if (calling) {
                        Net.call(name);
                    } else {
                        chatWith = name;
                        open(App.CHAT);
                    }
                });
            }
        }
        pager(g, names.size(), per);
    }

    private void pager(GuiGraphics g, int total, int per) {
        if (total <= per) return;
        button(g, W / 2 - 46, H - 20, 20, 14, "<", 0x80505868, () -> page--);
        button(g, W / 2 + 26, H - 20, 20, 14, ">", 0x80505868, () -> page = Math.min(page + 1, (total - 1) / per));
        g.drawCenteredString(font, (page + 1) + "/" + ((total - 1) / per + 1), W / 2, H - 17, GREY);
    }

    private void chat(GuiGraphics g) {
        List<String[]> lines = new ArrayList<>();
        for (String line : cfg().chats) {
            String[] p = line.split("\t", 3);
            if (p.length == 3 && p[0].equals(chatWith)) {
                for (String part : wrap(p[1] + ": " + p[2], W - 32)) lines.add(new String[]{p[1], part});
            }
        }
        int start = Math.max(0, lines.size() - 14);
        for (int i = start; i < lines.size(); i++) {
            boolean mine = lines.get(i)[0].equals(minecraft.getUser().getName());
            g.drawString(font, lines.get(i)[1], 14, 24 + (i - start) * 12, mine ? cfg().accent() : WHITE);
        }
        g.fill(10, H - 28, W - 70, H - 10, 0x90000000);
        String shown = typing + (ticks / 10 % 2 == 0 ? "_" : "");
        while (font.width(shown) > W - 90) shown = shown.substring(1);
        g.drawString(font, shown, 14, H - 23, WHITE);
        button(g, W - 64, H - 28, 54, 18, "Send", 0x80208838, this::sendTyped);
    }

    private List<String> wrap(String text, int max) {
        List<String> out = new ArrayList<>();
        while (font.width(text) > max) {
            String head = font.plainSubstrByWidth(text, max);
            out.add(head);
            text = text.substring(head.length());
        }
        out.add(text);
        return out;
    }

    private void sendTyped() {
        String text = typing.toString().trim();
        if (text.isEmpty()) return;
        Net.text(chatWith, text);
        typing.setLength(0);
    }

    private void phone(GuiGraphics g) {
        if (Net.ringingFrom != null) {
            g.drawCenteredString(font, Net.ringingFrom + " is calling", W / 2, 80, WHITE);
            button(g, W / 2 - 90, 110, 80, 22, "Answer", 0x80208838, Net::accept);
            button(g, W / 2 + 10, 110, 80, 22, "Decline", 0x80A02028, Net::decline);
        } else if (Net.callWith != null) {
            g.drawCenteredString(font, Net.callWith, W / 2, 80, WHITE);
            g.drawCenteredString(font, Net.callState, W / 2, 94, cfg().accent());
            button(g, W / 2 - 40, 120, 80, 22, "Hang up", 0x80A02028, () -> Net.hangUp(true));
        } else {
            contacts(g, true);
        }
    }

    // ---- photos

    private void picture(GuiGraphics g, Path file, int x, int y, int w, int h) {
        Photos.Picture p = Photos.picture(file);
        if (p == null) return;
        g.blit(RenderPipelines.GUI_TEXTURED, p.id(), x, y, 0F, 0F, w, h, p.width(), p.height(), p.width(), p.height());
    }

    private void gallery(GuiGraphics g) {
        if (viewing != null) {
            picture(g, viewing, 56, 22, 288, 162);
            button(g, 60, H - 36, 80, 18, "Back", 0x80505868, () -> viewing = null);
            button(g, 150, H - 36, 100, 18, "Post to friends", 0x80208838, () -> {
                if (Net.pending() > 0) {
                    HoloGlasses.toast("Still sending, wait a bit");
                    return;
                }
                String data = Photos.encode(viewing);
                if (data == null) return;
                int sent = Net.post(data);
                HoloGlasses.toast(sent == 0 ? "No friends online" : "Posting to " + sent + " friend(s)...");
                if (sent > 0) Photos.saveFeed(data, minecraft.getUser().getName());
            });
            button(g, 260, H - 36, 80, 18, "Delete", 0x80A02028, () -> {
                try {
                    Files.deleteIfExists(viewing);
                } catch (java.io.IOException e) {
                    HoloGlasses.toast("Could not delete");
                }
                viewing = null;
            });
            return;
        }
        List<Path> files = Photos.list("photos");
        if (files.isEmpty()) g.drawCenteredString(font, "No photos yet. Use the Camera.", W / 2, 100, GREY);
        int per = 9;
        page = Math.max(0, Math.min(page, (files.size() - 1) / per));
        for (int i = 0; i < per && page * per + i < files.size(); i++) {
            Path file = files.get(page * per + i);
            int x = 32 + (i % 3) * 116;
            int y = 24 + (i / 3) * 61;
            picture(g, file, x, y, 104, 58);
            hits.add(new Hit(x, y, 104, 58, () -> viewing = file));
        }
        pager(g, files.size(), per);
    }

    private void blockgram(GuiGraphics g) {
        List<Path> files = Photos.list("feed");
        if (files.isEmpty()) {
            g.drawCenteredString(font, "No posts yet", W / 2, 90, WHITE);
            g.drawCenteredString(font, "Gallery > pick a photo > Post to friends", W / 2, 106, GREY);
        }
        if (Net.pending() > 0) g.drawString(font, "Sending: " + Net.pending() + " left", 10, 20, GREY);
        page = Math.max(0, Math.min(page, files.size() - 1));
        if (files.isEmpty()) return;
        Path file = files.get(page);
        String name = file.getFileName().toString();
        int dash = name.indexOf('-');
        g.drawString(font, name.substring(dash + 1, name.length() - 4), 70, 22, cfg().accent());
        picture(g, file, 70, 34, 260, 146);
        pager(g, files.size(), 1);
    }

    // ---- arcade

    private void arcade(GuiGraphics g) {
        if (snake == null) snake = new Snake();
        int cell = 12;
        int ox = (W - Snake.W * cell) / 2;
        int oy = 30;
        g.fill(ox, oy, ox + Snake.W * cell, oy + Snake.H * cell, 0xA0000000);
        for (int b : snake.body) square(g, ox, oy, cell, b, cfg().accent());
        square(g, ox, oy, cell, snake.food, 0xFFFF4040);
        g.drawString(font, "Snake  score " + (snake.body.size() - 2), ox, 20, WHITE);
        if (snake.dead) button(g, W / 2 - 50, 100, 100, 20, "Play again", 0x80208838, () -> snake = new Snake());
        else g.drawCenteredString(font, "Arrows or WASD", W / 2, H - 16, GREY);
    }

    private void square(GuiGraphics g, int ox, int oy, int cell, int index, int color) {
        int x = ox + (index % Snake.W) * cell;
        int y = oy + (index / Snake.W) * cell;
        g.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, color);
    }

    // ---- settings

    private void settings(GuiGraphics g) {
        Config c = cfg();
        number(g, 24, "Size", c.size, v -> c.size = clamp(v, 40, 100));
        number(g, 40, "Background", c.background, v -> c.background = clamp(v, 20, 100));
        toggle(g, 56, "Glasses frame in view", c.frameInView, () -> c.frameInView = !c.frameInView);
        toggle(g, 72, "Hologram scanlines", c.scanlines, () -> c.scanlines = !c.scanlines);
        number(g, 88, "Mini size", c.miniSize, v -> c.miniSize = clamp(v, 50, 150));
        number(g, 104, "Video volume", c.videoVolume, v -> c.videoVolume = clamp(v, 0, 100));

        g.drawString(font, "Mini mode (H)", 14, 123, WHITE);
        String[] corners = {"Top left", "Top right", "Bottom left", "Bottom right"};
        for (int i = 0; i < 4; i++) {
            int index = i;
            button(g, 110 + i * 70, 120, 66, 14, corners[i], c.miniCorner == i ? 0xC0E08A10 : 0x80505868,
                    () -> c.miniCorner = index);
        }
        g.drawString(font, "Hologram", 14, 142, WHITE);
        for (int i = 0; i < Config.HOLOGRAM.length; i++) {
            int index = i;
            swatch(g, 110 + i * 20, 139, Config.HOLOGRAM[i], c.hologram == i, () -> c.hologram = index);
        }
        g.drawString(font, "Frames", 14, 160, WHITE);
        for (int i = 0; i < GlassesLayer.FRAME_SWATCH.length; i++) {
            int index = i;
            swatch(g, 110 + i * 20, 157, GlassesLayer.FRAME_SWATCH[i], c.frames == i, () -> c.frames = index);
        }
        button(g, 14, 182, 110, 18, "Take off glasses", 0x80505868, () -> {
            c.glassesOn = false;
            c.mini = false;
            onClose();
        });
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void number(GuiGraphics g, int y, String label, int value, java.util.function.IntConsumer set) {
        g.drawString(font, label, 14, y + 3, WHITE);
        button(g, 200, y, 16, 13, "-", 0x80305058, () -> set.accept(value - 10));
        g.drawCenteredString(font, value + "%", 242, y + 3, WHITE);
        button(g, 268, y, 16, 13, "+", 0x80305058, () -> set.accept(value + 10));
    }

    private void toggle(GuiGraphics g, int y, String label, boolean on, Runnable flip) {
        g.drawString(font, label, 14, y + 3, WHITE);
        button(g, 224, y, 36, 13, on ? "On" : "Off", on ? 0xC0208838 : 0x80505868, flip);
    }

    private void swatch(GuiGraphics g, int x, int y, int color, boolean chosen, Runnable action) {
        if (chosen) g.fill(x - 2, y - 2, x + 15, y + 15, WHITE);
        g.fill(x, y, x + 13, y + 13, color);
        hits.add(new Hit(x, y, 13, 13, action));
    }

    // ---- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        layout();
        mx = (int) ((event.x() - left) / scale);
        my = (int) ((event.y() - top) / scale);
        if (event.button() == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (over(h.x(), h.y(), h.w(), h.h())) {
                    HoloGlasses.sound(false);
                    h.action().run();
                    cfg().save();
                    return true;
                }
            }
            if (over(0, 0, W, 20) || over(W / 2 - 40, H, 80, 12)) {
                dragging = true;
                dragX = event.x() - left;
                dragY = event.y() - top;
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        float x = (float) (event.x() - dragX);
        float y = (float) (event.y() - dragY);
        // snap to an edge when close
        if (x < 12) x = 0;
        if (y < 12) y = 0;
        if (x > width - W * scale - 12) x = width - W * scale;
        if (y > height - H * scale - 12) y = height - H * scale;
        cfg().panelX = Math.round(x - (width - W * scale) / 2);
        cfg().panelY = Math.round(y - (height - H * scale) / 2);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (app == App.CHAT) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!typing.isEmpty()) typing.deleteCharAt(typing.length() - 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                sendTyped();
                return true;
            }
        }
        if (app == App.ARCADE && snake != null) {
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W) { snake.turn(0, -1); return true; }
            if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_S) { snake.turn(0, 1); return true; }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) { snake.turn(-1, 0); return true; }
            if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) { snake.turn(1, 0); return true; }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (app == App.CHAT) {
            String s = event.codepointAsString();
            if (typing.length() + s.length() <= 150 && !s.equals("\u00a7")) typing.append(s);
            return true;
        }
        return super.charTyped(event);
    }
}
