package com.diadeplaya;

import com.diadeplaya.bloque.ArenaDibujada;
import com.diadeplaya.bloque.DibujoBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Dibujar en la arena con un palo: mientras mantienes clic derecho y mueves la vista, la punta del palo hunde la arena pixel por pixel
 * (16 x 16 por bloque) donde miras. El cliente manda los tramos (de donde estaba la punta a donde está ahora) y aquí se marcan los
 * pixeles de en medio, así la raya sale continua aunque muevas el mouse rápido. Los pasos, la lluvia y el agua lo van borrando, y
 * agachado con el palo se alisa.
 */
public final class Dibujo {
    /** Las rayas de la versión anterior (entidades de bloque): se quitan solas. */
    public static final String TAG = DiaDePlaya.MODID + "_surco";
    /** Hasta dónde llega la punta del palo (bloques desde los ojos) y cuántos pixeles puede tener un tramo. */
    static final double ALCANCE = 6.0;
    static final int TRAMO_MAX = 96;

    private static final Map<UUID, Long> SONIDO = new HashMap<>();
    /** Cuántos pixeles se han dibujado (para las pruebas). */
    public static int hechos;

    private Dibujo() {
    }

    /** ¿Se puede dibujar encima de ese bloque? (arena de cualquier tipo, con aire encima) */
    public static boolean puede(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return (st.is(Blocks.SAND) || st.is(Blocks.RED_SAND) || st.getBlock() instanceof ArenaDibujada) && level.getBlockState(pos.above()).isAir();
    }

    /** ¿Ese clic derecho es para dibujar? (palo en la mano principal, en la cara de arriba de la arena). */
    public static boolean esDibujo(Player p, BlockPos pos, net.minecraft.core.Direction cara) {
        return Config.dibujos && p.getMainHandItem().is(Items.STICK) && cara == net.minecraft.core.Direction.UP && puede(p.level(), pos);
    }

    /** La entidad del dibujo de ese bloque (la arena normal pasa a ser arena con dibujo). */
    static DibujoBE lienzo(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof ArenaDibujada)) {
            level.setBlock(pos, Registro.ARENA_DIBUJADA.get().defaultBlockState().setValue(ArenaDibujada.ROJA, st.is(Blocks.RED_SAND)), 2);
        }
        return level.getBlockEntity(pos) instanceof DibujoBE be ? be : null;
    }

    /**
     * Un tramo de raya, en pixeles del mundo (x y z multiplicados por 16), sobre la arena de la altura y. Lo manda el cliente mientras
     * se mantiene el clic; aquí se revisa que esté al alcance.
     */
    public static void tramo(ServerPlayer p, int y, int ax, int az, int bx, int bz) {
        if (!Config.dibujos || !p.getMainHandItem().is(Items.STICK) || p.isSpectator()) {
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        int dx = Math.abs(bx - ax), dz = Math.abs(bz - az);
        if (Math.max(dx, dz) > TRAMO_MAX) {
            ax = bx; // (un salto muy grande: solo el punto nuevo)
            az = bz;
            dx = 0;
            dz = 0;
        }
        Set<DibujoBE> tocados = linea(level, p, y, ax, az, bx, bz);
        if (tocados.isEmpty()) {
            return;
        }
        long ahora = Tareas.ahora();
        Long sig = SONIDO.get(p.getUUID());
        if (sig == null || ahora >= sig) {
            SONIDO.put(p.getUUID(), ahora + 5);
            level.playSound(null, bx / 16.0, y + 1, bz / 16.0, Registro.RASCAR.get(), SoundSource.PLAYERS, 0.35F,
                    0.85F + level.getRandom().nextFloat() * 0.35F);
        }
    }

    /**
     * Marca todos los pixeles de la línea de a hasta b, sin huecos (Bresenham). Con un jugador, solo lo que está a su alcance. Devuelve los
     * bloques que cambiaron (ya avisados a los jugadores).
     */
    public static Set<DibujoBE> linea(ServerLevel level, ServerPlayer p, int y, int ax, int az, int bx, int bz) {
        Set<DibujoBE> tocados = new LinkedHashSet<>();
        int dx = Math.abs(bx - ax), dz = Math.abs(bz - az);
        int sx = ax < bx ? 1 : -1, sz = az < bz ? 1 : -1, err = dx - dz, x = ax, z = az;
        for (int k = 0; k <= dx + dz + 1; k++) {
            pixel(level, p, y, x, z, tocados);
            if (x == bx && z == bz) {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dz) {
                err -= dz;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                z += sz;
            }
        }
        tocados.forEach(DibujoBE::changed);
        return tocados;
    }

    private static void pixel(ServerLevel level, ServerPlayer p, int y, int x, int z, Set<DibujoBE> tocados) {
        BlockPos b = new BlockPos(Math.floorDiv(x, 16), y, Math.floorDiv(z, 16));
        double cx = (x + 0.5) / 16.0, cz = (z + 0.5) / 16.0;
        if (p != null && p.getEyePosition().distanceToSqr(cx, y + 1, cz) > ALCANCE * ALCANCE || !level.isLoaded(b) || !puede(level, b)) {
            return;
        }
        DibujoBE be = lienzo(level, b);
        if (be != null && be.set(Math.floorMod(x, 16), Math.floorMod(z, 16), true)) {
            tocados.add(be);
            hechos++;
        }
    }

    /** Para las pruebas y los dibujos hechos a mano: marca un pixel sin revisar quién dibuja. */
    public static boolean marcar(ServerLevel level, int y, int x, int z) {
        BlockPos b = new BlockPos(Math.floorDiv(x, 16), y, Math.floorDiv(z, 16));
        if (!puede(level, b)) {
            return false;
        }
        DibujoBE be = lienzo(level, b);
        if (be != null && be.set(Math.floorMod(x, 16), Math.floorMod(z, 16), true)) {
            be.changed();
            hechos++;
            return true;
        }
        return false;
    }

    /** Agachado con el palo: alisar la arena (ese bloque y los de al lado vuelven a ser arena lisa). */
    public static void alisar(ServerLevel level, BlockPos pos) {
        boolean algo = false;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            BlockState st = level.getBlockState(q);
            if (st.getBlock() instanceof ArenaDibujada) {
                level.setBlock(q, ArenaDibujada.arena(st), 3);
                algo = true;
            }
        }
        level.playSound(null, pos.above(), Registro.RASCAR.get(), SoundSource.PLAYERS, 0.6F, 0.6F);
        if (algo) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 1.02,
                    pos.getZ() + 0.5, 12, 0.5, 0.02, 0.5, 0.0);
        }
    }

    /** Cada segundo: las rayas de la versión anterior (entidades de bloque) se quitan. */
    static void tick(MinecraftServer s) {
        if (Tareas.ahora() % 20 != 0) {
            return;
        }
        for (ServerLevel l : s.getAllLevels()) {
            List<? extends Display.BlockDisplay> viejas = l.getEntities(com.diadeplaya.plat.Tipos.BLOCK_DISPLAY,
                    e -> com.diadeplaya.plat.Tipos.etiquetas(e).contains(TAG));
            viejas.forEach(Entity::discard);
        }
        if (Tareas.ahora() % 6000 == 0) {
            SONIDO.clear();
        }
    }

    /** Cuántos pixeles dibujados hay en los bloques de arena de esa zona (para las pruebas). */
    public static int cuantas(ServerLevel level, net.minecraft.world.phys.AABB zona) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed((int) Math.floor(zona.minX), (int) Math.floor(zona.minY), (int) Math.floor(zona.minZ),
                (int) Math.floor(zona.maxX), (int) Math.floor(zona.maxY), (int) Math.floor(zona.maxZ))) {
            n += cuantos(level, q);
        }
        return n;
    }

    /** Cuántos pixeles dibujados hay en ese bloque (para las pruebas). */
    public static int cuantos(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DibujoBE be ? be.cuantos() : 0;
    }
}
