package dev.hologlasses;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Friend features travel inside private messages: "/msg Name HG1 <me> <type> ...".
 * The mod hides these lines, so no extra server is needed.
 */
public final class Net {
    private static final String TAG = "HG1 ";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.]{1,17}");
    private static final Random RANDOM = new Random();
    private static final ArrayDeque<String> QUEUE = new ArrayDeque<>();
    private static final Map<String, String[]> PARTS = new HashMap<>();
    private static int wait;

    public static int unread;
    public static String ringingFrom;
    private static UUID ringingGroup;
    private static String ringingPassword;
    private static int ringTicks;

    public static String callWith;
    public static String callState = ""; // Starting, Calling, In call
    private static String callPassword;
    private static UUID groupBefore;
    private static int callTicks;

    private Net() {
    }

    public static List<String> online() {
        List<String> names = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener c = mc.getConnection();
        if (c == null || mc.player == null) return names;
        for (PlayerInfo info : c.getOnlinePlayers()) {
            String n = info.getProfile().name();
            if (!n.equalsIgnoreCase(me()) && NAME.matcher(n).matches()) names.add(n);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private static String me() {
        return Minecraft.getInstance().getUser().getName();
    }

    private static void queue(String to, String body) {
        if (NAME.matcher(to).matches()) QUEUE.add("msg " + to + " " + TAG + me() + " " + body);
    }

    public static void text(String to, String message) {
        queue(to, "M " + message);
        log(to, me(), message);
    }

    private static void log(String friend, String who, String text) {
        List<String> chats = HoloGlasses.config.chats;
        chats.add(friend + "\t" + who + "\t" + text.replace('\t', ' '));
        while (chats.size() > 300) chats.remove(0);
        HoloGlasses.config.save();
    }

    /** Sends a small photo (already encoded) to every online friend. */
    public static int post(String data) {
        List<String> online = online();
        int sent = 0;
        String id = Integer.toHexString(RANDOM.nextInt(0xFFFFFF));
        int size = 190;
        int total = (data.length() + size - 1) / size;
        for (String friend : HoloGlasses.config.friends) {
            if (!online.contains(friend)) continue;
            for (int i = 0; i < total; i++) {
                queue(friend, "P " + id + " " + i + " " + total + " "
                        + data.substring(i * size, Math.min(data.length(), (i + 1) * size)));
            }
            sent++;
        }
        return sent;
    }

    public static int pending() {
        return QUEUE.size();
    }

    public static void call(String friend) {
        if (callWith != null) return;
        if (!Voice.ready()) {
            HoloGlasses.toast("Simple Voice Chat is not connected");
            return;
        }
        callWith = friend;
        callState = "Starting";
        callTicks = 0;
        groupBefore = Voice.currentGroup();
        callPassword = Long.toHexString(RANDOM.nextLong());
        if (!Voice.create("Call " + Integer.toHexString(RANDOM.nextInt(0xFFFF)), callPassword)) hangUp(false);
    }

    public static void accept() {
        if (ringingFrom == null) return;
        if (!Voice.ready()) {
            HoloGlasses.toast("Simple Voice Chat is not connected");
            return;
        }
        if (callWith != null) hangUp(true);
        if (Voice.join(ringingGroup, ringingPassword)) {
            callWith = ringingFrom;
            callState = "In call";
            queue(callWith, "A");
        }
        ringingFrom = null;
    }

    public static void decline() {
        if (ringingFrom != null) queue(ringingFrom, "D");
        ringingFrom = null;
    }

    public static void hangUp(boolean tell) {
        if (callWith == null) return;
        if (tell) queue(callWith, "E");
        Voice.leave();
        callWith = null;
        callState = "";
    }

    /** Returns true if the line was ours and should be hidden from chat. */
    public static boolean receive(String line, String sender) {
        int at = line.indexOf(TAG);
        if (at < 0) return false;
        String[] p = line.substring(at + TAG.length()).split(" ", 3);
        if (p.length < 2 || !NAME.matcher(p[0]).matches()) return false;
        String from = p[0];
        if (from.equalsIgnoreCase(me())) return true;
        if (sender != null) {
            if (!sender.equalsIgnoreCase(from)) return true; // echo or fake
        } else if (!line.substring(0, at).contains(from)) {
            return true;
        }
        String rest = p.length > 2 ? p[2] : "";
        try {
            handle(from, p[1], rest);
        } catch (RuntimeException e) {
            HoloGlasses.LOG.warn("Bad message from {}", from, e);
        }
        return true;
    }

    private static void handle(String from, String type, String rest) {
        switch (type) {
            case "M" -> {
                log(from, from, rest);
                unread++;
                HoloGlasses.sound(false);
                HoloGlasses.toast("Message from " + from);
            }
            case "C" -> {
                String[] a = rest.split(" ");
                ringingGroup = UUID.fromString(a[0]);
                ringingPassword = a[1];
                ringingFrom = from;
                ringTicks = 0;
            }
            case "A" -> {
                if (from.equals(callWith)) callState = "In call";
            }
            case "D", "E" -> {
                if (from.equals(callWith)) {
                    HoloGlasses.toast(type.equals("D") ? from + " declined" : "Call ended");
                    hangUp(false);
                }
                if (from.equals(ringingFrom)) ringingFrom = null;
            }
            case "P" -> {
                String[] a = rest.split(" ", 4);
                int i = Integer.parseInt(a[1]);
                int total = Integer.parseInt(a[2]);
                if (total < 1 || total > 16 || i < 0 || i >= total) return;
                String key = from + "-" + a[0].replaceAll("[^0-9a-f]", "");
                if (PARTS.size() > 20) PARTS.clear();
                String[] parts = PARTS.computeIfAbsent(key, k -> new String[total]);
                if (parts.length != total) return;
                parts[i] = a[3];
                if (Arrays.stream(parts).allMatch(x -> x != null)) {
                    PARTS.remove(key);
                    Photos.saveFeed(String.join("", parts), from);
                    HoloGlasses.toast(from + " posted on Blockgram");
                }
            }
            default -> {
            }
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.getConnection() == null) return;
        // one message every 1.5 seconds keeps the server's spam filter happy
        if (wait > 0) wait--;
        else if (!QUEUE.isEmpty()) {
            mc.getConnection().sendCommand(QUEUE.poll());
            wait = 30;
        }
        if (ringingFrom != null) {
            if (ringTicks % 30 == 0) HoloGlasses.sound(true);
            if (++ringTicks > 600) ringingFrom = null;
        }
        if (callWith != null) {
            callTicks++;
            if (callState.equals("Starting")) {
                UUID group = Voice.currentGroup();
                if (group != null && !group.equals(groupBefore)) {
                    queue(callWith, "C " + group + " " + callPassword);
                    callState = "Calling";
                    callTicks = 0;
                } else if (callTicks > 100) {
                    HoloGlasses.toast("Server would not make a voice group");
                    hangUp(false);
                }
            } else if (callState.equals("Calling") && callTicks > 700) {
                HoloGlasses.toast("No answer");
                hangUp(true);
            }
        }
    }

    public static void reset() {
        QUEUE.clear();
        PARTS.clear();
        callWith = null;
        callState = "";
        ringingFrom = null;
    }
}
