package com.renacer;

import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import com.renacer.red.MsgFantasmas;
import com.renacer.red.Red;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Para que los vivos vean a las almas. Minecraft no le manda a los jugadores normales los que están en espectador
 * ({@code ServerPlayerEntity.broadcastToPlayer}): por eso, 10 veces por segundo, el servidor le dice a cada quien dónde andan las almas
 * que tiene cerca ({@link MsgFantasmas}) y su juego las dibuja como fantasmas azules ({@code cliente/Fantasmas}). Aquí también se mueven
 * los fantasmas de prueba de {@code /renacer probar fantasma}.
 */
public final class Apariciones {
    private Apariciones() {
    }

    /** Hasta cuántos bloques se ve un fantasma. */
    public static final double ALCANCE = 96;
    /** Cuánto dura un fantasma de prueba (ticks: 45 s). */
    public static final int DURA_PRUEBA = 900;

    /** Cuántos fantasmas se le mandaron la última vez a cada quien (para mandarle la lista vacía una sola vez cuando se van). */
    private static final Map<UUID, Integer> ENVIADOS = new HashMap<>();
    private static final List<Prueba> PRUEBAS = new ArrayList<>();
    private static int reloj;

    /** Un fantasma de prueba: da vueltas despacio frente a quien lo pidió. */
    private static final class Prueba {
        UUID id, piel;
        String nombre, dim;
        double cx, cy, cz;
        int t;
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(Apariciones::tick);
        MinecraftForge.EVENT_BUS.addListener(Apariciones::alSalir);
    }

    /** {@code /renacer probar fantasma}: un fantasma con la piel y el nombre de {@code p} da vueltas frente a él (lo ve cualquiera cerca). */
    public static void probar(ServerPlayerEntity p) {
        UUID id = UUID.nameUUIDFromBytes(("renacer-fantasma-" + p.getUUID()).getBytes(StandardCharsets.UTF_8));
        PRUEBAS.removeIf(f -> f.id.equals(id));
        double ang = Math.toRadians(p.yRot);
        Prueba f = new Prueba();
        f.id = id;
        f.piel = p.getUUID();
        f.nombre = p.getScoreboardName();
        f.dim = p.getLevel().dimension().location().toString();
        f.cx = p.getX() - Math.sin(ang) * 5;
        f.cy = p.getY();
        f.cz = p.getZ() + Math.cos(ang) * 5;
        PRUEBAS.add(f);
        Renacer.LOGGER.info("RENACER_FANTASMA_PRUEBA {} en {} {} {}", f.nombre, (int) f.cx, (int) f.cy, (int) f.cz);
    }

    /** Cuántos fantasmas de prueba andan ahora (para las pruebas). */
    public static int pruebas() {
        return PRUEBAS.size();
    }

    private static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        ENVIADOS.remove(e.getPlayer().getUUID());
    }

    private static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++reloj % 2 != 0) {
            return;
        }
        MinecraftServer s = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (s == null) {
            return;
        }
        Almas almas = Almas.get(s);
        List<String> dims = new ArrayList<>();
        List<MsgFantasmas.Entrada> todos = new ArrayList<>();
        // las almas de verdad: en espectador, sin estar viendo por los ojos de otro y sin estar en su ritual
        for (ServerPlayerEntity p : s.getPlayerList().getPlayers()) {
            if (!p.isSpectator() || p.getCamera() != p) {
                continue;
            }
            Alma a = almas.de(p.getUUID());
            if (a == null || a.estado == Alma.PENDIENTE || a.estado == Alma.RITUAL) {
                continue;
            }
            MsgFantasmas.Entrada en = new MsgFantasmas.Entrada();
            en.id = p.getUUID();
            en.piel = p.getUUID();
            en.nombre = p.getScoreboardName();
            en.x = (float) p.getX();
            en.y = (float) p.getY();
            en.z = (float) p.getZ();
            en.giro = p.yRot;
            en.mira = p.xRot;
            todos.add(en);
            dims.add(p.getLevel().dimension().location().toString());
        }
        // hasta aquí, almas de verdad; de aquí en adelante, las de prueba
        int deVerdad = todos.size();
        // los de prueba: una vuelta cada ~26 s, mirando hacia donde van
        Iterator<Prueba> it = PRUEBAS.iterator();
        while (it.hasNext()) {
            Prueba f = it.next();
            f.t += 2;
            if (f.t > DURA_PRUEBA) {
                it.remove();
                continue;
            }
            double a = f.t * 0.012;
            MsgFantasmas.Entrada en = new MsgFantasmas.Entrada();
            en.id = f.id;
            en.piel = f.piel;
            en.nombre = f.nombre;
            en.x = (float) (f.cx + Math.cos(a) * 2.5);
            en.y = (float) f.cy;
            en.z = (float) (f.cz + Math.sin(a) * 2.5);
            en.giro = (float) Math.toDegrees(a);
            en.mira = 12F;
            todos.add(en);
            dims.add(f.dim);
        }
        for (ServerPlayerEntity v : s.getPlayerList().getPlayers()) {
            String dim = v.getLevel().dimension().location().toString();
            List<MsgFantasmas.Entrada> l = new ArrayList<>();
            for (int i = 0; i < todos.size(); i++) {
                MsgFantasmas.Entrada en = todos.get(i);
                if (!dim.equals(dims.get(i)) || en.id.equals(v.getUUID())) {
                    continue;
                }
                double dx = en.x - v.getX(), dy = en.y - v.getY(), dz = en.z - v.getZ();
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 <= ALCANCE * ALCANCE) {
                    l.add(en);
                }
                // logro "¿Viste eso?": un vivo pasa junto a un alma de verdad
                if (i < deVerdad && d2 < 8 * 8 && !v.isSpectator() && reloj % 20 == 0 && !Logros.tiene(v, Logros.FANTASMA)) {
                    Logros.dar(v, Logros.FANTASMA);
                }
            }
            Integer antes = ENVIADOS.get(v.getUUID());
            if (l.isEmpty() && (antes == null || antes == 0)) {
                continue;
            }
            Red.a(v, new MsgFantasmas(l));
            ENVIADOS.put(v.getUUID(), l.size());
        }
    }
}
