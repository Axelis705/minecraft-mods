package com.coleccionista.hotel;

import com.coleccionista.Coleccionista;
import com.coleccionista.bloque.deco.DecoBatiente;
import com.coleccionista.bloque.deco.DecoBlock;
import com.coleccionista.evento.Complejo;
import com.coleccionista.evento.Evento;
import com.coleccionista.evento.Pieza;
import com.coleccionista.mapa.Hotel;
import com.coleccionista.mapa.HotelPisos;
import com.coleccionista.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Los sustos del hotel (30-nov-2026, Axelis: "más sustos mientras pruebo"). Nada de esto delata la salida ni las trampas; solo pone
 * nervioso:
 * <ul>
 *     <li><b>Las luces y el Botones:</b> las lámparas a 6 bloques del Botones se apagan (con un chasquido) y se vuelven a prender cuando se
 *     aleja. Se ve venir por la oscuridad.</li>
 *     <li><b>A cada quien, cada 30 a 70 segundos</b>, algo: pasos en el piso de arriba (solo los oye él), alguien que toca una puerta
 *     cercana, una puerta abierta que se cierra de golpe donde no la ve, o una melodía lenta que sale de un cuarto.</li>
 * </ul>
 */
public final class Sustos {
    private static final Random R = new Random();
    /** Cuándo le toca el siguiente susto a cada quien. */
    private static final Map<UUID, Long> siguiente = new HashMap<>();
    /** Las lámparas que apagó el Botones (para prenderlas cuando se aleje o al terminar). */
    private static final Map<BlockPos, Integer> apagadas = new HashMap<>();
    /** Notas que faltan de una melodía: {tick, x, y, z, tecla}. */
    private static final List<long[]> notas = new ArrayList<>();
    /** Radio en que el Botones apaga las luces y a partir de cuál se prenden otra vez. */
    public static int APAGA = 6, PRENDE = 9;
    /** Cada cuánto (ticks) un susto para cada quien: entre MIN y MIN+VARIA. */
    public static int MIN = 600, VARIA = 800;

    /** Cuántos sustos van y cuántas luces tiene apagadas el Botones ahorita (para la prueba con fotos). */
    public static volatile int hechos;

    /** Dónde estaban los Botones la última vez que se revisaron las luces. */
    private static String ultimaFirma = "";

    /** Dónde están las luces apagadas (para prenderlas si se apaga el servidor a media partida). */
    private static ServerLevel donde;

    /** Al apagar el servidor (antes de guardar el mundo): que no se queden guardadas las luces apagadas. */
    public static void alApagar() {
        if (donde != null) {
            reiniciar(donde);
            donde = null;
        }
    }

    public static int apagadas() {
        return apagadas.size();
    }

    private Sustos() {
    }

    /** Cada tick del juego del hotel. */
    static void tick(MinecraftServer s, ServerLevel l, long now, List<Botones> bs) {
        BlockPos o = Complejo.origen(s, "hotel");
        if (o == null) {
            return;
        }
        if (now % 10 == 0) {
            luces(l, o, bs);
        }
        for (Iterator<long[]> it = notas.iterator(); it.hasNext(); ) {
            long[] n = it.next();
            if (now >= n[0]) {
                it.remove();
                SoundEvent ev = SoundEvent.createVariableRangeEvent(new ResourceLocation(Coleccionista.MODID, "piano_" + n[4]));
                l.playSound(null, n[1] + 0.5, n[2] + 1.0, n[3] + 0.5, ev, SoundSource.AMBIENT, 0.55F, 0.6F);
            }
        }
        if (now % 20 != 0) {
            return;
        }
        Evento ev = Evento.get(s);
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            Pieza p = ev.pieza(sp.getUUID());
            if (p == null || !p.vivo() || sp.isSpectator() || !dentro(o, sp.blockPosition())) {
                continue;
            }
            long t = siguiente.computeIfAbsent(sp.getUUID(), k -> now + 300 + R.nextInt(VARIA));
            if (now < t) {
                continue;
            }
            siguiente.put(sp.getUUID(), now + MIN + R.nextInt(VARIA));
            susto(l, o, sp, now);
        }
    }

    private static boolean dentro(BlockPos o, BlockPos p) {
        int x = p.getX() - o.getX(), y = p.getY() - o.getY(), z = p.getZ() - o.getZ();
        return x >= 0 && x <= HotelPisos.X1 && z >= 0 && z <= HotelPisos.Z1 && y >= 0 && y < Hotel.PISOS * Hotel.ALTO_PISO;
    }

    /** Uno de los cuatro sustos (si el que tocó no se puede ahí, el de los pasos, que siempre se puede). */
    private static void susto(ServerLevel l, BlockPos o, ServerPlayer sp, long now) {
        int q = R.nextInt(100);
        String cual;
        if (q < 30 && portazo(l, o, sp)) {
            cual = "portazo";
        } else if (q < 60 && toc(l, o, sp)) {
            cual = "toc";
        } else if (q < 75 && melodia(l, o, sp, now)) {
            cual = "melodia";
        } else {
            pasos(sp);
            cual = "pasos";
        }
        Coleccionista.LOGGER.info("COLECCIONISTA_SUSTO {} {}", cual, sp.getGameProfile().getName());
        hechos++;
    }

    /** Pasos en el piso de arriba: solo los oye él (como si alguien caminara encima de su cabeza). */
    private static void pasos(ServerPlayer sp) {
        double x = sp.getX() + R.nextGaussian() * 2.5, y = sp.getY() + 5.4, z = sp.getZ() + R.nextGaussian() * 2.5;
        sp.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModRegistry.HOTEL_PASOS.get()), SoundSource.AMBIENT,
                x, y, z, 0.9F, 0.9F + R.nextFloat() * 0.15F, R.nextLong()));
    }

    /** Las puertas de cuarto (la mitad de abajo) a entre {@code min} y {@code max} bloques, en el piso de quien está. */
    private static List<BlockPos> puertas(ServerLevel l, BlockPos o, ServerPlayer sp, int min, int max, Boolean abierta) {
        List<BlockPos> r = new ArrayList<>();
        int piso = Hotel.piso(sp.getBlockY() - o.getY());
        int y = o.getY() + HotelPisos.y0(piso) + 1;
        BlockPos c = sp.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -max; dx <= max; dx++) {
            for (int dz = -max; dz <= max; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 < min * min || d2 > max * max) {
                    continue;
                }
                BlockState st = l.getBlockState(m.set(c.getX() + dx, y, c.getZ() + dz));
                if (st.getBlock() instanceof DecoBatiente && st.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                        && (abierta == null || st.getValue(DoorBlock.OPEN) == abierta)) {
                    r.add(m.immutable());
                }
            }
        }
        return r;
    }

    /** Alguien toca una puerta cercana (la oyen todos los de cerca). */
    private static boolean toc(ServerLevel l, BlockPos o, ServerPlayer sp) {
        List<BlockPos> ps = puertas(l, o, sp, 3, 12, null);
        if (ps.isEmpty()) {
            return false;
        }
        BlockPos p = ps.get(R.nextInt(ps.size()));
        l.playSound(null, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, ModRegistry.HOTEL_TOC.get(), SoundSource.AMBIENT, 1F,
                0.92F + R.nextFloat() * 0.12F);
        return true;
    }

    /** Una puerta abierta, donde él no la ve, se cierra de golpe. */
    private static boolean portazo(ServerLevel l, BlockPos o, ServerPlayer sp) {
        List<BlockPos> ps = puertas(l, o, sp, 5, 16, true);
        java.util.Collections.shuffle(ps, R);
        Vec3 ojo = sp.getEyePosition();
        for (BlockPos p : ps) {
            Vec3 c = Vec3.atCenterOf(p.above());
            BlockHitResult h = l.clip(new ClipContext(ojo, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
            boolean laVe = h.getType() == HitResult.Type.MISS || h.getBlockPos().equals(p) || h.getBlockPos().equals(p.above());
            if (laVe) {
                continue;
            }
            BlockState st = l.getBlockState(p);
            if (st.getBlock() instanceof DecoBatiente d) {
                d.setOpen(null, l, st, p, false);
                l.playSound(null, c.x, c.y, c.z, ModRegistry.HOTEL_PORTAZO.get(), SoundSource.AMBIENT, 1.4F, 0.95F + R.nextFloat() * 0.1F);
                return true;
            }
        }
        return false;
    }

    /** Una melodía lenta (seis notas del piano, más graves) que sale de un cuarto cercano. */
    private static boolean melodia(ServerLevel l, BlockPos o, ServerPlayer sp, long now) {
        List<BlockPos> ps = puertas(l, o, sp, 4, 12, null);
        if (ps.isEmpty()) {
            return false;
        }
        BlockPos p = ps.get(R.nextInt(ps.size()));
        int[][] cancion = {{4, 2, 0, 2, 4, 4}, {7, 5, 4, 2, 4, 0}, {0, 2, 4, 5, 4, 2}};
        int[] c = cancion[R.nextInt(cancion.length)];
        for (int i = 0; i < c.length; i++) {
            notas.add(new long[] {now + i * 12L + (i == c.length - 1 ? 8 : 0), p.getX(), p.getY(), p.getZ(), c[i]});
        }
        return true;
    }

    /**
     * El Botones apaga las luces a su alrededor; se prenden cuando se va. En el hotel casi toda la luz sale de bloques de luz invisibles
     * (nivel 9 a 12): esos se bajan a 0 y se guarda cuánto tenían; las lámparas que se ven se apagan con un chasquido.
     */
    private static void luces(ServerLevel l, BlockPos o, List<Botones> bs) {
        donde = l;
        // (rendimiento: si ningún Botones cambió de casilla, nada cambia)
        StringBuilder firma = new StringBuilder();
        for (Botones b : bs) {
            firma.append(b.blockPosition().asLong()).append(',');
        }
        if (firma.toString().equals(ultimaFirma)) {
            return;
        }
        ultimaFirma = firma.toString();
        Set<BlockPos> cerca = new HashSet<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (Botones b : bs) {
            BlockPos c = b.blockPosition();
            int piso = Hotel.piso(c.getY() - o.getY());
            int y0 = o.getY() + HotelPisos.y0(piso);
            boolean chasquido = false;
            for (int dx = -PRENDE; dx <= PRENDE; dx++) {
                for (int dz = -PRENDE; dz <= PRENDE; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > PRENDE * PRENDE) {
                        continue;
                    }
                    for (int y = y0 + 1; y <= y0 + 4; y++) {
                        m.set(c.getX() + dx, y, c.getZ() + dz);
                        if (apagadas.containsKey(m)) {
                            cerca.add(m.immutable());
                            continue;
                        }
                        if (d2 > APAGA * APAGA) {
                            continue;
                        }
                        BlockState st = l.getBlockState(m);
                        BlockPos q = m.immutable();
                        if (st.is(Blocks.LIGHT) && st.getValue(LightBlock.LEVEL) > 0) {
                            apagadas.put(q, st.getValue(LightBlock.LEVEL));
                            l.setBlock(q, st.setValue(LightBlock.LEVEL, 0), Block.UPDATE_CLIENTS);
                            cerca.add(q);
                        } else if (st.hasProperty(DecoBlock.ENCENDIDA) && st.hasProperty(DecoBlock.FALLA) && st.getValue(DecoBlock.ENCENDIDA)) {
                            apagadas.put(q, -1);
                            l.setBlock(q, st.setValue(DecoBlock.ENCENDIDA, false), Block.UPDATE_CLIENTS);
                            l.playSound(null, q, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.25F, 1.6F);
                            cerca.add(q);
                            chasquido = true;
                        }
                    }
                }
            }
            if (!chasquido && R.nextInt(40) == 0) {
                // (de vez en cuando, aunque no haya lámpara a la vista, el zumbido de algo que se apaga cerca de él)
                l.playSound(null, c, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.15F, 1.3F);
            }
        }
        for (Iterator<Map.Entry<BlockPos, Integer>> it = apagadas.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Integer> e = it.next();
            if (!cerca.contains(e.getKey())) {
                prender(l, e.getKey(), e.getValue());
                it.remove();
            }
        }
    }

    private static void prender(ServerLevel l, BlockPos q, int nivel) {
        BlockState st = l.getBlockState(q);
        if (nivel >= 0) {
            if (st.is(Blocks.LIGHT)) {
                l.setBlock(q, st.setValue(LightBlock.LEVEL, nivel), Block.UPDATE_CLIENTS);
            }
        } else if (st.hasProperty(DecoBlock.ENCENDIDA) && !st.getValue(DecoBlock.ENCENDIDA)) {
            l.setBlock(q, st.setValue(DecoBlock.ENCENDIDA, true), Block.UPDATE_CLIENTS);
        }
    }

    /** Para probar (/evento hotel susto): un susto ya, a quien lo pide (si está dentro del hotel). */
    public static boolean ya(MinecraftServer s, ServerPlayer sp) {
        BlockPos o = Complejo.origen(s, "hotel");
        if (o == null || !dentro(o, sp.blockPosition())) {
            return false;
        }
        susto(sp.serverLevel(), o, sp, s.overworld().getGameTime());
        return true;
    }

    /** Al terminar o limpiar: todas las luces prendidas otra vez y nada pendiente. */
    static void reiniciar(ServerLevel l) {
        for (Map.Entry<BlockPos, Integer> e : apagadas.entrySet()) {
            prender(l, e.getKey(), e.getValue());
        }
        apagadas.clear();
        ultimaFirma = "";
        notas.clear();
        siguiente.clear();
    }
}
