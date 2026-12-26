package com.endupdate.dragon;

import com.axeliscore.combat.Combate;
import com.axeliscore.data.Config;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Quien cae contra el dragón mira el resto de la pelea como espectador (se prende con {@code /end_update espectador activar}).
 * <p>
 * Para no estorbarle a los mods de cuerpos, lápidas o tumbas, aquí no se toca la muerte: el jugador muere y reaparece como siempre (sus
 * cosas caen, van a su cuerpo o a su lápida, lo que toque). Hasta que ya reapareció, y unos ticks después para que los demás mods acaben lo
 * suyo, pasa a mirar. Si algún mod ya lo puso en otro modo, no se le hace nada. Al acabar la pelea regresa a su modo de antes: si ganaron,
 * en la arena (ahí están su cuerpo y sus cosas); si no, donde había reaparecido.
 */
public final class Espectador {
    private static final String CLAVE = "mira_pelea", OPCION = "espectador_al_caer";
    /** Ticks que se les dan a los demás mods después de reaparecer, y cuánto se tarda en regresar después de ganar. */
    private static final int ESPERA = 5, REGRESA = 100;

    private record Turno(UUID quien, int cuando) {
    }

    private static final List<Turno> TURNOS = new ArrayList<>();
    /** En qué tick murió el dragón la última vez (en este arranque del servidor). */
    private static int gano = Integer.MIN_VALUE;

    private Espectador() {
    }

    public static boolean activo() {
        return Config.of(EndUpdate.MODID).bool(OPCION, false, "Quien muere contra el dragón mira el resto de la pelea como espectador (/end_update espectador activar)");
    }

    public static void activar(boolean si) {
        activo();
        Config.of(EndUpdate.MODID).set(OPCION, si);
    }

    public static void registrar() {
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent.BUS.addListener(e -> renacio(e.getEntity(), e.isEndConquered()));
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) -> renacio(e.getEntity(), e.isEndConquered()));
        //#endif
    }

    private static void renacio(net.minecraft.world.entity.player.Player q, boolean salioDelEnd) {
        if (salioDelEnd || !(q instanceof ServerPlayer p) || !activo() || !EndUpdate.dragonNuevo()) {
            return;
        }
        var donde = p.getLastDeathLocation();
        if (donde.isEmpty() || donde.get().dimension() != Level.END || Math.hypot(donde.get().pos().getX(), donde.get().pos().getZ()) > 260) {
            return;
        }
        TURNOS.add(new Turno(p.getUUID(), Plat.server(p).getTickCount() + ESPERA));
    }

    /** ¿Sigue la pelea? (también mientras el dragón está cayendo) */
    private static boolean enCurso(ServerLevel fin) {
        return !fin.getEntities(EndUpdate.GUARDIAN.get(), g -> !g.isRemoved()).isEmpty();
    }

    /** Empieza otra pelea: lo de la anterior ya no cuenta. */
    static void empieza() {
        gano = Integer.MIN_VALUE;
    }

    static void ganaron(ServerLevel l) {
        gano = l.getServer().getTickCount();
    }

    public static void tick(MinecraftServer s) {
        ServerLevel fin = s.getLevel(Level.END);
        if (fin == null) {
            return;
        }
        int t = s.getTickCount();
        if (gano > t) {
            gano = Integer.MIN_VALUE;           // otro mundo
            TURNOS.clear();
        }
        TURNOS.removeIf(x -> {
            if (x.cuando > t && x.cuando < t + 200) {
                return false;
            }
            ServerPlayer p = s.getPlayerList().getPlayer(x.quien);
            if (p != null && x.cuando >= t - 40) {
                mirar(fin, p);
            }
            return true;
        });
        if (t % 10 != 0) {
            return;
        }
        for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers())) {
            CompoundTag d = Nbt.c(PlayerStore.of(p, EndUpdate.MODID), CLAVE);
            if (d.isEmpty()) {
                continue;
            }
            if (!p.isSpectator()) {
                olvidar(p);                     // otro mod (o un operador) ya decidió qué hacer con él
            } else if (enCurso(fin)) {
                if (p.level() != fin || Math.hypot(p.getX(), p.getZ()) > 230 || p.getY() < -40) {
                    asiento(fin, p);
                }
            } else if (gano == Integer.MIN_VALUE || t - gano > 1200 || p.level() != fin) {
                regresar(p, false);
            } else if (t - gano >= REGRESA) {
                regresar(p, true);
            }
        }
    }

    /** Ya reapareció: pasa a mirar, si todavía hay quien siga peleando. */
    private static void mirar(ServerLevel fin, ServerPlayer p) {
        GameType modo = p.gameMode.getGameModeForPlayer();
        if (!p.isAlive() || p.level() == fin || modo != GameType.SURVIVAL && modo != GameType.ADVENTURE || !enCurso(fin) || Pelea.vivo(fin) == null || Reglas.vivos(fin) == 0) {
            return;
        }
        CompoundTag d = new CompoundTag();
        d.putInt("modo", modo.getId());
        d.putString("mundo", p.level().dimension().
                //#if MC >= 26.1
                //$$ identifier()
                //#else
                location()
                //#endif
                .toString());
        d.putDouble("x", p.getX());
        d.putDouble("y", p.getY());
        d.putDouble("z", p.getZ());
        d.putFloat("giro", p.getYRot());
        PlayerStore.of(p, EndUpdate.MODID).put(CLAVE, d);
        PlayerStore.save(p, EndUpdate.MODID);
        p.setGameMode(GameType.SPECTATOR);
        asiento(fin, p);
        Fx.titleAxelis(p, Component.translatable("end_update.mira"), Component.translatable("end_update.mira.abajo"), 0xC79BFF);
        Plat.msg(p, Component.translatable("end_update.mira.salir", Component.literal("/end_update salir").withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY), false);
        EndUpdate.LOGGER.info("END_UPDATE {} mira la pelea como espectador", p.getName().getString());
    }

    private static Vec3 piso(ServerLevel l, double x, double z) {
        int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING, net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
        return new Vec3(x, h < 40 ? 64 : h, z);
    }

    /** Un buen lugar para mirar: adentro del círculo de torres, un poco alto y viendo al centro. */
    private static void asiento(ServerLevel fin, ServerPlayer p) {
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        Vec3 c = piso(fin, 12, 0), q = new Vec3(Math.cos(a) * 28, c.y + 12, Math.sin(a) * 28);
        p.setCamera(null);
        Ver.llevar(p, fin, q.x, q.y, q.z, Combate.giro(q, new Vec3(0, c.y, 0)), 18);
    }

    private static void olvidar(ServerPlayer p) {
        PlayerStore.of(p, EndUpdate.MODID).remove(CLAVE);
        PlayerStore.save(p, EndUpdate.MODID);
    }

    /** Vuelve a la vida. {@code arena}: junto al portal del centro, donde quedó su cuerpo; si no, donde había reaparecido. */
    private static void regresar(ServerPlayer p, boolean arena) {
        CompoundTag d = Nbt.c(PlayerStore.of(p, EndUpdate.MODID), CLAVE).copy();
        MinecraftServer s = Plat.server(p);
        olvidar(p);
        p.setCamera(null);
        ServerLevel l = s.getLevel(Level.END);
        if (arena && l != null) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            Vec3 q = piso(l, Math.cos(a) * 13, Math.sin(a) * 13);
            Ver.llevar(p, l, q.x, q.y + 0.1, q.z, Combate.giro(q, new Vec3(0, q.y, 0)), 0);
        } else {
            l = s.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Ids.parse(Nbt.s(d, "mundo"))));
            l = l == null ? s.overworld() : l;
            Ver.llevar(p, l, Nbt.d(d, "x"), Nbt.d(d, "y"), Nbt.d(d, "z"), Nbt.f(d, "giro"), 0);
        }
        p.setGameMode(GameType.byId(Nbt.i(d, "modo")));
        p.fallDistance = 0;
        Fx.titleAxelis(p, Component.translatable("end_update.mira.regresa"), Component.translatable(arena ? "end_update.mira.regresa.arena" : "end_update.mira.regresa.casa"), 0x7CF0A8);
        EndUpdate.LOGGER.info("END_UPDATE {} regresa a la vida ({})", p.getName().getString(), arena ? "arena" : "casa");
    }

    /** {@code /end_update salir}: ya no quiere seguir mirando. */
    public static boolean salir(ServerPlayer p) {
        if (!p.isSpectator() || Nbt.c(PlayerStore.of(p, EndUpdate.MODID), CLAVE).isEmpty()) {
            return false;
        }
        regresar(p, false);
        return true;
    }
}
