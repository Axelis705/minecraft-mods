package com.coleccionista.hotel;

import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Complejo;
import com.coleccionista.evento.Evento;
import com.coleccionista.evento.Pieza;
import com.coleccionista.mapa.HotelPisos;
import com.coleccionista.registry.ModRegistry;
import com.axeliscore.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Los elevadores exprés del hotel (30-nov-2026, Axelis: "para agilizar"): en los pisos 1, 5, 10, 15 y 20 hay una cabina con un botón por
 * cada otro de esos pisos. Al picarlo se cierran las puertas, se oye el elevador (con su traqueteo), y a los 4 segundos todos los que van
 * adentro aparecen en la cabina del otro piso (en el mismo lugar de la cabina, mirando igual) y se abren las puertas. Mientras viaja,
 * nadie más puede usar esas dos cabinas.
 */
public final class Expres {
    private static final String MOD = Coleccionista.MODID;
    /** Cuánto dura el viaje (ticks). */
    public static int VIAJE = 80;

    /** Un viaje: de qué piso, a cuál, cuándo llega y cuándo se abren otra vez las puertas de abajo. */
    private record Viaje(int de, int a, long llega) {
    }

    private static final Map<Integer, Viaje> viajes = new HashMap<>();
    /** Cuántos viajes van (para la prueba). */
    public static int hechos;

    private Expres() {
    }

    /** ¿El bloque que picó es un botón de un exprés? Entonces pide el viaje. Devuelve si era un botón del exprés. */
    static boolean picar(MinecraftServer s, ServerPlayer sp, BlockPos p) {
        for (int f : HotelPisos.EXPRES) {
            for (int d : HotelPisos.EXPRES) {
                if (d != f && p.equals(Complejo.pos(s, "hotel.expres." + f + ".boton." + d))) {
                    pedir(s, f, d, sp);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean ocupado(int f) {
        for (Viaje v : viajes.values()) {
            if (v.de() == f || v.a() == f) {
                return true;
            }
        }
        return false;
    }

    /** Pide un viaje del piso {@code f} al {@code d} (quien == null: lo pide el juego o la prueba). */
    public static boolean pedir(MinecraftServer s, int f, int d, ServerPlayer quien) {
        if (JuegoHotel.fase() != JuegoHotel.Fase.JUEGO || Complejo.pos(s, "hotel.expres." + f) == null) {
            return false;
        }
        if (ocupado(f) || ocupado(d)) {
            if (quien != null) {
                Plat.msg(quien, Component.translatable(MOD + ".hotel.expres.ocupado").withStyle(ChatFormatting.GRAY), true);
            }
            return false;
        }
        ServerLevel l = s.overworld();
        long now = l.getGameTime();
        puertas(s, f, false);
        BlockPos c = Complejo.pos(s, "hotel.expres." + f);
        l.playSound(null, c, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.6F);
        l.playSound(null, c, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, 0.5F);
        for (Entity e : adentro(s, f)) {
            if (e instanceof ServerPlayer sp) {
                Plat.msg(sp, Component.translatable(MOD + ".hotel.expres.va", d).withStyle(ChatFormatting.GOLD), true);
            }
        }
        viajes.put(f, new Viaje(f, d, now + VIAJE));
        Coleccionista.LOGGER.info("COLECCIONISTA_HOTEL expres {} -> {} ({})", f, d, quien == null ? "juego" : quien.getGameProfile().getName());
        return true;
    }

    /** Cada tick del juego del hotel. */
    static void tick(MinecraftServer s, long now) {
        if (viajes.isEmpty()) {
            return;
        }
        ServerLevel l = s.overworld();
        for (Viaje v : new ArrayList<>(viajes.values())) {
            BlockPos c = Complejo.pos(s, "hotel.expres." + v.de());
            long falta = v.llega() - now;
            if (c != null && falta > 0 && falta % 16 == 0) {
                // el traqueteo del viaje
                l.playSound(null, c, falta > VIAJE / 2 ? SoundEvents.GRINDSTONE_USE : SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.7F,
                        0.5F + l.random.nextFloat() * 0.2F);
            }
            if (falta > 0) {
                continue;
            }
            viajes.remove(v.de());
            llegar(s, v);
        }
    }

    private static void llegar(MinecraftServer s, Viaje v) {
        ServerLevel l = s.overworld();
        BlockPos a = Complejo.pos(s, "hotel.expres." + v.de()), b = Complejo.pos(s, "hotel.expres." + v.a());
        if (a == null || b == null) {
            return;
        }
        int dy = b.getY() - a.getY(), dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        int n = 0;
        for (Entity e : adentro(s, v.de())) {
            e.fallDistance = 0;
            if (e instanceof ServerPlayer sp) {
                sp.teleportTo(l, sp.getX() + dx, sp.getY() + dy, sp.getZ() + dz, sp.getYRot(), sp.getXRot());
                Plat.msg(sp, Component.translatable(MOD + ".hotel.piso", v.a()).withStyle(ChatFormatting.GOLD), true);
            } else {
                e.moveTo(e.getX() + dx, e.getY() + dy, e.getZ() + dz, e.getYRot(), e.getXRot());
            }
            n++;
        }
        puertas(s, v.a(), true);
        puertas(s, v.de(), true);
        l.playSound(null, b, ModRegistry.HOTEL_TIMBRE.get(), SoundSource.BLOCKS, 0.9F, 1.3F);
        l.playSound(null, b, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, 0.6F);
        hechos++;
        Coleccionista.LOGGER.info("COLECCIONISTA_HOTEL expres llega {} -> {} van={}", v.de(), v.a(), n);
    }

    /** Las piezas (personas y bots) que van adentro de la cabina de ese piso, y quien organiza si también va. */
    private static List<Entity> adentro(MinecraftServer s, int f) {
        List<Entity> l = new ArrayList<>();
        BlockPos o = Complejo.origen(s, "hotel");
        if (o == null) {
            return l;
        }
        int[] d = HotelPisos.EXPRES_DENTRO;
        int y = o.getY() + HotelPisos.y0(f) + 1;
        AABB caja = new AABB(o.getX() + d[0], y, o.getZ() + d[1], o.getX() + d[2] + 1, y + 3, o.getZ() + d[3] + 1);
        Evento ev = Evento.get(s);
        for (Pieza p : ev.vivos()) {
            Entity e = Evento.entidad(s, p);
            if (e != null && caja.contains(e.position())) {
                l.add(e);
            }
        }
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            if (!l.contains(sp) && caja.contains(sp.position()) && (sp.isCreative() || sp.isSpectator() || ev.esOrganizador(sp.getUUID()))) {
                l.add(sp);
            }
        }
        return l;
    }

    /** Abre o cierra las dos hojas de la cabina de ese piso. */
    private static void puertas(MinecraftServer s, int f, boolean abrir) {
        ServerLevel l = s.overworld();
        for (String h : new String[] {".a", ".b"}) {
            BlockPos p = Complejo.pos(s, "hotel.expres." + f + h);
            if (p == null) {
                continue;
            }
            for (BlockPos q : new BlockPos[] {p, p.above()}) {
                BlockState st = l.getBlockState(q);
                if (st.getBlock() instanceof DoorBlock && st.getValue(DoorBlock.OPEN) != abrir) {
                    l.setBlock(q, st.setValue(DoorBlock.OPEN, abrir), 2 | 16);
                }
            }
        }
    }

    /** Al preparar y al terminar: sin viajes pendientes y todas las puertas abiertas. */
    static void reiniciar(MinecraftServer s) {
        viajes.clear();
        for (int f : HotelPisos.EXPRES) {
            puertas(s, f, true);
        }
    }
}
