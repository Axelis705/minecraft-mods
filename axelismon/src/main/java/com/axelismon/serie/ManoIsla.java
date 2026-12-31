package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.ManoPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Sin Nether ni End: si alguien prende un portal, una mano de piedra sale del suelo, dice que no con el dedo y lo rompe de un capirotazo.
 * Aquí va el reloj y los bloques; la mano la dibuja cada cliente (ManoCliente) con los mismos tiempos de mano.json.
 */
public final class ManoIsla {
    private ManoIsla() {
    }

    /** Los mismos números que en herramientas/mano.py. */
    public static final int GOLPE = 158;
    private static final int ADIOS = 185;
    private static final int[] NO = {72, 87, 102};

    private static final class Escena {
        ServerLevel w;
        Vec3 base;
        List<BlockPos> dentro;
        List<BlockPos> marco;
        int t;
    }

    private static final List<Escena> ESCENAS = new ArrayList<>();

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(ManoPayload.TYPE, ManoPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            for (Iterator<Escena> it = ESCENAS.iterator(); it.hasNext(); ) {
                if (!paso(it.next())) {
                    it.remove();
                }
            }
        });
        // si el servidor se apaga a media escena, el portal no se queda
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            ESCENAS.forEach(ManoIsla::romper);
            ESCENAS.clear();
        });
    }

    public static boolean activa() {
        return Config.actual.sinNetherNiEnd;
    }

    /** Lo llama el mixin de PortalShape al prenderse un portal del Nether. */
    public static void nether(ServerLevel w, BlockPos esquina, Direction derecha, int ancho, int alto) {
        List<BlockPos> dentro = new ArrayList<>();
        List<BlockPos> marco = new ArrayList<>();
        for (int i = -1; i <= ancho; i++) {
            for (int j = -1; j <= alto; j++) {
                BlockPos p = esquina.relative(derecha, i).above(j);
                if (i >= 0 && i < ancho && j >= 0 && j < alto) {
                    dentro.add(p);
                } else if (w.getBlockState(p).is(Blocks.OBSIDIAN)) {
                    marco.add(p);
                }
            }
        }
        empezar(w, dentro, marco, derecha.getAxis());
    }

    /** Lo llama el mixin del ojo de ender: ¿se acaba de abrir un portal del End aquí? */
    public static void end(ServerLevel w, BlockPos pos) {
        List<BlockPos> dentro = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-5, 0, -5), pos.offset(5, 0, 5))) {
            if (w.getBlockState(p).is(Blocks.END_PORTAL)) {
                dentro.add(p.immutable());
            }
        }
        if (dentro.isEmpty()) {
            return;
        }
        List<BlockPos> marco = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(min(dentro).offset(-1, 0, -1), max(dentro).offset(1, 0, 1))) {
            if (w.getBlockState(p).is(Blocks.END_PORTAL_FRAME)) {
                marco.add(p.immutable());
            }
        }
        empezar(w, dentro, marco, Direction.Axis.X);
    }

    private static BlockPos min(List<BlockPos> l) {
        return new BlockPos(l.stream().mapToInt(BlockPos::getX).min().orElse(0), l.stream().mapToInt(BlockPos::getY).min().orElse(0),
                l.stream().mapToInt(BlockPos::getZ).min().orElse(0));
    }

    private static BlockPos max(List<BlockPos> l) {
        return new BlockPos(l.stream().mapToInt(BlockPos::getX).max().orElse(0), l.stream().mapToInt(BlockPos::getY).max().orElse(0),
                l.stream().mapToInt(BlockPos::getZ).max().orElse(0));
    }

    private static void empezar(ServerLevel w, List<BlockPos> dentro, List<BlockPos> marco, Direction.Axis eje) {
        if (marco.isEmpty() || ESCENAS.stream().anyMatch(e -> e.w == w && e.dentro.contains(dentro.get(0)))) {
            return;
        }
        BlockPos a = min(marco);
        BlockPos b = max(marco);
        boolean x = eje == Direction.Axis.X;
        Vec3 centro = new Vec3((a.getX() + b.getX() + 1) / 2.0, a.getY(), (a.getZ() + b.getZ() + 1) / 2.0);
        double medio = (x ? b.getX() - a.getX() : b.getZ() - a.getZ()) / 2.0 + 0.5;
        int alto = b.getY() - a.getY() + 1;
        float escala = 0.8f * Math.max(1f, Math.min(2.4f, alto / 5f));
        double lejos = medio + 6.25 * escala;
        ServerPlayer cerca = null;
        for (ServerPlayer p : w.players()) {
            if (!p.isSpectator() && (cerca == null || p.distanceToSqr(centro) < cerca.distanceToSqr(centro))) {
                cerca = p;
            }
        }
        // del lado del portal donde el suelo quede más parejo y haya menos cosas estorbando
        int lado = 1;
        double mejor = 1e9;
        double suelo = a.getY() + 1;
        for (int s : new int[]{1, -1}) {
            BlockPos c = BlockPos.containing(centro.x + (x ? s * lejos : 0), a.getY(), centro.z + (x ? 0 : s * lejos));
            int y = a.getY() + 4;
            while (y > a.getY() - 8 && w.getBlockState(new BlockPos(c.getX(), y - 1, c.getZ())).getCollisionShape(w, new BlockPos(c.getX(), y - 1, c.getZ())).isEmpty()) {
                y--;
            }
            double costo = Math.abs(y - a.getY() - 0.5) * 2 + w.getRandom().nextDouble() * 0.5;
            for (BlockPos q : BlockPos.betweenClosed(new BlockPos(c.getX() - 2, y + 1, c.getZ() - 2), new BlockPos(c.getX() + 2, y + 6, c.getZ() + 2))) {
                if (!w.getBlockState(q).isAir()) {
                    costo += 0.15;
                }
            }
            if (cerca != null && cerca.distanceToSqr(c.getX() + 0.5, y, c.getZ() + 0.5) < 16) {
                costo += 3;
            }
            if (costo < mejor) {
                mejor = costo;
                lado = s;
                suelo = y;
            }
        }
        Escena e = new Escena();
        e.w = w;
        e.dentro = dentro;
        e.marco = marco;
        e.base = new Vec3(centro.x + (x ? lado * lejos : 0), suelo, centro.z + (x ? 0 : lado * lejos));
        ESCENAS.add(e);
        // la palma mira a quien prendió el portal
        double mira = cerca == null ? 1 : x ? cerca.getZ() - centro.z : cerca.getX() - centro.x;
        double blanco = Math.max(0.5, (b.getY() + 1 - suelo) * 0.74);
        float baja = (float) Math.max(-1.5 * escala, Math.min(3.4 * escala, 4.6 * escala - blanco));
        ManoPayload m = new ManoPayload(e.base.x, e.base.y, e.base.z, x ? -lado : 0, x ? 0 : -lado, mira >= 0 ? 1 : -1, escala, baja, marco);
        for (ServerPlayer p : w.players()) {
            if (p.distanceToSqr(centro) < 160 * 160 && ServerPlayNetworking.canSend(p, ManoPayload.TYPE)) {
                ServerPlayNetworking.send(p, m);
            }
        }
        Axelismon.LOG.info("[Axelismon] La mano de la isla va por un portal en {}", a.toShortString());
    }

    private static boolean paso(Escena e) {
        e.t++;
        if (e.t == 29) {
            // quien esté parado justo ahí sale empujado (sin daño)
            for (ServerPlayer p : e.w.players()) {
                Vec3 d = p.position().subtract(e.base);
                if (!p.isSpectator() && d.horizontalDistance() < 3 && Math.abs(d.y) < 6) {
                    Vec3 n = d.horizontalDistance() < 0.1 ? new Vec3(1, 0, 0) : new Vec3(d.x, 0, d.z).normalize();
                    p.setDeltaMovement(n.x * 0.8, 0.5, n.z * 0.8);
                    if (p.connection != null) {
                        p.connection.send(new ClientboundSetEntityMotionPacket(p));
                    }
                }
            }
        }
        for (int i = 0; i < NO.length; i++) {
            if (e.t == NO[i]) {
                di(e, "No" + ", no".repeat(i) + (i == 2 ? "." : ""), ChatFormatting.RED);
            }
        }
        if (e.t == GOLPE) {
            romper(e);
        }
        if (e.t == ADIOS) {
            di(e, "De esta isla nadie se va.", ChatFormatting.GOLD);
            return false;
        }
        return true;
    }

    private static void di(Escena e, String t, ChatFormatting c) {
        for (ServerPlayer p : e.w.players()) {
            if (p.distanceToSqr(e.base) < 48 * 48) {
                p.displayClientMessage(Component.literal(t).withStyle(c, ChatFormatting.BOLD), true);
            }
        }
    }

    private static void romper(Escena e) {
        for (BlockPos p : e.dentro) {
            if (e.w.getBlockState(p).is(Blocks.NETHER_PORTAL) || e.w.getBlockState(p).is(Blocks.END_PORTAL)) {
                e.w.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        for (BlockPos p : e.marco) {
            if (e.w.getBlockState(p).is(Blocks.OBSIDIAN) || e.w.getBlockState(p).is(Blocks.END_PORTAL_FRAME)) {
                e.w.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
