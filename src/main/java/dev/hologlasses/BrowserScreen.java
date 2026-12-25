package dev.hologlasses;

import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class BrowserScreen extends Screen {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("hologlasses", "browser");
    // kept between visits so music and videos carry on after closing the screen
    private static MCEFBrowser browser;

    private final String startUrl;
    private boolean loaded;
    private boolean typingUrl;
    private final StringBuilder url = new StringBuilder();
    private int px, py, pw, ph, scale;
    private int ticks;

    public BrowserScreen(String startUrl) {
        super(Component.literal("Browser"));
        this.startUrl = startUrl;
    }

    @Override
    protected void init() {
        MCEFApi.initialize();
        float s = Math.max(60, HoloGlasses.config.size) / 100F;
        pw = (int) (width * s) - 8;
        ph = (int) (height * s) - 30;
        px = (width - pw) / 2;
        py = (height - ph) / 2 + 10;
        scale = Math.max(1, (int) minecraft.getWindow().getGuiScale());
        if (browser != null) {
            browser.resize(pw * scale, ph * scale);
            browser.setFocus(true);
        }
    }

    private void ensure() {
        if (browser == null) {
            MCEFApi.Initialization init = MCEFApi.initialize();
            if (!init.isDone()) return;
            browser = MCEFApi.getInstance().createBrowser(startUrl, false);
            browser.resize(pw * scale, ph * scale);
            browser.setFocus(true);
            minecraft.getTextureManager().register(ID, new BrowserTexture(browser));
            loaded = true;
        } else if (!loaded) {
            browser.getCefBrowser().loadURL(startUrl);
            loaded = true;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void tick() {
        if (browser != null && ++ticks % 20 == 0) {
            browser.getCefBrowser().executeJavaScript("document.querySelectorAll('video,audio').forEach(v=>v.volume="
                    + (HoloGlasses.config.videoVolume / 100.0) + ")", "", 0);
        }
    }

    private static final String[] BAR = {"<", ">", "Reload", "Chess", "Discord", "Stop", "Home", "x"};

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        ensure();
        int accent = HoloGlasses.config.accent();
        g.fill(px - 1, py - 19, px + pw + 1, py + ph + 1, 0xE00E1218);
        g.fill(px - 1, py - 20, px + pw + 1, py - 19, accent);
        int x = px;
        for (String label : BAR) {
            int w = font.width(label) + 8;
            g.fill(x, py - 17, x + w, py - 3, 0xFF303844);
            g.drawString(font, label, x + 4, py - 14, 0xFFFFFFFF);
            x += w + 2;
        }
        g.fill(x, py - 17, px + pw, py - 3, typingUrl ? 0xFF000000 : 0xFF1C222C);
        String shown = typingUrl ? url + "_" : browser == null ? "" : String.valueOf(browser.getCefBrowser().getURL());
        g.drawString(font, font.plainSubstrByWidth(shown, Math.max(0, px + pw - x - 6)), x + 4, py - 14, 0xFFCCD2DA);

        if (browser != null && browser.getTextureView() != null) {
            int tw = pw * scale;
            int th = ph * scale;
            g.blit(RenderPipelines.GUI_TEXTURED, ID, px, py, 0F, 0F, pw, ph, tw, th, tw, th);
        } else {
            g.drawCenteredString(font, "Getting the browser ready (first time downloads files)...",
                    width / 2, height / 2, 0xFFFFFFFF);
        }
    }

    private void toolbar(int mouseX) {
        int x = px;
        for (String label : BAR) {
            int w = font.width(label) + 8;
            if (mouseX >= x && mouseX < x + w) {
                press(label);
                return;
            }
            x += w + 2;
        }
        typingUrl = true;
        url.setLength(0);
    }

    private void press(String label) {
        HoloGlasses.sound(false);
        if (label.equals("x")) {
            onClose();
        } else if (label.equals("Home")) {
            minecraft.setScreen(new PanelScreen());
        } else if (browser != null) {
            switch (label) {
                case "<" -> browser.getCefBrowser().goBack();
                case ">" -> browser.getCefBrowser().goForward();
                case "Reload" -> browser.getCefBrowser().reload();
                case "Chess" -> browser.getCefBrowser().loadURL("https://www.chess.com");
                case "Discord" -> browser.getCefBrowser().loadURL("https://discord.com/app");
                case "Stop" -> {
                    browser.close();
                    browser = null;
                    minecraft.setScreen(new PanelScreen());
                }
                default -> {
                }
            }
        }
    }

    private boolean inPage(double x, double y) {
        return x >= px && x < px + pw && y >= py && y < py + ph;
    }

    private MouseButtonEvent local(MouseButtonEvent e) {
        return new MouseButtonEvent((e.x() - px) * scale, (e.y() - py) * scale, e.buttonInfo());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.y() >= py - 17 && event.y() < py - 3 && event.x() >= px && event.x() < px + pw) {
            toolbar((int) event.x());
            return true;
        }
        typingUrl = false;
        if (browser != null && inPage(event.x(), event.y())) {
            browser.setFocus(true);
            browser.onMouseClicked(local(event), doubled);
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (browser != null) browser.onMouseReleased(local(event));
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        mouseMoved(event.x(), event.y());
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (browser != null && inPage(x, y)) browser.onMouseMoved((int) ((x - px) * scale), (int) ((y - py) * scale));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (browser != null && inPage(x, y)) {
            browser.onMouseScrolled((int) ((x - px) * scale), (int) ((y - py) * scale), vertical);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(event);
        if (typingUrl) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !url.isEmpty()) url.deleteCharAt(url.length() - 1);
            if (key == GLFW.GLFW_KEY_V && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
                url.append(minecraft.keyboardHandler.getClipboard());
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) go(url.toString().trim());
            return true;
        }
        if (browser != null) browser.onKeyPressed(event);
        return true;
    }

    private void go(String input) {
        typingUrl = false;
        if (input.isEmpty() || browser == null) return;
        String target = input.startsWith("http") ? input
                : input.contains(".") && !input.contains(" ") ? "https://" + input
                : "https://www.google.com/search?q=" + URLEncoder.encode(input, StandardCharsets.UTF_8);
        browser.getCefBrowser().loadURL(target);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (browser != null && !typingUrl) browser.onKeyReleased(event);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (typingUrl) url.append(event.codepointAsString());
        else if (browser != null) browser.onCharTyped(event);
        return true;
    }

    @Override
    public void removed() {
        if (browser != null) browser.setFocus(false);
    }
}
