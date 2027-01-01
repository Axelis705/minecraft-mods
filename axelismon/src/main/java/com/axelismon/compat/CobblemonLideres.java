package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.axelismon.serie.Entrenador;
import com.axelismon.serie.Lideres;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartError;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.ErroredBattleStart;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.entity.npc.NPCPlayerModelType;
import com.cobblemon.mod.common.entity.npc.NPCPlayerTexture;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Los líderes como NPC de Cobblemon: su cuerpo con skin de jugador, sus animaciones y sus batallas. Solo se carga si Cobblemon está instalado. */
public final class CobblemonLideres {
    private CobblemonLideres() {
    }

    private record Reto(UUID jugador, String id) {
    }

    /** Batallas que empezaron hablando con un líder (las únicas que cuentan). */
    private static final Map<UUID, Reto> RETOS = new HashMap<>();

    /** Se prende solo mientras empieza una pelea acordada en la plática. */
    private static boolean acordada;

    public static void registrar() {
        // nadie pelea con un líder sin pasar por su plática (que es la que revisa el orden y el día), venga de donde venga el reto
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Priority.HIGHEST, e -> {
            if (acordada) {
                return;
            }
            for (BattleActor a : e.getBattle().getActors()) {
                if (a instanceof com.cobblemon.mod.common.entity.npc.NPCBattleActor n && Lideres.de(n.getNpc()) != null) {
                    e.cancel();
                    for (UUID u : e.getBattle().getPlayerUUIDs()) {
                        ServerPlayer p = Axelismon.servidor() == null ? null : Axelismon.servidor().getPlayerList().getPlayer(u);
                        Axelismon.LOG.info("[Axelismon] {} retó a {} sin hablar con él: no cuenta", p == null ? u : p.getGameProfile().getName(), Lideres.de(n.getNpc()).nombre);
                        if (p != null) {
                            p.server.execute(() -> Lideres.hablar(p, n.getNpc(), Lideres.de(n.getNpc())));
                        }
                    }
                    return;
                }
            }
        });
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, e -> {
            Reto r = RETOS.remove(e.getBattle().getBattleId());
            if (r == null) {
                return;
            }
            boolean gano = false;
            for (BattleActor a : e.getWinners()) {
                for (UUID u : a.getPlayerUUIDs()) {
                    gano |= u.equals(r.jugador);
                }
            }
            avisar(r, gano);
        });
        CobblemonEvents.BATTLE_FLED.subscribe(Priority.NORMAL, e -> {
            Reto r = RETOS.remove(e.getBattle().getBattleId());
            if (r != null) {
                avisar(r, false);
            }
        });
    }

    private static void avisar(Reto r, boolean gano) {
        ServerPlayer p = Axelismon.servidor() == null ? null : Axelismon.servidor().getPlayerList().getPlayer(r.jugador);
        if (p != null) {
            Lideres.termino(p, r.id, gano);
        }
    }

    public static Entity crear(ServerLevel w, Entrenador t, double x, double y, double z, float giro) {
        NPCClass c = NPCClasses.getByIdentifier(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, t.id));
        if (c == null) {
            Axelismon.LOG.warn("[Axelismon] Cobblemon no conoce al entrenador {}", t.id);
            return null;
        }
        NPCEntity n = new NPCEntity(w);
        n.moveTo(x, y, z, giro, 0);
        n.setYHeadRot(giro);
        n.setYBodyRot(giro);
        n.setNpc(c);
        n.initialize(1);
        n.getAppliedAspects().add(t.delgado ? "model-slim" : "model-default");
        n.getEntityData().set(NPCEntity.Companion.getNPC_PLAYER_TEXTURE(), new NPCPlayerTexture(t.skin(), t.delgado ? NPCPlayerModelType.SLIM : NPCPlayerModelType.DEFAULT));
        n.updateAspects();
        n.setCustomName(Component.literal(t.nombre).withColor(t.color()));
        n.setPersistenceRequired();
        return n;
    }

    public static boolean peleando(Entity e) {
        return e instanceof NPCEntity n && n.isInBattle();
    }

    public static boolean enBatalla(ServerPlayer p) {
        return BattleRegistry.getBattleByParticipatingPlayer(p) != null;
    }

    /** Cuántos Pokémon puede usar; −1 si no trae ninguno. */
    public static int vivos(ServerPlayer p) {
        int hay = 0;
        int vivos = 0;
        for (Pokemon k : Cobblemon.INSTANCE.getStorage().getParty(p)) {
            hay++;
            vivos += k.isFainted() ? 0 : 1;
        }
        return hay == 0 ? -1 : vivos;
    }

    /** Le da un Pokémon ("eevee level=5"); si su equipo está lleno, se va a su PC. */
    public static boolean regalar(ServerPlayer p, String cual, int tope) {
        Pokemon k = com.cobblemon.mod.common.api.pokemon.PokemonProperties.Companion.parse(cual).create(p);
        if (k.getLevel() > tope) {
            k.setLevel(tope);
        }
        return Cobblemon.INSTANCE.getStorage().getParty(p).add(k);
    }

    /** Empieza la batalla; si no se puede, devuelve por qué. */
    public static String retar(ServerPlayer p, Entity e, Entrenador t) {
        if (!(e instanceof NPCEntity n)) {
            return "No está listo";
        }
        // sin equipo fijo: así cada batalla usa uno nuevo y pueden pelear varios jugadores a la vez
        n.setParty(null);
        UUID primero = null;
        for (Pokemon k : Cobblemon.INSTANCE.getStorage().getParty(p)) {
            if (!k.isFainted()) {
                primero = k.getUuid();
                break;
            }
        }
        BattleStartResult r;
        acordada = true;
        try {
            r = BattleBuilder.INSTANCE.pvn(p, n, primero, BattleFormat.Companion.getGEN_9_SINGLES(), false, false);
        } finally {
            acordada = false;
        }
        Axelismon.LOG.info("[Axelismon] {} reta a {}: {}", p.getGameProfile().getName(), t.nombre, r instanceof SuccessfulBattleStart ? "empieza" : "no se pudo");
        if (r instanceof SuccessfulBattleStart b) {
            PokemonBattle x = b.getBattle();
            RETOS.put(x.getBattleId(), new Reto(p.getUUID(), t.id));
            RETOS.keySet().removeIf(id -> BattleRegistry.getBattle(id) == null && !id.equals(x.getBattleId()));
            return null;
        }
        if (r instanceof ErroredBattleStart b) {
            for (BattleStartError q : b.getErrors()) {
                return q.getMessageFor(p).getString();
            }
        }
        return "La batalla no pudo empezar";
    }
}
