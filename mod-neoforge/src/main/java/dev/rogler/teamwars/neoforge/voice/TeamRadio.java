package dev.rogler.teamwars.neoforge.voice;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rogler.teamwars.neoforge.teams.FtbPartyReader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

/** Game-state reads happen on the server thread. The voice thread only reads the published snapshot. */
public final class TeamRadio {
    public static final ModConfigSpec CONFIG;
    private static final ModConfigSpec.BooleanValue ENABLED;
    static {
        var builder = new ModConfigSpec.Builder();
        ENABLED = builder.comment("Allow players to opt in to FTB party radio using the Voice Chat whisper key.")
            .define("enabled", false);
        CONFIG = builder.build();
    }

    private record Roster(Map<UUID, UUID> teams, Map<UUID, List<UUID>> players) {}
    private static final Set<UUID> optedIn = ConcurrentHashMap.newKeySet();
    private static final FtbPartyReader ftb = new FtbPartyReader();
    private static final Semaphore audioSlots = new Semaphore(128);
    private static volatile MinecraftServer server;
    private static volatile boolean voiceReady;
    private static volatile Roster roster;
    private TeamRadio() {}

    public static void start(MinecraftServer running) {
        optedIn.clear();
        roster = null;
        server = running;
    }

    public static void stop() {
        server = null;
        roster = null;
        optedIn.clear();
    }

    public static void voiceReady(boolean ready) { voiceReady = ready; }
    public static void invalidate() { roster = null; }
    public static void logout(UUID player) { optedIn.remove(player); invalidate(); }
    public static boolean selected(UUID player) { return optedIn.contains(player); }

    public static void refresh(MinecraftServer running) {
        if (!voiceReady || optedIn.isEmpty() || !ENABLED.get()) {
            invalidate();
            return;
        }
        var teams = new HashMap<UUID, UUID>();
        var players = new HashMap<UUID, List<UUID>>();
        for (var player : running.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            UUID id = player.getUUID();
            var party = ftb.partyFor(id);
            if (party == null || !party.members().contains(id)) continue;
            teams.put(id, party.id());
            players.computeIfAbsent(party.id(), unused -> new ArrayList<>()).add(id);
        }
        players.replaceAll((id, members) -> List.copyOf(members));
        var updated = new Roster(Map.copyOf(teams), Map.copyOf(players));
        if (!updated.equals(roster)) roster = updated;
    }

    static void route(UUID sender, java.util.function.BiConsumer<UUID, List<UUID>> delivery) {
        var running = server;
        var captured = roster;
        if (running == null || captured == null || !audioSlots.tryAcquire()) return;
        UUID party = captured.teams().get(sender);
        if (party == null) {
            audioSlots.release();
            return;
        }
        long received = System.nanoTime();
        try {
            running.execute(() -> {
                try {
                    if (server == running && voiceReady && ENABLED.get() && selected(sender)
                        && captured == roster && System.nanoTime() - received <= 250_000_000L) {
                        delivery.accept(party, captured.players().get(party));
                    }
                } catch (RuntimeException failure) {
                    dev.rogler.teamwars.neoforge.RoglerTeamWarsMod.warn("Teamfunk-Übertragung fehlgeschlagen: " + failure);
                    invalidate();
                } finally {
                    audioSlots.release();
                }
            });
        } catch (RuntimeException rejected) {
            audioSlots.release();
        }
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("radio")
            .executes(ctx -> status(ctx.getSource()))
            .then(Commands.literal("on").executes(ctx -> select(ctx.getSource(), true)))
            .then(Commands.literal("off").executes(ctx -> select(ctx.getSource(), false)));
    }

    private static int status(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        UUID player = source.getPlayerOrException().getUUID();
        String status = selected(player) ? "aktiv. Flüstertaste sendet nur ans FTB-Team."
            : !ENABLED.get() ? "serverseitig deaktiviert."
            : !voiceReady ? "Simple Voice Chat ist nicht verfügbar." : "aus. Aktivieren mit /teamwars radio on.";
        source.sendSuccess(() -> Component.literal("Teamfunk " + status), false);
        return 1;
    }

    private static int select(CommandSourceStack source, boolean enabled)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        UUID id = player.getUUID();
        if (enabled) {
            var party = ftb.partyFor(id);
            if (!voiceReady || !ENABLED.get() || player.isSpectator()
                || party == null || !party.members().contains(id)) {
                source.sendFailure(Component.literal("Teamfunk erfordert Freigabe, Simple Voice Chat und ein FTB-Team."));
                return 0;
            }
            optedIn.add(id);
            refresh(source.getServer());
        } else optedIn.remove(id);
        return status(source);
    }
}
