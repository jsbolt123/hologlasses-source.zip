package dev.hologlasses;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

public final class Photos {
    public static final int W = 48;
    public static final int H = 27;

    public record Picture(Identifier id, int width, int height) {
    }

    private static final Map<Path, Picture> CACHE = new HashMap<>();
    private static int shutter;
    private static boolean hidGui;
    private static int counter;

    private Photos() {
    }

    public static void takePhoto() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        hidGui = mc.options.hideGui;
        mc.options.hideGui = true;
        shutter = 4;
    }

    public static void tick(Minecraft mc) {
        if (shutter == 0 || --shutter > 0) return;
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try {
                image.writeToFile(Config.dir().resolve("photos").resolve(System.currentTimeMillis() + ".png"));
                HoloGlasses.toast("Photo saved");
            } catch (IOException e) {
                HoloGlasses.LOG.warn("Photo failed", e);
            } finally {
                image.close();
                mc.options.hideGui = hidGui;
            }
        });
    }

    /** Newest first. */
    public static List<Path> list(String folder) {
        try (Stream<Path> files = Files.list(Config.dir().resolve(folder))) {
            return files.filter(p -> p.toString().endsWith(".png"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    public static Picture picture(Path file) {
        if (CACHE.containsKey(file)) return CACHE.get(file);
        Picture picture = null;
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            Identifier id = Identifier.fromNamespaceAndPath("hologlasses", "photo/" + (counter++));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "hologlasses photo", image));
            picture = new Picture(id, image.getWidth(), image.getHeight());
        } catch (IOException e) {
            HoloGlasses.LOG.warn("Could not load {}", file, e);
        }
        CACHE.put(file, picture);
        return picture;
    }

    public static void release() {
        for (Picture p : CACHE.values()) {
            if (p != null) Minecraft.getInstance().getTextureManager().release(p.id());
        }
        CACHE.clear();
    }

    /** Shrinks a photo to 48x27, 256 colours, compressed text small enough for chat. */
    public static String encode(Path file) {
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            byte[] raw = new byte[W * H];
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int c = image.getPixel(x * image.getWidth() / W, y * image.getHeight() / H);
                    raw[y * W + x] = (byte) (((c >> 16) & 0xE0) | (((c >> 8) & 0xE0) >> 3) | ((c & 0xC0) >> 6));
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (DeflaterOutputStream zip = new DeflaterOutputStream(out)) {
                zip.write(raw);
            }
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            HoloGlasses.LOG.warn("Could not encode {}", file, e);
            return null;
        }
    }

    public static void saveFeed(String data, String from) {
        try (InflaterInputStream in = new InflaterInputStream(new java.io.ByteArrayInputStream(Base64.getDecoder().decode(data)))) {
            byte[] raw = in.readNBytes(W * H);
            if (raw.length != W * H) return;
            try (NativeImage image = new NativeImage(W, H, false)) {
                for (int i = 0; i < raw.length; i++) {
                    int v = raw[i] & 0xFF;
                    int r = (v >> 5) * 255 / 7;
                    int g = ((v >> 2) & 7) * 255 / 7;
                    int b = (v & 3) * 255 / 3;
                    image.setPixel(i % W, i / W, 0xFF000000 | (r << 16) | (g << 8) | b);
                }
                image.writeToFile(Config.dir().resolve("feed").resolve(System.currentTimeMillis() + "-" + from + ".png"));
            }
        } catch (IOException | IllegalArgumentException e) {
            HoloGlasses.LOG.warn("Bad photo from {}", from, e);
        }
    }
}
