package de.taschenhandy;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Kontakte und Discord-Link, gespeichert in config/taschenhandy.txt */
public final class Store {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    // nur Discord-Einladungen werden geoeffnet
    private static final Pattern INVITE = Pattern.compile(
            "https://(?:discord\\.gg|discord\\.com/invite)/[A-Za-z0-9-]{2,32}(?![A-Za-z0-9\\-./?#@:_%])");
    private static final List<String> CONTACTS = new ArrayList<>();
    private static String discord = "";
    private static boolean loaded;

    private Store() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("taschenhandy.txt");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(file())) return;
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                if (line.startsWith("discord=")) discord = findInvite(line) == null ? "" : findInvite(line);
                else if (NAME.matcher(line).matches()) CONTACTS.add(line);
            }
        } catch (IOException e) {
            System.err.println("Taschenhandy: Laden fehlgeschlagen: " + e);
        }
    }

    private static void save() {
        List<String> lines = new ArrayList<>(CONTACTS);
        lines.add("discord=" + discord);
        try {
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Taschenhandy: Speichern fehlgeschlagen: " + e);
        }
    }

    public static List<String> contacts() {
        load();
        return new ArrayList<>(CONTACTS);
    }

    public static boolean add(String name) {
        load();
        if (!NAME.matcher(name).matches() || CONTACTS.stream().anyMatch(name::equalsIgnoreCase)) return false;
        CONTACTS.add(name);
        CONTACTS.sort(String.CASE_INSENSITIVE_ORDER);
        save();
        return true;
    }

    public static void remove(String name) {
        load();
        CONTACTS.removeIf(name::equalsIgnoreCase);
        save();
    }

    public static String discord() {
        load();
        return discord;
    }

    public static boolean setDiscord(String text) {
        load();
        String link = findInvite(text);
        if (link == null) return false;
        discord = link;
        save();
        return true;
    }

    public static String findInvite(String text) {
        Matcher m = INVITE.matcher(text);
        return m.find() ? m.group() : null;
    }
}
