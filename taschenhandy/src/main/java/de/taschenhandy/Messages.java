package de.taschenhandy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Verlauf nur im Arbeitsspeicher, wird beim Verlassen des Servers geleert. */
public final class Messages {
    public static final String MARKER = "[HP] ";
    private static final Map<String, List<String>> CHATS = new HashMap<>();
    private static final Set<String> UNREAD = new HashSet<>();

    private Messages() {}

    public static List<String> history(String name) {
        return CHATS.computeIfAbsent(name, k -> new ArrayList<>());
    }

    public static List<String> chats() {
        List<String> names = new ArrayList<>(CHATS.keySet());
        names.removeIf(n -> CHATS.get(n).isEmpty());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static boolean isUnread(String name) { return UNREAD.contains(name); }

    public static void markRead(String name) { UNREAD.remove(name); }

    public static void clear() {
        CHATS.clear();
        UNREAD.clear();
    }

    public static List<String> onlinePlayers() {
        Minecraft mc = Minecraft.getInstance();
        List<String> names = new ArrayList<>();
        if (mc.player == null || mc.player.connection == null) return names;
        String self = mc.player.getGameProfile().name();
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
            String n = info.getProfile().name();
            if (n.matches("[A-Za-z0-9_]{1,16}") && !n.equals(self)) names.add(n);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static void send(String to, String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.connection.sendCommand("msg " + to + " " + MARKER + text);
        history(to).add("Du: " + text);
    }

    public static void receive(String full, String sender) {
        Minecraft mc = Minecraft.getInstance();
        int i = full.indexOf(MARKER);
        if (i < 0 || mc.player == null) return;
        String self = mc.player.getGameProfile().name();
        if (sender == null) {
            // Plugin-Server: Absender steht im Text vor der Markierung
            String prefix = full.substring(0, i);
            for (String n : onlinePlayers()) {
                if (Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(n) + "(?![A-Za-z0-9_])")
                        .matcher(prefix).find()) {
                    sender = n;
                    break;
                }
            }
        }
        if (sender == null || sender.equals(self)) return;
        String text = full.substring(i + MARKER.length());
        List<String> history = history(sender);
        // Echo der eigenen Nachricht auf manchen Servern ueberspringen
        if (!history.isEmpty() && history.get(history.size() - 1).equals("Du: " + text)) return;
        history.add(sender + ": " + text);
        UNREAD.add(sender);
        mc.player.displayClientMessage(Component.literal("Handy: neue Nachricht von " + sender), true);
    }
}
