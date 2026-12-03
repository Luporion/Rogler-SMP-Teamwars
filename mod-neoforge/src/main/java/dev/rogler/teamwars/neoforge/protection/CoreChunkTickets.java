package dev.rogler.teamwars.neoforge.protection;

import dev.rogler.teamwars.core.ChunkKey;
import dev.rogler.teamwars.core.ChunkLoadingBudget;
import dev.rogler.teamwars.core.base.BaseCoreLedger;
import dev.rogler.teamwars.neoforge.RoglerTeamWarsMod;
import dev.rogler.teamwars.neoforge.base.BaseCoreRegistries;
import dev.rogler.teamwars.neoforge.base.BaseCoreSavedData;
import dev.rogler.teamwars.neoforge.teams.FtbPartyReader;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Core-owned ticking NeoForge tickets. FTB Claims authorize positions, and FTB keeps its own tickets. */
public final class CoreChunkTickets {
    public static final ModConfigSpec CONFIG;
    private static final ModConfigSpec.IntValue LIMIT;
    private static final ModConfigSpec.BooleanValue OFFLINE;
    public static final int SERVER_LIMIT = 64;
    static {
        var builder = new ModConfigSpec.Builder();
        LIMIT = builder.comment("Ticking Core tickets per FTB party. Zero disables Core chunkloading.")
            .defineInRange("chunksPerTeam", 0, 0, 9);
        OFFLINE = builder.comment("Maintain Core tickets when the owning team has no online members.")
            .define("allowOffline", false);
        CONFIG = builder.build();
    }
    private static final TicketController CONTROLLER = new TicketController(
        ResourceLocation.fromNamespaceAndPath(RoglerTeamWarsMod.MOD_ID, "base_core"),
        (level, tickets) -> {
            // Derive tickets again from the current Core ledger and FTB claims after every restart.
            tickets.getEntityTickets().keySet().forEach(tickets::removeAllTickets);
            tickets.getBlockTickets().keySet().forEach(tickets::removeAllTickets);
        });
    private record Ticket(UUID team, UUID token, ChunkPos chunk) {}
    private record Identity(UUID team, UUID token, BlockPos center) {}
    private static final Set<Ticket> active = new HashSet<>();
    private static final Set<Identity> rejected = new HashSet<>();
    private static final FtbPartyReader ftb = new FtbPartyReader();
    private static boolean warned;
    private CoreChunkTickets() {}

    public static void register(RegisterTicketControllersEvent event) { event.register(CONTROLLER); }

    public static String summary(UUID team) {
        long count = active.stream().filter(ticket -> team.equals(ticket.team())).count();
        return count + " / " + LIMIT.get() + " | Offline: " + (OFFLINE.get() ? "an" : "aus")
            + " | Serverlimit: " + SERVER_LIMIT;
    }

    public static boolean ownsTicket(UUID team, int x, int z) {
        var chunk = new ChunkPos(x,z);
        return active.stream().anyMatch(ticket -> team.equals(ticket.team()) && chunk.equals(ticket.chunk()));
    }

    public static void stop(MinecraftServer server) {
        for (var ticket : List.copyOf(active)) remove(server.overworld(), ticket);
        rejected.clear();
        warned = false;
    }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int limit = LIMIT.get();
        var desired = limit == 0 ? Set.<Ticket>of() : desired(server, level, limit);
        for (var ticket : List.copyOf(active)) {
            if (!desired.contains(ticket)) remove(level, ticket);
        }
        if (active.size() >= SERVER_LIMIT) return;
        // NeoForge can synchronously bring in the requested chunk. Admit one addition per pass.
        for (var ticket : desired) {
            if (active.contains(ticket)) continue;
            try {
                CONTROLLER.forceChunk(level, ticket.team(), ticket.chunk().x, ticket.chunk().z, true, true);
                active.add(ticket);
            } catch (RuntimeException failure) {
                // Undo a partially installed saved ticket and retry on the next pass.
                CONTROLLER.forceChunk(level, ticket.team(), ticket.chunk().x, ticket.chunk().z, false, true);
                warn(failure);
            }
            break;
        }
    }

    private static Set<Ticket> desired(MinecraftServer server, ServerLevel level, int limit) {
        var config = RoglerTeamWarsMod.baseConfig();
        var entries = BaseCoreSavedData.get(server,config.zone(server),config.carrySeconds()).ledger().all();
        var result = new LinkedHashSet<Ticket>();
        var missing = new HashSet<Identity>();
        Set<UUID> online = OFFLINE.get() ? Set.of() : onlineTeams(server);
        int radius = Math.min(3, RoglerTeamWarsMod.protectionConfig().claimRadiusChunks());
        for (var entry : entries.stream().sorted(Comparator.comparing(BaseCoreLedger.Entry::teamId)).toList()) {
            if (result.size() >= SERVER_LIMIT) break;
            if (entry.mode() != BaseCoreLedger.Mode.PLACED || entry.location() == null
                || !entry.location().dimension().equals("minecraft:overworld")) continue;
            UUID team = entry.teamId();
            if (!OFFLINE.get() && !online.contains(team)) continue;
            var center = new BlockPos(entry.location().x(),entry.location().y(),entry.location().z());
            if (!level.isInWorldBounds(center)) continue;
            var identity = new Identity(team, entry.token(), center);
            var origin = new ChunkPos(center);
            var resident = level.getChunkSource().getChunkNow(origin.x,origin.z);
            if ((resident != null && !resident.getBlockState(center).is(BaseCoreRegistries.CORE_BLOCK.get()))
                || (resident == null && rejected.contains(identity))) {
                missing.add(identity);
                continue;
            }
            var candidates = resident == null ? List.of(origin) : candidates(origin,radius);
            try {
                var owners = FtbClaimBridge.ownedChunks(level, team, candidates);
                if (!owners.contains(origin)) continue;
                var budget = new ChunkLoadingBudget(0, Math.min(limit, SERVER_LIMIT-result.size()));
                for (ChunkPos candidate : candidates) {
                    if (owners.contains(candidate)
                        && budget.addCore(new ChunkKey("minecraft:overworld",candidate.x,candidate.z))) {
                        result.add(new Ticket(team,entry.token(),candidate));
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException failure) {
                warn(failure);
                return Set.of();
            }
        }
        rejected.clear();
        rejected.addAll(missing);
        return result;
    }

    private static List<ChunkPos> candidates(ChunkPos center, int radius) {
        var result = new ArrayList<ChunkPos>();
        for (int ring=0; ring<=radius; ring++) {
            for (int x=-ring; x<=ring; x++) {
                for (int z=-ring; z<=ring; z++) {
                    if (Math.max(Math.abs(x),Math.abs(z))==ring)
                        result.add(new ChunkPos(center.x+x,center.z+z));
                }
            }
        }
        return result;
    }

    private static Set<UUID> onlineTeams(MinecraftServer server) {
        var online = new HashSet<UUID>();
        for (var player : server.getPlayerList().getPlayers()) {
            var party = ftb.partyFor(player.getUUID());
            if (party != null && party.members().contains(player.getUUID())) online.add(party.id());
        }
        return online;
    }

    private static void remove(ServerLevel level, Ticket ticket) {
        CONTROLLER.forceChunk(level, ticket.team(), ticket.chunk().x, ticket.chunk().z, false, true);
        active.remove(ticket);
    }

    private static void warn(Exception failure) {
        if (warned) return;
        warned = true;
        RoglerTeamWarsMod.warn("Core chunk tickets: " + failure);
    }
}
