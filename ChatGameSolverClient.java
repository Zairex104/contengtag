package dev.chatgamesolver;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.*;
import java.util.concurrent.*;

public class ChatGameSolverClient implements ClientModInitializer {
    private static final ScheduledExecutorService SCHED = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "chatgamesolver");
        t.setDaemon(true);
        return t;
    });

    private Config cfg;
    private Solver solver;
    private final Deque<String> history = new ArrayDeque<>();
    private Session pending;
    private long cooldownUntil;

    private static class Session {
        final List<String> before;
        final String trigger;
        final List<String> after = new ArrayList<>();
        final long start = System.currentTimeMillis();
        boolean aiAsked;
        Session(List<String> before, String trigger) { this.before = before; this.trigger = trigger; }
        List<String> lines() {
            List<String> l = new ArrayList<>(before);
            l.add(trigger);
            l.addAll(after);
            return l;
        }
    }

    @Override
    public void onInitializeClient() {
        cfg = Config.load();
        solver = new Solver();

        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) onLine(msg.getString()); });
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, ts) -> onLine(msg.getString()));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommandManager.literal("cgs")
                .then(ClientCommandManager.literal("on").executes(c -> {
                    cfg.enabled = true; cfg.save();
                    c.getSource().sendFeedback(Text.literal("[CGS] açık")); return 1; }))
                .then(ClientCommandManager.literal("off").executes(c -> {
                    cfg.enabled = false; cfg.save();
                    c.getSource().sendFeedback(Text.literal("[CGS] kapalı")); return 1; }))
                .then(ClientCommandManager.literal("reload").executes(c -> {
                    cfg = Config.load(); solver.loadWords();
                    c.getSource().sendFeedback(Text.literal("[CGS] ayarlar yenilendi")); return 1; }))
                .then(ClientCommandManager.literal("ekle")
                    .then(ClientCommandManager.argument("anahtar", StringArgumentType.string())
                        .then(ClientCommandManager.argument("cevap", StringArgumentType.greedyString())
                            .executes(c -> {
                                cfg.qa.put(StringArgumentType.getString(c, "anahtar"),
                                           StringArgumentType.getString(c, "cevap"));
                                cfg.save();
                                c.getSource().sendFeedback(Text.literal("[CGS] eklendi")); return 1; }))))));
    }

    private synchronized void onLine(String raw) {
        if (cfg == null || !cfg.enabled) return;
        String line = raw.replaceAll("§.", "").trim();
        if (line.isEmpty()) return;
        long now = System.currentTimeMillis();

        if (pending != null && now - pending.start > cfg.sessionTimeoutMs) pending = null;

        if (now >= cooldownUntil) {
            if (pending != null) {
                pending.after.add(line);
                resolve(pending);
            } else if (isTrigger(line)) {
                int from = Math.max(0, history.size() - cfg.linesBefore);
                List<String> before = new ArrayList<>(new ArrayList<>(history).subList(from, history.size()));
                pending = new Session(before, line);
                resolve(pending);
            }
        }

        history.addLast(line);
        while (history.size() > 60) history.removeFirst();
    }

    private boolean isTrigger(String line) {
        String l = line.toLowerCase(Locale.forLanguageTag("tr"));
        for (String t : cfg.triggers) if (l.contains(t.toLowerCase(Locale.forLanguageTag("tr")))) return true;
        return false;
    }

    private void resolve(Session s) {
        List<String> lines = s.lines();
        Optional<String> local = solver.solveLocal(lines, cfg);
        if (local.isPresent()) { answer(local.get()); return; }

        if (!cfg.anthropicApiKey.isBlank()) {
            boolean last = s.after.size() >= cfg.linesAfter;
            if ((!s.aiAsked && s.after.size() >= 1) || last) {
                s.aiAsked = true;
                AiClient.ask(cfg, String.join("\n", lines)).thenAccept(r -> {
                    synchronized (this) {
                        if (pending == s && r.isPresent()) answer(r.get());
                    }
                });
            }
        }
        if (s.after.size() >= cfg.linesAfter) pending = null;
    }

    private void answer(String text) {
        pending = null;
        cooldownUntil = System.currentTimeMillis() + 4000;
        SCHED.schedule(() -> MinecraftClient.getInstance().execute(() -> {
            var h = MinecraftClient.getInstance().getNetworkHandler();
            if (h != null) h.sendChatMessage(text);
        }), cfg.delayMs, TimeUnit.MILLISECONDS);
    }
}
