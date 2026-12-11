package com.diadeplaya;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Dibujar en la arena con un palo: mientras mantienes clic derecho sobre la arena, la punta del palo va dejando una raya donde miras.
 * Cada tramo de la raya es una entidad de bloque muy delgada (así se ve en todas las versiones y se guarda con el mundo). El agua que
 * llega, la lluvia y los pasos de la gente y los animales la van borrando, como en una playa de verdad.
 */
public final class Dibujo {
    public static final String TAG = DiaDePlaya.MODID + "_surco";
    /** Ancho de la raya (un palo deja unos 7 cm) y su grosor sobre la arena. */
    static final double ANCHO = 0.075, ALTO = 0.012;
    /** Distancia mínima entre puntos (más corta = más tramos). */
    static final double PASO = 0.11;
    /** Cuántos tramos caben en un bloque de arena (para que nadie llene el mundo de entidades). */
    static final int MAX_POR_BLOQUE = 64;

    private static final class Trazo {
        Vec3 ultimo;
        int y = Integer.MIN_VALUE;
        long hasta;
        long sonido;
    }

    private static final Map<UUID, Trazo> TRAZOS = new HashMap<>();
    /** Cuántos tramos se hicieron (para las pruebas). */
    public static int hechos;

    private Dibujo() {
    }

    /** ¿Esa entidad es un tramo de raya en la arena? */
    static boolean esRaya(Entity e) {
        return com.diadeplaya.plat.Tipos.etiquetas(e).contains(TAG);
    }

    /** ¿Ese clic derecho es para dibujar? (palo en la mano principal, en la cara de arriba de la arena). */
    public static boolean esDibujo(net.minecraft.world.entity.player.Player p, BlockPos pos, Direction cara) {
        return Config.dibujos && p.getMainHandItem().is(Items.STICK) && cara == Direction.UP && Arena.es(p.level().getBlockState(pos))
                && p.level().getBlockState(pos.above()).isAir();
    }

    /** Llega un clic derecho (Minecraft los repite cada 4 ticks mientras se mantiene): seguir o empezar la raya. */
    public static void clic(ServerPlayer p, BlockPos pos) {
        if (p.isShiftKeyDown()) {
            alisar((ServerLevel) p.level(), pos);
            return;
        }
        Trazo t = TRAZOS.computeIfAbsent(p.getUUID(), u -> new Trazo());
        if (Tareas.ahora() > t.hasta) {
            t.ultimo = null; // se había soltado: es una raya nueva
        }
        t.hasta = Tareas.ahora() + 6;
        punto(p, t);
    }

    /** Cada tick: los que siguen con el clic apretado van dibujando donde miran (20 veces por segundo, así la raya sale suave). */
    static void tick(MinecraftServer s) {
        if (!TRAZOS.isEmpty()) {
            TRAZOS.entrySet().removeIf(en -> {
                ServerPlayer p = s.getPlayerList().getPlayer(en.getKey());
                Trazo t = en.getValue();
                if (p == null || Tareas.ahora() > t.hasta || !p.getMainHandItem().is(Items.STICK)) {
                    return true;
                }
                punto(p, t);
                return false;
            });
        }
        if (Tareas.ahora() % 4 == 0) {
            for (ServerLevel l : s.getAllLevels()) {
                for (ServerPlayer p : l.players()) {
                    pisadas(l, p);
                }
            }
        }
        if (Tareas.ahora() % 20 == 0) {
            for (ServerLevel l : s.getAllLevels()) {
                borrarSolos(l);
            }
        }
        if (Tareas.ahora() % 6000 == 0) {
            PASOS.clear();
        }
    }

    /** Dónde estaba cada uno la última vez (para saber si va caminando sobre un dibujo). */
    private static final Map<Integer, Vec3> PASOS = new HashMap<>();

    /** Quien camina sobre un dibujo le deja sus pisadas: se borran los trozos que pisa. */
    static boolean pisadas(ServerLevel level, LivingEntity v) {
        Vec3 ahora = v.position();
        Vec3 antes = PASOS.put(v.getId(), ahora);
        if (antes == null || antes.distanceToSqr(ahora) < 0.003 || !v.onGround() || v.isSpectator() || v.isSteppingCarefully()) {
            return false;
        }
        BlockPos aire = BlockPos.containing(ahora.x, ahora.y + 0.1, ahora.z);
        if (!Arena.es(level.getBlockState(aire.below()))) {
            return false;
        }
        AABB pie = new AABB(ahora.x - 0.4, aire.getY() - 0.1, ahora.z - 0.4, ahora.x + 0.4, aire.getY() + 0.2, ahora.z + 0.4);
        boolean algo = false;
        for (Display.BlockDisplay e : level.getEntitiesOfClass(Display.BlockDisplay.class, pie, Dibujo::esRaya)) {
            if (level.getRandom().nextFloat() < 0.75F) {
                e.discard();
                algo = true;
            }
        }
        return algo;
    }

    /** Para las pruebas: dibuja con un jugador que no está en la lista del servidor. */
    public static void probar(ServerPlayer p) {
        Trazo t = TRAZOS.computeIfAbsent(p.getUUID(), u -> new Trazo());
        t.hasta = Tareas.ahora() + 6;
        punto(p, t);
    }

    public static void soltar(ServerPlayer p) {
        TRAZOS.remove(p.getUUID());
    }

    private static void punto(ServerPlayer p, Trazo t) {
        ServerLevel level = (ServerLevel) p.level();
        HitResult h = p.pick(4.5, 1.0F, false);
        if (!(h instanceof BlockHitResult bh) || h.getType() != HitResult.Type.BLOCK || bh.getDirection() != Direction.UP) {
            t.ultimo = null;
            return;
        }
        BlockPos b = bh.getBlockPos();
        if (!Arena.es(level.getBlockState(b)) || !level.getBlockState(b.above()).isAir()) {
            t.ultimo = null;
            return;
        }
        Vec3 q = bh.getLocation();
        if (t.ultimo == null || t.y != b.getY() || Math.hypot(q.x - t.ultimo.x, q.z - t.ultimo.z) > 1.6) {
            // punta apoyada: un puntito donde empieza
            t.ultimo = q;
            t.y = b.getY();
            tramo(level, q, q, b);
            return;
        }
        if (Math.hypot(q.x - t.ultimo.x, q.z - t.ultimo.z) < PASO) {
            return;
        }
        tramo(level, t.ultimo, q, b);
        t.ultimo = q;
        if (Tareas.ahora() >= t.sonido) {
            t.sonido = Tareas.ahora() + 5;
            level.playSound(null, q.x, q.y, q.z, Registro.RASCAR.get(), SoundSource.PLAYERS, 0.35F, 0.85F + level.getRandom().nextFloat() * 0.35F);
        }
    }

    /** Un tramo recto de a hasta b sobre la arena del bloque b. */
    static void tramo(ServerLevel level, Vec3 a, Vec3 c, BlockPos b) {
        if (level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(b.above()), Dibujo::esRaya).size() >= MAX_POR_BLOQUE) {
            return;
        }
        double dx = c.x - a.x, dz = c.z - a.z;
        double largo = Math.sqrt(dx * dx + dz * dz);
        double ux = largo < 1e-6 ? 1 : dx / largo, uz = largo < 1e-6 ? 0 : dz / largo;
        // se alarga medio ancho por cada punta para que las vueltas queden sin huecos
        double ax = a.x - ux * ANCHO / 2, az = a.z - uz * ANCHO / 2;
        double total = largo + ANCHO;
        // giro alrededor de Y que lleva el eje X del bloque a la dirección de la raya
        double th = Math.atan2(-uz, ux);
        float qy = (float) Math.sin(th / 2), qw = (float) Math.cos(th / 2);
        // y medio ancho hacia un lado, para que la raya quede centrada
        double tx = -ANCHO / 2 * Math.sin(th), tz = -ANCHO / 2 * Math.cos(th);
        String tipo = Arena.tipoSurco(level, b);
        String id = DiaDePlaya.MODID + ":surco";
        String cmd = String.format(Locale.ROOT, "summon minecraft:block_display %.4f %.4f %.4f {block_state:{Name:\"%s\",id:\"%s\","
                        + "Properties:{tipo:\"%s\"}},transformation:{left_rotation:[0f,%.5ff,0f,%.5ff],right_rotation:[0f,0f,0f,1f],"
                        + "translation:[%.5ff,0f,%.5ff],scale:[%.5ff,%.4ff,%.4ff]},view_range:0.5f,Tags:[\"%s\"]}",
                ax, b.getY() + 1.0015, az, id, id, tipo, qy, qw, tx, tz, total, ALTO, ANCHO, TAG);
        MinecraftServer s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(), cmd);
        hechos++;
    }

    /** Agachado con el palo: alisar la arena (borra lo dibujado en ese bloque y los de al lado). */
    public static void alisar(ServerLevel level, BlockPos pos) {
        AABB zona = new AABB(pos.above()).inflate(1.0, 0.2, 1.0);
        List<Display.BlockDisplay> l = level.getEntitiesOfClass(Display.BlockDisplay.class, zona, Dibujo::esRaya);
        l.forEach(Entity::discard);
        level.playSound(null, pos.above(), Registro.RASCAR.get(), SoundSource.PLAYERS, 0.6F, 0.6F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 1.02,
                pos.getZ() + 0.5, 12, 0.5, 0.02, 0.5, 0.0);
    }

    /** Lo que borra solo: arena quitada, el agua, la lluvia y los pasos. */
    static void borrarSolos(ServerLevel level) {
        List<? extends Display.BlockDisplay> todos = level.getEntities(com.diadeplaya.plat.Tipos.BLOCK_DISPLAY, Dibujo::esRaya);
        java.util.Set<BlockPos> vistos = new java.util.HashSet<>();
        for (Display.BlockDisplay e : todos) {
            BlockPos aire = BlockPos.containing(e.getX(), e.getY() + 0.1, e.getZ());
            BlockPos abajo = aire.below();
            boolean fuera = !Arena.es(level.getBlockState(abajo)) || !level.getBlockState(aire).isAir()
                    || level.getFluidState(aire).is(FluidTags.WATER);
            if (!fuera && level.isRainingAt(aire) && level.getRandom().nextFloat() < 0.08F) {
                fuera = true;
            }
            if (fuera) {
                e.discard();
                continue;
            }
            // animales y aldeanos que pasean por encima (los jugadores se revisan más seguido en tick)
            if (!vistos.add(aire)) {
                continue;
            }
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(aire).inflate(0.3, 0, 0.3), x -> !(x instanceof ServerPlayer))) {
                pisadas(level, v);
            }
        }
    }

    /** Cuántas rayas hay alrededor de un punto (para las pruebas). */
    public static int cuantas(ServerLevel level, AABB zona) {
        return level.getEntitiesOfClass(Display.BlockDisplay.class, zona, Dibujo::esRaya).size();
    }
}
