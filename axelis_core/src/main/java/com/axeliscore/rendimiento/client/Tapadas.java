package com.axeliscore.rendimiento.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.rendimiento.Rendimiento;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * (Cliente) ¿Esto está detrás de una pared? Desde la cámara se miran varios puntos de la caja de la criatura (o del cofre, el letrero...):
 * si a ninguno se llega sin atravesar un bloque macizo, no se dibuja. Lo que ya se sabe se recuerda unos instantes y cada cuadro se
 * gasta como mucho un milisegundo en mirar, así que siempre cuesta menos que dibujar.
 * <p>
 * Ante la duda, se dibuja: nunca se esconden jugadores, lo que brilla, lo que lleva nombre a la vista, lo que va con correa, lo muy
 * grande, lo muy cercano ni lo que dibuja fuera de su caja (rayos, cristales del End, anzuelos). Con la etiqueta de criaturas
 * {@code axelis_core:nunca_tapar} se agregan más, y con la de bloques {@code axelis_core:se_puede_tapar} un mod dice que sus bloques con
 * dibujo propio también se pueden esconder (los de Minecraft ya lo hacen).
 */
public final class Tapadas {
    private static final TagKey<EntityType<?>> NUNCA = TagKey.create(Registries.ENTITY_TYPE, com.axeliscore.plat.Ids.core("nunca_tapar"));
    private static final TagKey<Block> SE_PUEDE = TagKey.create(Registries.BLOCK, com.axeliscore.plat.Ids.core("se_puede_tapar"));
    private static final long MS = 1_000_000L;
    /** Lo más que se gasta mirando en cada cuadro. */
    private static final long TOPE = MS;

    private static final class Dato {
        boolean tapado;
        long proxima, vista;
        /** Desde dónde se miró la última vez, y dónde estaba. */
        double x, y, z, ex, ey, ez;
        int punto;
    }

    private static final Int2ObjectOpenHashMap<Dato> CRIATURAS = new Int2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<Dato> BLOQUES = new Long2ObjectOpenHashMap<>();
    private static final Map<Block, Boolean> TAPABLE = new IdentityHashMap<>();
    private static final Map<EntityType<?>, Boolean> ESCONDIBLE = new IdentityHashMap<>();
    private static ClientLevel mundo;
    private static boolean prendido;
    private static long gastado, cuadro;
    private static int cuentaCriaturas, cuentaBloques, vistas, vacias;
    /** Lo del cuadro pasado: cuántas criaturas y bloques no se dibujaron, y cuántas criaturas pasaron por aquí (0 = no hay enganche). */
    public static int criaturasTapadas, bloquesTapados, miradas;
    /** (Pruebas) Cuánto se gastó mirando en el cuadro pasado, en microsegundos. */
    public static long gasto;

    private Tapadas() {
    }

    /** Al empezar cada cuadro (cuando se coloca la cámara). */
    static void cuadro() {
        // en 26.x la cámara se coloca dos veces por cuadro: la vuelta en la que no se preguntó nada no cuenta
        if (vistas > 0 || ++vacias > 3) {
            vacias = 0;
            criaturasTapadas = cuentaCriaturas;
            bloquesTapados = cuentaBloques;
            miradas = vistas;
            gasto = gastado / 1000;
            cuentaCriaturas = cuentaBloques = vistas = 0;
            gastado = 0;
        }
        cuadro++;
        trozo = null;
        Minecraft mc = Minecraft.getInstance();
        prendido = Rendimiento.activa(Rendimiento.TAPADAS) && mc.level != null && mc.player != null && !mc.player.isSpectator();
        if (mc.level != mundo) {
            mundo = mc.level;
            CRIATURAS.clear();
            BLOQUES.clear();
            TAPABLE.clear();
            ESCONDIBLE.clear();
        }
        if (cuadro % 600 == 0) {
            // lo que ya no está (o no se ha mirado en un rato) se olvida
            long viejo = System.nanoTime() - 10_000 * MS;
            CRIATURAS.values().removeIf(d -> d.vista < viejo);
            BLOQUES.values().removeIf(d -> d.vista < viejo);
        }
    }

    /** ¿Esta criatura (o cosa) está tapada, vista desde (x, y, z)? Lo pregunta el juego justo antes de dibujarla. */
    public static boolean criatura(Entity e, double x, double y, double z) {
        vistas++;
        if (!prendido || e.level() != mundo) {
            return false;
        }
        try {
            if (!sePuede(e) || ShadersAjenos.sombra()) {
                return false;
            }
            Dato d = CRIATURAS.get(e.getId());
            if (d == null) {
                d = new Dato();
                CRIATURAS.put(e.getId(), d);
            }
            if (toca(d, x, y, z, e.getX(), e.getY(), e.getZ())) {
                AABB c = e.getBoundingBox();
                double margen = 0.25 + 0.25 * Math.max(c.maxX - c.minX, c.maxY - c.minY);
                mirar(d, x, y, z, c.minX - margen, c.minY - 0.15, c.minZ - margen, c.maxX + margen, c.maxY + margen, c.maxZ + margen);
            }
            if (d.tapado) {
                cuentaCriaturas++;
            }
            return d.tapado;
        } catch (RuntimeException ex) {
            fallo(ex);
            return false;
        }
    }

    /** ¿Este bloque con dibujo propio está tapado? */
    public static boolean bloque(BlockEntity b) {
        if (!prendido || dibujandoSombras() || b.getLevel() != mundo) {
            return false;
        }
        try {
            if (!sePuede(b) || ShadersAjenos.sombra()) {
                return false;
            }
            Vec3 o = com.axeliscore.plat.client.Draw.camPos();
            BlockPos p = b.getBlockPos();
            Dato d = BLOQUES.get(p.asLong());
            if (d == null) {
                d = new Dato();
                BLOQUES.put(p.asLong(), d);
            }
            if (toca(d, o.x, o.y, o.z, 0, 0, 0)) {
                if (mundo.getBlockEntity(p) != b) {
                    d.tapado = false;       // uno de mentira (una vista previa, una construcción que se mueve): no es el del mundo
                } else {
                    // los cofres dobles, las camas y los estandartes se salen de su bloque
                    mirar(d, o.x, o.y, o.z, p.getX() - 0.6, p.getY() - 0.1, p.getZ() - 0.6, p.getX() + 1.6, p.getY() + 1.9, p.getZ() + 1.6);
                }
            }
            if (d.tapado) {
                cuentaBloques++;
            }
            return d.tapado;
        } catch (RuntimeException ex) {
            fallo(ex);
            return false;
        }
    }

    /** Los shaders propios dibujan el mundo visto desde el sol: ahí lo tapado para el jugador sí cuenta. */
    private static boolean dibujandoSombras() {
        //#if MC < 1.21.2
        return com.axeliscore.shaders.client.Sombreado.enSombra;
        //#else
        //$$ return false;
        //#endif
    }

    private static boolean avisado;

    private static void fallo(RuntimeException e) {
        prendido = false;
        if (!avisado) {
            avisado = true;
            AxelisCore.LOGGER.warn("Rendimiento: falló mirar qué está tapado; se dibuja todo como siempre", e);
        }
    }

    /** ¿Toca volver a mirar? Lo escondido se revisa seguido (para que aparezca a tiempo) y lo visible con calma. */
    private static boolean toca(Dato d, double x, double y, double z, double ex, double ey, double ez) {
        long t = System.nanoTime();
        double dx = d.x - x, dy = d.y - y, dz = d.z - z;
        boolean lejos = dx * dx + dy * dy + dz * dz > 0.36;
        boolean vieja = t - d.vista > 400 * MS;
        d.vista = t;
        if (!lejos && !vieja && t < d.proxima) {
            return false;
        }
        double mx = d.ex - ex, my = d.ey - ey, mz = d.ez - ez;
        if (!vieja && t < d.proxima + 200 * MS && dx * dx + dy * dy + dz * dz < 1e-4 && mx * mx + my * my + mz * mz < 1e-4) {
            return false;                   // ni la cámara ni la criatura se han movido: solo pudo cambiar algún bloque, y eso puede esperar
        }
        if (gastado > TOPE) {
            if (lejos || vieja) {
                d.tapado = false;           // lo que se sabía ya no vale y no hay tiempo de mirar: se dibuja
            }
            return false;
        }
        d.ex = ex;
        d.ey = ey;
        d.ez = ez;
        return true;
    }

    private static boolean sePuede(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e instanceof Player || e == mc.getCameraEntity() || e.isVehicle() && e.hasIndirectPassenger(mc.player)) {
            return false;
        }
        Boolean tipo = ESCONDIBLE.get(e.getType());
        if (tipo == null) {
            String id = String.valueOf(EntityType.getKey(e.getType()));
            tipo = (e instanceof LivingEntity || id.startsWith("minecraft:"))
                    && !(e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal)
                    && !(e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)
                    && !(e instanceof net.minecraft.world.entity.projectile.FishingHook)
                    && !(e instanceof net.minecraft.world.entity.LightningBolt)
                    && !(e instanceof net.minecraft.world.entity.Display)
                    && !(e instanceof com.axeliscore.combat.Jefe)               // los jefes suelen ser mucho más grandes que su caja
                    && !e.getType().builtInRegistryHolder().is(NUNCA);
            ESCONDIBLE.put(e.getType(), tipo);
        }
        if (!tipo || e.isCurrentlyGlowing() || mc.shouldEntityAppearGlowing(e) || e.hasCustomName() && e.isCustomNameVisible()) {
            return false;
        }
        //#if MC < 1.21.2
        if (e.noCulling) {
            return false;
        }
        //#else
        //$$ if (sinCaja(e)) {
        //$$     return false;
        //$$ }
        //#endif
        //#if MC >= 1.20.5
        //$$ if (e instanceof net.minecraft.world.entity.Leashable l && l.isLeashed()) {
        //$$     return false;
        //$$ }
        //#else
        if (e instanceof net.minecraft.world.entity.Mob m && m.isLeashed()) {
            return false;
        }
        //#endif
        if (e instanceof net.minecraft.world.entity.monster.Guardian g && g.hasActiveAttackTarget()) {
            return false;                   // su rayo llega hasta el jugador
        }
        return e.getBbWidth() < 8 && e.getBbHeight() < 8;
    }

    //#if MC >= 1.21.2
    //$$ private static java.lang.reflect.Method tapable;
    //$$ private static boolean sinTapable;
    //$$
    //$$ /** ¿Su dibujo se sale de su caja? (aquí ya no lo dice la criatura sino quien la dibuja) */
    //$$ private static boolean sinCaja(Entity e) {
    //$$     if (sinTapable) {
    //$$         return false;
    //$$     }
    //$$     try {
    //$$         if (tapable == null) {
    //$$             tapable = net.minecraft.client.renderer.entity.EntityRenderer.class.getDeclaredMethod("affectedByCulling", Entity.class);
    //$$             tapable.setAccessible(true);
    //$$         }
    //$$         return Boolean.FALSE.equals(tapable.invoke(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e), e));
    //$$     } catch (ReflectiveOperationException | RuntimeException ex) {
    //$$         sinTapable = true;
    //$$         return false;
    //$$     }
    //$$ }
    //#endif

    private static boolean sePuede(BlockEntity b) {
        Block k = b.getBlockState().getBlock();
        Boolean si = TAPABLE.get(k);
        if (si == null) {
            si = "minecraft".equals(BuiltInRegistries.BLOCK.getKey(k).getNamespace()) || b.getBlockState().is(SE_PUEDE);
            var r = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(b);
            // los que dibujan lejos de su bloque (faro, portal, bloque de estructura) y los que se mueven (pistón)
            //#if MC >= 26.1
            //$$ if (r == null || r.shouldRenderOffScreen()) {
            //#else
            if (r == null || r.shouldRenderOffScreen(b)) {
            //#endif
                si = false;
            }
            if (b instanceof net.minecraft.world.level.block.piston.PistonMovingBlockEntity) {
                si = false;
            }
            TAPABLE.put(k, si);
        }
        return si;
    }

    // ---------------------------------------------------------------- mirar

    private static final double[] PX = new double[512], PY = new double[512], PZ = new double[512];
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static LevelChunk trozo;
    private static int trozoX, trozoZ;

    private static void mirar(Dato d, double x, double y, double z, double x0, double y0, double z0, double x1, double y1, double z1) {
        long t0 = System.nanoTime();
        d.x = x;
        d.y = y;
        d.z = z;
        boolean tapado = !seVe(d, x, y, z, x0, y0, z0, x1, y1, z1);
        d.tapado = tapado;
        long t1 = System.nanoTime();
        gastado += t1 - t0;
        // cada uno a su ritmo, para que no caigan todos en el mismo cuadro
        d.proxima = t1 + (tapado ? 50 : 200) * MS + (System.identityHashCode(d) & 31) * MS;
    }

    private static boolean seVe(Dato d, double x, double y, double z, double x0, double y0, double z0, double x1, double y1, double z1) {
        if (x > x0 - 1 && x < x1 + 1 && y > y0 - 1 && y < y1 + 1 && z > z0 - 1 && z < z1 + 1) {
            return true;                    // encima de la cámara
        }
        double cx = (x0 + x1) / 2 - x, cy = (y0 + y1) / 2 - y, cz = (z0 + z1) / 2 - z;
        // de cerca se mira más fino: por un hueco de un bloque también se tiene que ver
        double fino = cx * cx + cy * cy + cz * cz < 24 * 24 ? 0.6 : 1.1;
        int nx = cuantos(x1 - x0, fino), ny = cuantos(y1 - y0, fino), nz = cuantos(z1 - z0, fino);
        int n = 0;
        PX[n] = (x0 + x1) / 2;
        PY[n] = (y0 + y1) / 2;
        PZ[n++] = (z0 + z1) / 2;
        // solo las caras de la caja que dan hacia la cámara
        int cara = x < x0 ? 0 : x > x1 ? nx : -1;
        if (cara >= 0) {
            for (int j = 0; j <= ny; j++) {
                for (int k = 0; k <= nz; k++) {
                    n = punto(n, cara, j, k, nx, ny, nz, x0, y0, z0, x1, y1, z1);
                }
            }
        }
        cara = y < y0 ? 0 : y > y1 ? ny : -1;
        if (cara >= 0) {
            for (int i = 0; i <= nx; i++) {
                for (int k = 0; k <= nz; k++) {
                    n = punto(n, i, cara, k, nx, ny, nz, x0, y0, z0, x1, y1, z1);
                }
            }
        }
        cara = z < z0 ? 0 : z > z1 ? nz : -1;
        if (cara >= 0) {
            for (int i = 0; i <= nx; i++) {
                for (int j = 0; j <= ny; j++) {
                    n = punto(n, i, j, cara, nx, ny, nz, x0, y0, z0, x1, y1, z1);
                }
            }
        }
        // primero el punto por el que se vio la vez pasada: casi siempre sigue libre y con uno basta
        int primero = d.punto < n ? d.punto : 0;
        int enterrados = 0;
        for (int q = 0; q < n; q++) {
            int i = q == 0 ? primero : q == primero ? 0 : q;
            if (macizo(piso(PX[i]), piso(PY[i]), piso(PZ[i]))) {
                enterrados++;               // ese punto cae dentro de la pared de al lado: no dice nada
                continue;
            }
            if (libre(x, y, z, PX[i], PY[i], PZ[i])) {
                d.punto = i;
                return true;
            }
        }
        return enterrados == n;             // metido en la pared: no se sabe, se dibuja
    }

    private static int cuantos(double largo, double fino) {
        return Math.max(1, Math.min(7, (int) Math.ceil(largo / fino)));
    }

    private static int punto(int n, int i, int j, int k, int nx, int ny, int nz, double x0, double y0, double z0, double x1, double y1, double z1) {
        if (n < PX.length) {
            PX[n] = x0 + (x1 - x0) * i / nx;
            PY[n] = y0 + (y1 - y0) * j / ny;
            PZ[n] = z0 + (z1 - z0) * k / nz;
            return n + 1;
        }
        return n;
    }

    private static int piso(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    /** ¿Se llega en línea recta de un punto al otro sin cruzar un bloque macizo? (No cuentan el bloque de salida ni el de llegada.) */
    private static boolean libre(double ax, double ay, double az, double bx, double by, double bz) {
        int x = piso(ax), y = piso(ay), z = piso(az), fx = piso(bx), fy = piso(by), fz = piso(bz);
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double ex = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx), ey = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy),
                ez = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double tx = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? x + 1 - ax : ax - x) * ex;
        double ty = dy == 0 ? Double.MAX_VALUE : (dy > 0 ? y + 1 - ay : ay - y) * ey;
        double tz = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? z + 1 - az : az - z) * ez;
        for (int paso = 0; paso < 700; paso++) {
            if (tx < ty && tx < tz) {
                if (tx > 1) {
                    return true;
                }
                x += sx;
                tx += ex;
            } else if (ty < tz) {
                if (ty > 1) {
                    return true;
                }
                y += sy;
                ty += ey;
            } else {
                if (tz > 1) {
                    return true;
                }
                z += sz;
                tz += ez;
            }
            if (x == fx && y == fy && z == fz) {
                return true;
            }
            if (macizo(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    /** ¿Es un bloque entero que no deja ver nada? (El vidrio, las hojas, las losas, las puertas... no cuentan.) */
    private static boolean macizo(int x, int y, int z) {
        int cx = x >> 4, cz = z >> 4;
        if (trozo == null || cx != trozoX || cz != trozoZ) {
            trozo = mundo.getChunk(cx, cz);
            trozoX = cx;
            trozoZ = cz;
        }
        LevelChunkSection[] pisos = trozo.getSections();
        int s = trozo.getSectionIndex(y);
        if (s < 0 || s >= pisos.length || pisos[s] == null || pisos[s].hasOnlyAir()) {
            return false;
        }
        BlockState e = pisos[s].getBlockState(x & 15, y & 15, z & 15);
        if (!e.canOcclude()) {
            return false;
        }
        //#if MC >= 1.21.2
        //$$ return e.isSolidRender();
        //#else
        return e.isSolidRender(mundo, POS.set(x, y, z));
        //#endif
    }
}
