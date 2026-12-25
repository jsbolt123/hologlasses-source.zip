package dev.hologlasses;

import net.fabricmc.loader.api.FabricLoader;

import java.util.UUID;

/**
 * Talks to Simple Voice Chat by reflection, so the mod still builds and runs without it.
 * These are the same packets Simple Voice Chat's own group screens send.
 */
public final class Voice {
    private static final String NET = "de.maxhenkel.voicechat.net.";

    private Voice() {
    }

    public static boolean ready() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) return false;
        try {
            Class<?> m = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
            return m.getMethod("getClient").invoke(null) != null;
        } catch (Throwable t) {
            HoloGlasses.LOG.warn("Voice chat check failed", t);
            return false;
        }
    }

    public static UUID currentGroup() {
        try {
            Class<?> m = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
            Object states = m.getMethod("getPlayerStateManager").invoke(null);
            return (UUID) states.getClass().getMethod("getGroupID").invoke(states);
        } catch (Throwable t) {
            HoloGlasses.LOG.warn("Could not read voice group", t);
            return null;
        }
    }

    public static boolean create(String name, String password) {
        try {
            Class<?> type = Class.forName("de.maxhenkel.voicechat.api.Group$Type");
            Object normal = type.getField("NORMAL").get(null);
            return send(Class.forName(NET + "CreateGroupPacket")
                    .getConstructor(String.class, String.class, type)
                    .newInstance(name, password, normal));
        } catch (Throwable t) {
            HoloGlasses.LOG.warn("Could not create voice group", t);
            return false;
        }
    }

    public static boolean join(UUID group, String password) {
        try {
            return send(Class.forName(NET + "JoinGroupPacket")
                    .getConstructor(UUID.class, String.class)
                    .newInstance(group, password));
        } catch (Throwable t) {
            HoloGlasses.LOG.warn("Could not join voice group", t);
            return false;
        }
    }

    public static void leave() {
        try {
            send(Class.forName(NET + "LeaveGroupPacket").getConstructor().newInstance());
        } catch (Throwable t) {
            HoloGlasses.LOG.warn("Could not leave voice group", t);
        }
    }

    private static boolean send(Object packet) throws ReflectiveOperationException {
        Class<?> manager = Class.forName(NET + "ClientServerNetManager");
        manager.getMethod("sendToServer", Class.forName(NET + "Packet")).invoke(null, packet);
        return true;
    }
}
