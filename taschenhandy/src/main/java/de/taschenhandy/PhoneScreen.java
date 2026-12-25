package de.taschenhandy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class PhoneScreen extends Screen {
    private static final int W = 180, H = 220, ROWS = 6;
    private static final String[] APPS = {"Kontakte", "Chats", "Ort", "Discord"};
    private static final int[] COLORS = {0xFF3B82F6, 0xFF22C55E, 0xFFEF4444, 0xFF5865F2};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private enum View { HOME, CONTACTS, CHATS, PLACE, DISCORD, CHAT }

    private View view = View.HOME;
    private String contact;
    private int page;
    private EditBox input;
    private Button join;
    private String note = "";
    private List<String> shown = new ArrayList<>();

    public PhoneScreen() { super(Component.literal("Taschenhandy")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    private void open(View next) {
        view = next;
        page = 0;
        note = "";
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int x = left() + 8, y = top();
        join = null;
        input = null;
        shown = new ArrayList<>();
        if (view == View.HOME) return;
        if (view == View.CHAT) {
            addButton("Discord-Anruf", x, y + H - 76, 81, this::discordCall);
            join = addButton("Beitreten", x + 83, y + H - 76, 81, this::joinCall);
            input = field(x, y + H - 52, W - 60, 200, "Nachricht");
            addButton("Senden", x + W - 58, y + H - 52, 42, this::submit);
            addButton("Zurück", x, y + H - 28, 44, () -> open(View.CONTACTS));
            addButton("Ort", x + 46, y + H - 28, 28, () -> sendLocation(contact));
            addButton("Voice", x + 76, y + H - 28, 40, this::voiceInvite);
            addButton("Löschen", x + 118, y + H - 28, 46, () -> {
                Store.remove(contact);
                open(View.CONTACTS);
            });
            return;
        }
        addButton("Zurück", x, y + H - 28, 56, () -> open(View.HOME));
        if (view == View.DISCORD) {
            input = field(x, y + 40, W - 16, 100, "Einladungslink");
            input.setValue(Store.discord());
            addButton("Speichern", x, y + 64, W - 16, this::submit);
            return;
        }
        int offset = 24;
        if (view == View.CONTACTS) {
            input = field(x, y + 24, W - 40, 16, "Spielername");
            addButton("+", x + W - 36, y + 24, 20, this::submit);
            offset = 48;
        }
        List<String> all = view == View.CHATS ? Messages.chats() : Store.contacts();
        int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
        page = Math.max(0, Math.min(page, pages - 1));
        shown = all.subList(page * ROWS, Math.min(all.size(), (page + 1) * ROWS));
        for (int i = 0; i < shown.size(); i++) {
            String name = shown.get(i);
            addButton(name, x, y + offset + i * 22, W - 16, () -> {
                if (view == View.PLACE) {
                    sendLocation(name);
                } else {
                    contact = name;
                    Messages.markRead(name);
                    open(View.CHAT);
                }
            });
        }
        addButton("<", x + W - 60, y + H - 28, 20, () -> { page--; rebuildWidgets(); });
        addButton(">", x + W - 36, y + H - 28, 20, () -> { page++; rebuildWidgets(); });
    }

    private Button addButton(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 20).build());
    }

    private EditBox field(int x, int y, int w, int max, String hint) {
        EditBox box = new EditBox(font, x, y, w, 20, Component.literal(hint));
        box.setMaxLength(max);
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        setInitialFocus(box);
        return box;
    }

    private void submit() {
        if (input == null) return;
        String text = input.getValue().trim();
        if (text.isEmpty()) return;
        if (view == View.CONTACTS) {
            if (Store.add(text)) rebuildWidgets();
            else note = "Name ungültig oder schon da";
        } else if (view == View.DISCORD) {
            note = Store.setDiscord(text) ? "Gespeichert" : "Kein Discord-Einladungslink";
        } else if (view == View.CHAT && send(contact, text)) {
            input.setValue("");
        }
    }

    private boolean isOnline(String name) {
        return Messages.onlinePlayers().stream().anyMatch(name::equalsIgnoreCase);
    }

    private boolean send(String to, String text) {
        if (!isOnline(to)) {
            note = to + " ist nicht auf diesem Server";
            return false;
        }
        Messages.send(to, text);
        note = "Gesendet";
        return true;
    }

    private void sendLocation(String to) {
        var pos = minecraft.player.blockPosition();
        var dim = minecraft.level.dimension();
        String world = dim == Level.NETHER ? "Nether" : dim == Level.END ? "End" : "Oberwelt";
        send(to, "Ich bin bei " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " (" + world + ")");
    }

    private void discordCall() {
        String link = Store.discord();
        if (link.isEmpty()) {
            note = "Erst Link in der Discord-App speichern";
            return;
        }
        send(contact, "Anruf auf Discord: " + link);
        ConfirmLinkScreen.confirmLinkNow(this, link);
    }

    private String lastInvite() {
        List<String> history = Messages.history(contact);
        for (int i = history.size() - 1; i >= 0; i--) {
            String msg = history.get(i);
            if (msg.startsWith("Du: ")) continue;
            String link = Store.findInvite(msg);
            if (link != null) return link;
        }
        return null;
    }

    private void joinCall() {
        String link = lastInvite();
        if (link != null) ConfirmLinkScreen.confirmLinkNow(this, link);
    }

    private void voiceInvite() {
        minecraft.player.connection.sendCommand("voicechat invite " + contact);
        note = "Einladung geschickt (Gruppe nötig)";
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (input != null && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            submit();
            return true;
        }
        return super.keyPressed(event);
    }

    private int iconX(int i) { return left() + 28 + (i % 2) * 80; }
    private int iconY(int i) { return top() + 58 + (i / 2) * 68; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (view == View.HOME && event.button() == 0) {
            View[] targets = {View.CONTACTS, View.CHATS, View.PLACE, View.DISCORD};
            for (int i = 0; i < APPS.length; i++) {
                if (event.x() >= iconX(i) && event.x() < iconX(i) + 44
                        && event.y() >= iconY(i) && event.y() < iconY(i) + 44) {
                    open(targets[i]);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void rounded(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1 + 3, y1, x2 - 3, y2, color);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, color);
        g.fill(x1, y1 + 3, x2, y2 - 3, color);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int l = left(), t = top();
        rounded(g, l - 6, t - 6, l + W + 6, t + H + 6, 0xFF0B0B0F);
        g.fillGradient(l, t, l + W, t + H, 0xFF1E2A55, 0xFF0F172A);
        g.fill(l + W / 2 - 16, t - 4, l + W / 2 + 16, t - 2, 0xFF333344);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = left() + 8, y = top();
        String clock = LocalTime.now().format(TIME);
        g.drawString(font, clock, left() + W - 8 - font.width(clock), y + 6, 0xFFFFFFFF);
        String title = switch (view) {
            case HOME -> "Handy";
            case CONTACTS -> "Kontakte";
            case CHATS -> "Chats";
            case PLACE -> "Ort senden an";
            case DISCORD -> "Discord-Anruf";
            case CHAT -> contact + (isOnline(contact) ? " (online)" : " (offline)");
        };
        g.drawString(font, title, x, y + 6, 0xFFFFFFFF);

        if (view == View.HOME) {
            for (int i = 0; i < APPS.length; i++) {
                int ix = iconX(i), iy = iconY(i);
                rounded(g, ix, iy, ix + 44, iy + 44, COLORS[i]);
                g.drawCenteredString(font, APPS[i].substring(0, 1), ix + 22, iy + 18, 0xFFFFFFFF);
                g.drawCenteredString(font, APPS[i], ix + 22, iy + 49, 0xFFFFFFFF);
            }
            if (Messages.chats().stream().anyMatch(Messages::isUnread)) {
                g.drawString(font, "●", iconX(1) + 40, iconY(1) - 3, 0xFFFF5555);
            }
            return;
        }
        if (view == View.CHAT) {
            Messages.markRead(contact);
            join.active = lastInvite() != null;
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (String msg : Messages.history(contact)) {
                lines.addAll(font.split(Component.literal(msg), W - 16));
            }
            int max = 10;
            int start = Math.max(0, lines.size() - max);
            for (int i = start; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x, y + 22 + (i - start) * 10, 0xFFDDDDDD);
            }
            g.drawString(font, font.plainSubstrByWidth(note, W - 16), x, y + H - 88, 0xFFFFDD55);
            return;
        }
        int offset = view == View.CONTACTS ? 48 : 24;
        for (int i = 0; i < shown.size(); i++) {
            String name = shown.get(i);
            int rowY = y + offset + 6 + i * 22;
            if (isOnline(name)) g.drawString(font, "●", x + 5, rowY, 0xFF55FF55);
            if (Messages.isUnread(name)) g.drawString(font, "●", x + W - 26, rowY, 0xFFFF5555);
        }
        if (view == View.DISCORD) {
            g.drawString(font, "Link zu eurem Sprachkanal:", x, y + 26, 0xFFAAAAAA);
        } else if (shown.isEmpty()) {
            g.drawString(font, view == View.CHATS ? "Noch keine Chats" : "Noch keine Kontakte",
                    x, y + offset + 6, 0xFFAAAAAA);
        }
        g.drawString(font, font.plainSubstrByWidth(note, W - 16), x, y + H - 40, 0xFFFFDD55);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
