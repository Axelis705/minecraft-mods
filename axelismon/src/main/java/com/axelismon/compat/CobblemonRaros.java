package com.axelismon.compat;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.DuenoPayload;
import com.axelismon.MapaIsla;
import com.axelismon.serie.Torres;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.pokemon.evolution.PreEvolution;
import com.cobblemon.mod.common.api.spawning.fishing.FishingSpawnCause;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.actor.PokemonBattleActor;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import kotlin.Unit;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Los Pokémon raros que aparecen salvajes tienen dueño: el jugador al que le salieron. Solo él puede pelear con ellos y capturarlos, así nadie se los
 * disputa. Se anuncia a todos en el chat, y hay un freno para que con muchos jugadores no salgan a cada rato.
 */
public final class CobblemonRaros {
    private CobblemonRaros() {
    }

    private static final String DE = "axelismon_de";
    private static final String NOMBRE = "axelismon_de_nombre";
    /** La primera forma de las familias por las que la gente se pelearía: los iniciales, Eevee y los que llegan a ser muy fuertes. */
    private static final Set<String> CODICIADOS = Set.of("bulbasaur", "charmander", "squirtle", "chikorita", "cyndaquil", "totodile", "treecko", "torchic", "mudkip", "turtwig", "chimchar",
            "piplup", "snivy", "tepig", "oshawott", "chespin", "fennekin", "froakie", "rowlet", "litten", "popplio", "grookey", "scorbunny", "sobble", "sprigatito", "fuecoco", "quaxly",
            "eevee", "dratini", "larvitar", "bagon", "beldum", "gible", "deino", "goomy", "jangmoo", "dreepy", "frigibax", "lapras", "munchlax", "riolu", "zorua", "porygon", "ditto",
            "aerodactyl", "larvesta", "rotom", "mimikyu", "pichu");

    private static final Map<UUID, Long> DE_CADA_QUIEN = new HashMap<>();
    private static long ultimo;
    private static long ultimoLegendario;

    public static void registrar() {
        // después de CobblemonNiveles (también LOWEST, pero registrado antes): aquí ya se sabe que sí va a salir
        CobblemonEvents.POKEMON_ENTITY_SPAWN.subscribe(Priority.LOWEST, e -> {
            if (!e.isCanceled() && Config.actual.rarosConDueno && Torres.es()) {
                Entity causa = e.getCause().getEntity();
                ServerPlayer p = causa instanceof ServerPlayer s ? s : e.getEntity().level() instanceof net.minecraft.server.level.ServerLevel w
                        && w.getNearestPlayer(e.getSpawnablePosition().getPosition().getX(), e.getSpawnablePosition().getPosition().getY(), e.getSpawnablePosition().getPosition().getZ(), 96, false) instanceof ServerPlayer s ? s : null;
                if (!aparece(e.getEntity(), p, e.getCause() instanceof FishingSpawnCause)) {
                    e.cancel();
                }
            }
        });
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.HIGHEST, e -> {
            if (e.getPokeBall().getOwner() instanceof ServerPlayer p && ajeno(e.getPokemon().getPokemon(), p.getUUID())) {
                e.cancel();
                avisar(p, e.getPokemon().getPokemon());
            }
        });
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Priority.HIGHEST, e -> {
            for (BattleActor a : e.getBattle().getActors()) {
                if (!(a instanceof PokemonBattleActor s)) {
                    continue;
                }
                Pokemon q = s.getPokemon().getOriginalPokemon();
                for (BattleActor b : e.getBattle().getActors()) {
                    if (b instanceof PlayerBattleActor j && j.getEntity() != null && ajeno(q, j.getEntity().getUUID())) {
                        e.cancel();
                        avisar(j.getEntity(), q);
                        return;
                    }
                }
            }
        });
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, e -> {
            if (!dueno(e.getPokemon()).isEmpty()) {
                String que = que(e.getPokemon());
                soltar(e.getPokemon());
                e.getPlayer().server.getPlayerList().broadcastSystemMessage(Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(e.getPlayer().getGameProfile().getName()).withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(" capturó a su ").withStyle(ChatFormatting.GRAY)).append(nombre(e.getPokemon(), que)).append(Component.literal(".").withStyle(ChatFormatting.GRAY)), false);
            }
        });
        // que tampoco se lo maten a golpes, ni ellos ni sus Pokémon
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((v, s, n) -> {
            if (!(v instanceof PokemonEntity q) || dueno(q.getPokemon()).isEmpty()) {
                return true;
            }
            Entity por = s.getEntity();
            UUID quien = por instanceof ServerPlayer p ? p.getUUID() : por instanceof PokemonEntity o ? o.getPokemon().getOwnerUUID() : null;
            return quien == null || !ajeno(q.getPokemon(), quien);
        });
        EntityTrackingEvents.START_TRACKING.register((e, p) -> {
            if (e instanceof PokemonEntity q && !dueno(q.getPokemon()).isEmpty() && ServerPlayNetworking.canSend(p, DuenoPayload.TYPE)) {
                ServerPlayNetworking.send(p, new DuenoPayload(q.getId(), q.getPokemon().getPersistentData().getString(NOMBRE), !ajeno(q.getPokemon(), p.getUUID())));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> DE_CADA_QUIEN.values().removeIf(t -> System.currentTimeMillis() - t > 86_400_000L));
    }

    // ------------------------------------------------------------------ de quién es

    public static String dueno(Pokemon p) {
        CompoundTag t = p.getPersistentData();
        return p.isWild() && t.contains(DE) ? t.getString(DE) : "";
    }

    public static boolean ajeno(Pokemon p, UUID quien) {
        String d = dueno(p);
        return !d.isEmpty() && !d.equals(quien.toString());
    }

    private static void soltar(Pokemon p) {
        p.getPersistentData().remove(DE);
        p.getPersistentData().remove(NOMBRE);
    }

    private static void avisar(ServerPlayer p, Pokemon q) {
        Aviso.no(p, "raro", "No es tuyo", "Le salió a " + q.getPersistentData().getString(NOMBRE) + ": solo esa persona puede capturarlo");
    }

    // ------------------------------------------------------------------ cuando aparece

    /** Qué tiene de raro: "legendario", "variocolor", "alfa", "raro" o null si es de los normales. */
    public static String que(Pokemon p) {
        if (p.isLegendary() || CobblemonNuevos.especial(p.getSpecies())) {
            return "legendario";
        }
        if (p.getShiny()) {
            return "variocolor";
        }
        if (p.isAlpha()) {
            return "alfa";
        }
        Species s = p.getSpecies();
        for (int i = 0; i < 4; i++) {
            if (CODICIADOS.contains(s.getResourceIdentifier().getPath())) {
                return "raro";
            }
            PreEvolution a = s.getPreEvolution();
            if (a == null) {
                break;
            }
            s = a.getSpecies();
        }
        return null;
    }

    /** false = todavía no toca otro raro, que no salga. */
    public static boolean aparece(PokemonEntity e, ServerPlayer p, boolean pescado) {
        Pokemon q = e.getPokemon();
        String que = que(q);
        if (que == null || p == null) {
            return true;
        }
        Config c = Config.actual;
        long ya = System.currentTimeMillis();
        // lo que se pesca y los variocolor no esperan: son cosa de suerte y de paciencia
        if (!pescado && !que.equals("variocolor")) {
            if (ya - DE_CADA_QUIEN.getOrDefault(p.getUUID(), 0L) < c.rarosCadaJugador * 60_000 || ya - ultimo < c.rarosCadaServidor * 60_000
                    || que.equals("legendario") && ya - ultimoLegendario < c.legendariosCada * 60_000) {
                return false;
            }
            DE_CADA_QUIEN.put(p.getUUID(), ya);
            ultimo = ya;
            if (que.equals("legendario")) {
                ultimoLegendario = ya;
            }
        }
        String nombre = p.getGameProfile().getName();
        q.getPersistentData().putString(DE, p.getStringUUID());
        q.getPersistentData().putString(NOMBRE, nombre);
        int zona = MapaIsla.zona(e.getBlockX(), e.getBlockZ());
        p.server.getPlayerList().broadcastSystemMessage(Component.literal("✦ ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("A ").withStyle(ChatFormatting.GRAY)).append(Component.literal(nombre).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" le salió un ").withStyle(ChatFormatting.GRAY)).append(nombre(q, que))
                .append(Component.literal(zona > 0 ? " cerca de " + MapaIsla.NOMBRE[zona] + ". Solo " : ". Solo ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(nombre).withStyle(ChatFormatting.WHITE)).append(Component.literal(" puede capturarlo.").withStyle(ChatFormatting.GRAY)), false);
        Axelismon.LOG.info("[Axelismon] Raro para {}: {} ({}) en {}", nombre, q.getSpecies().getName(), que, e.blockPosition());
        Aviso.mandar(p, "raro", Aviso.Icono.ESTRELLA, Aviso.ORO, "¡Algo raro anda cerca!", "Está a " + (int) Math.sqrt(p.distanceToSqr(e)) + " bloques, hacia el " + rumbo(e.getX() - p.getX(), e.getZ() - p.getZ()), "medalla");
        return true;
    }

    private static String rumbo(double x, double z) {
        String[] r = {"este", "sureste", "sur", "suroeste", "oeste", "noroeste", "norte", "noreste"};
        return r[Math.floorMod((int) Math.round(Math.atan2(z, x) / (Math.PI / 4)), 8)];
    }

    /** "Minun alfa", con su color. */
    private static MutableComponent nombre(Pokemon p, String que) {
        ChatFormatting c = que == null ? ChatFormatting.WHITE : switch (que) {
            case "legendario" -> ChatFormatting.LIGHT_PURPLE;
            case "variocolor" -> ChatFormatting.AQUA;
            case "alfa" -> ChatFormatting.RED;
            default -> ChatFormatting.YELLOW;
        };
        MutableComponent n = p.getSpecies().getTranslatedName().copy();
        return (que == null || que.equals("raro") ? n : n.append(" " + que)).withStyle(c);
    }

    /** Para las pruebas. */
    public static void olvidar() {
        DE_CADA_QUIEN.clear();
        ultimo = ultimoLegendario = 0;
    }
}
