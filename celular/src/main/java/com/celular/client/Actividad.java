package com.celular.client;

import com.celular.Celular;
import com.celular.fit.Diario;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Lo que mide la app de Actividad mientras juegas (aunque el celular esté guardado). Las distancias, bloques, monstruos, saltos y
 * peces salen de las estadísticas de Minecraft: cada rato se le piden al servidor (como hace la pantalla de Estadísticas) y se suma
 * lo que cambió. Los minutos activos los cuenta el celular: los ticks en que caminas, nadas, vuelas o pegas/minas.
 */
public final class Actividad {
    private Actividad() {
    }

    private static Diario diario;
    private static long lastReq, lastRead, lastSave, lastFlush, lastGt = Long.MIN_VALUE;
    private static int activos;
    /** La app de Actividad está abierta (entonces se piden las estadísticas más seguido). */
    static boolean abierta;

    static Path archivo() {
        return FMLPaths.GAMEDIR.get().resolve("celular").resolve("actividad.properties");
    }

    public static Diario diario() {
        if (diario == null) {
            diario = Diario.cargar(archivo());
            // al cerrar el juego de golpe también se guarda lo de hoy
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (diario.cambio()) {
                    guardar();
                }
            }, "Celular-Actividad-Guardar"));
        }
        return diario;
    }

    /** Se salió del mundo o se entró a otro: se guarda y las estadísticas vuelven a tomar referencia. */
    static void reset() {
        if (diario != null) {
            flush();
            guardar();
            diario.nuevaPartida();
        }
        lastGt = Long.MIN_VALUE;
        activos = 0;
    }

    /** Cada cuadro (lo llama el HUD o el reloj de respaldo). */
    static void frame(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.getConnection() == null) {
            return;
        }
        Prefs.load();
        Diario d = diario();
        long now = System.currentTimeMillis();
        // minutos activos: una vez por tick del juego
        long gt = mc.level.getGameTime();
        if (gt != lastGt) {
            long dt = lastGt == Long.MIN_VALUE ? 0 : Math.max(0, Math.min(5, gt - lastGt));
            lastGt = gt;
            double dx = p.getX() - p.xo, dy = p.getY() - p.yo, dz = p.getZ() - p.zo;
            boolean mueve = !p.isPassenger() && dx * dx + dz * dz + dy * dy * 0.5 > 0.0016;
            if (mueve || mc.options.keyAttack.isDown()) {
                activos += (int) dt;
            }
        }
        if (now - lastFlush > 10_000) {
            lastFlush = now;
            flush();
        }
        // pedir las estadísticas (la respuesta llega sola y actualiza las del jugador)
        if (now - lastReq > (abierta ? 3000 : 15_000)) {
            lastReq = now;
            mc.getConnection().send(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS));
        }
        if (now - lastRead > (abierta ? 500 : 2000)) {
            lastRead = now;
            leer(p.getStats(), d);
        }
        if (d.cambio() && now - lastSave > 60_000) {
            lastSave = now;
            guardar();
        }
    }

    private static void leer(StatsCounter st, Diario d) {
        // hasta que no llega la primera respuesta todo está en cero (el tiempo de juego nunca es cero después)
        if (st.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) <= 0) {
            return;
        }
        long[] t = new long[Diario.STATS];
        t[Diario.CORRE] = c(st, Stats.SPRINT_ONE_CM);
        t[Diario.PIE] = c(st, Stats.WALK_ONE_CM) + t[Diario.CORRE] + c(st, Stats.CROUCH_ONE_CM) + c(st, Stats.WALK_ON_WATER_ONE_CM)
                + c(st, Stats.WALK_UNDER_WATER_ONE_CM);
        t[Diario.NADA] = c(st, Stats.SWIM_ONE_CM);
        t[Diario.ESCALA] = c(st, Stats.CLIMB_ONE_CM);
        t[Diario.VUELA] = c(st, Stats.AVIATE_ONE_CM);
        t[Diario.MONTA] = c(st, Stats.HORSE_ONE_CM) + c(st, Stats.PIG_ONE_CM) + c(st, Stats.BOAT_ONE_CM) + c(st, Stats.MINECART_ONE_CM)
                + c(st, Stats.STRIDER_ONE_CM);
        t[Diario.SALTOS] = c(st, Stats.JUMP);
        t[Diario.PESCA] = c(st, Stats.FISH_CAUGHT);
        long mined = 0;
        for (Block b : BuiltInRegistries.BLOCK) {
            mined += st.getValue(Stats.BLOCK_MINED, b);
        }
        t[Diario.BLOQUES] = mined;
        long monstruos = 0;
        for (EntityType<?> e : BuiltInRegistries.ENTITY_TYPE) {
            if (e.getCategory() == MobCategory.MONSTER) {
                monstruos += st.getValue(Stats.ENTITY_KILLED, e);
            }
        }
        t[Diario.MONSTRUOS] = monstruos;
        avisar(d.stats(t, LocalDate.now()));
    }

    private static long c(StatsCounter st, net.minecraft.resources.ResourceLocation id) {
        return Math.max(0, st.getValue(Stats.CUSTOM.get(id)));
    }

    /** Pasa los ticks activos al día de hoy. */
    static void flush() {
        if (diario != null && activos > 0) {
            int a = activos;
            activos = 0;
            avisar(diario.activo(a, LocalDate.now()));
        }
    }

    static void guardar() {
        if (diario == null) {
            return;
        }
        try {
            diario.guardar(archivo());
        } catch (Exception e) {
            Celular.LOGGER.warn("Celular: no se pudo guardar la actividad", e);
        }
    }

    private static void avisar(List<String> ev) {
        if (ev.isEmpty() || !Prefs.activityToasts) {
            return;
        }
        for (String e : ev) {
            Component c;
            if (e.startsWith("anillo:")) {
                c = Component.translatable("celular.activity.ring_done." + e.substring(7));
            } else if (e.startsWith("logro:")) {
                c = Component.translatable("celular.activity.badge_got", Component.translatable("celular.activity.badge." + e.substring(6)));
            } else {
                continue;
            }
            PhoneHud.toast(D.APP_ACTIVITY, "celular.app.activity", c);
        }
    }
}
