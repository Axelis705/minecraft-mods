package com.axeliscore.fx.client;

import com.axeliscore.fx.Escena;
import com.axeliscore.luz.Luces;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.registry.CoreEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) Partículas propias del Core que brillan de verdad (se suman a la luz y se ven en la oscuridad), dibujadas dentro del mundo
 * por la marca {@link Escena}:
 * <ul>
 *   <li>{@link #LUZ} brillo suave con halo, {@link #FUEGO} llama que sube y titila, {@link #CHISPA} raya de luz que cae, rebota y se
 *   estira con la velocidad, {@link #DESTELLO} estrellita que gira, {@link #ONDA} anillo que se abre (en el suelo o de frente),
 *   {@link #RAYO} columna de luz, {@link #HUMO} bocanada suave que toma la luz del lugar;</li>
 *   <li>y el <b>resplandor</b> de lo que alumbra ({@link Luces#nivelDe}): una antorcha en la mano, algo en llamas o un blaze tienen un
 *   halo de luz de su color de noche y bajo tierra (las de fuego titilan).</li>
 * </ul>
 * Los efectos JSON las usan por nombre ("luz", "fuego_luz", "chispa_luz", "destello", "onda", "onda_suelo", "rayo", "humo_suave").
 */
public final class Brillos {
    public static final int LUZ = 0, CHISPA = 1, DESTELLO = 2, HUMO = 3, ONDA = 4, RAYO = 5, FUEGO = 6, ONDA_SUELO = 7;
    /**
     * (API 16) Raya de una bala: va de (x, y, z) a (x + vx, y + vy, z + vz) en {@code vida} ticks; {@code tam} es el ancho y {@code tam2}
     * el largo de la raya (no se mueve con la velocidad: la velocidad es el camino completo).
     */
    public static final int TRAZO = 8;
    private static final int MAX = 2500;

    /** Una partícula. */
    static final class P {
        int tipo, c1, c2, edad, vida, semilla;
        double x, y, z, ox, oy, oz, vx, vy, vz;
        float tam, tam2, brillo, rot, orot, vrot, grav, fric;
    }

    private static final List<P> PS = new ArrayList<>();
    /** Luces puestas en el mundo cerca de la cámara: {posición, fuerza, tipo, ¿bloque lleno?}. Se buscan cada segundo. */
    private static final List<long[]> FUENTES = new ArrayList<>();
    private static int vueltaFuentes;
    private static final int TIPO_FUEGO = 1, TIPO_ALMA = 2, TIPO_ROJO = 3, TIPO_MORADO = 4, TIPO_FRIO = 5;
    private static final java.util.Random R = new java.util.Random();
    private static Escena marca;
    private static boolean hayResplandor;
    private static long vacioDesde;
    /** Para las pruebas: partículas vivas y resplandores del último cuadro. */
    public static int ultimasParticulas, ultimosResplandores, ultimasFuentes;

    private Brillos() {
    }

    /** El tipo por nombre (en los efectos JSON); -1 si no es una de estas. */
    public static int tipo(String nombre) {
        return switch (nombre) {
            case "luz", "brillo_suave" -> LUZ;
            case "chispa_luz" -> CHISPA;
            case "destello" -> DESTELLO;
            case "humo_suave" -> HUMO;
            case "onda" -> ONDA;
            case "onda_suelo" -> ONDA_SUELO;
            case "rayo", "rayo_luz" -> RAYO;
            case "fuego_luz" -> FUEGO;
            case "trazo" -> TRAZO;
            default -> -1;
        };
    }

    /**
     * Agrega una partícula (solo en este cliente). Colores RGB (pasa de {@code c1} a {@code c2}), tamaño en bloques (pasa de {@code tam} a
     * {@code tam2}; en el rayo {@code tam2} es el alto), vida en ticks, gravedad (bloques/tick²), fricción (0..1, 1 = no frena) y brillo (0..2).
     */
    public static void add(int tipo, double x, double y, double z, double vx, double vy, double vz, int c1, int c2, float tam, float tam2, int vida,
                           float grav, float fric, float brillo) {
        if (PS.size() >= MAX) {
            PS.remove(0);
        }
        P p = new P();
        p.tipo = tipo;
        p.x = p.ox = x;
        p.y = p.oy = y;
        p.z = p.oz = z;
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.c1 = c1;
        p.c2 = c2;
        p.tam = tam;
        p.tam2 = tam2;
        p.vida = Math.max(1, vida);
        p.grav = grav;
        p.fric = fric;
        p.brillo = brillo;
        p.semilla = R.nextInt(1000);
        p.rot = p.orot = R.nextFloat() * 6.283F;
        p.vrot = (tipo == HUMO ? 0.04F : tipo == DESTELLO ? 0.12F : 0F) * (R.nextBoolean() ? 1 : -1);
        PS.add(p);
        asegurarMarca();
    }

    /** Cada tick del cliente: mueve las partículas y decide si hace falta la marca que dibuja. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            PS.clear();
            marca = null;
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        for (int i = PS.size() - 1; i >= 0; i--) {
            P p = PS.get(i);
            if (++p.edad >= p.vida) {
                PS.remove(i);
                continue;
            }
            p.ox = p.x;
            p.oy = p.y;
            p.oz = p.z;
            p.orot = p.rot;
            if (p.tipo == TRAZO) {
                continue;   // la raya no se mueve: se dibuja según su edad
            }
            p.vy -= p.grav;
            p.vx *= p.fric;
            p.vy *= p.fric;
            p.vz *= p.fric;
            double nx = p.x + p.vx, ny = p.y + p.vy, nz = p.z + p.vz;
            if (p.tipo == CHISPA && p.vy < 0 && solido(mc.level, nx, ny, nz)) {
                p.vy = -p.vy * 0.35;                      // rebota en el piso
                p.vx *= 0.55;
                p.vz *= 0.55;
                ny = p.y;
            }
            p.x = nx;
            p.y = ny;
            p.z = nz;
            p.rot += p.vrot;
        }
        if (++vueltaFuentes % 20 == 0) {
            buscarFuentes(mc);
        }
        // ¿hay algo que alumbre cerca? (para su resplandor)
        hayResplandor = !FUENTES.isEmpty();
        if (!hayResplandor && oscuridad(mc.level, BlockPos.containing(Draw.camPos())) > 0.08F) {
            Vec3 c = Draw.camPos();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e.distanceToSqr(c) < 32 * 32 && Luces.nivelDe(e) >= 7) {
                    hayResplandor = true;
                    break;
                }
            }
        }
        long now = com.axeliscore.plat.Reloj.ms();
        if (!PS.isEmpty() || hayResplandor) {
            vacioDesde = 0;
            asegurarMarca();
            if (marca != null && marca.position().distanceToSqr(Draw.camPos()) > 36) {
                Vec3 c = Draw.camPos();
                marca.moveTo(c.x, c.y, c.z, 0F, 0F);
            }
        } else if (marca != null) {
            if (vacioDesde == 0) {
                vacioDesde = now;
            } else if (now - vacioDesde > 3000) {
                if (!marca.isRemoved() && mc.level != null) {
                    mc.level.removeEntity(marca.getId(), Entity.RemovalReason.DISCARDED);
                }
                marca = null;
            }
        }
    }

    /** Las luces puestas en los bloques cercanos (antorchas, faroles, piedra luminosa...), sin los líquidos (la lava sería demasiado). */
    private static void buscarFuentes(Minecraft mc) {
        FUENTES.clear();
        ultimasFuentes = 0;
        Vec3 cam = Draw.camPos();
        if (oscuridad(mc.level, BlockPos.containing(cam)) < 0.08F) {
            return;
        }
        int cx = (int) Math.floor(cam.x) >> 4, cz = (int) Math.floor(cam.z) >> 4;
        List<long[]> todas = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!mc.level.hasChunk(cx + dx, cz + dz)) {
                    continue;
                }
                mc.level.getChunk(cx + dx, cz + dz).findBlockLightSources((pos, st) -> {
                    if (todas.size() >= 600 || !st.getFluidState().isEmpty()) {
                        return;
                    }
                    int em = st.getLightEmission();
                    if (em < 10 || st.getBlock() instanceof com.axeliscore.luz.LuzBlock || pos.distToCenterSqr(cam) > 28 * 28) {
                        return;
                    }
                    String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                    int tipo = id.contains("soul") ? TIPO_ALMA : id.contains("redstone") ? TIPO_ROJO
                            : id.contains("amethyst") || id.contains("crying") || id.contains("portal") ? TIPO_MORADO
                            : id.contains("sea_lantern") || id.contains("end_rod") || id.contains("beacon") || id.contains("conduit") ? TIPO_FRIO
                            : id.contains("torch") || id.contains("lantern") || id.contains("fire") || id.contains("candle") || id.contains("jack_o")
                            ? TIPO_FUEGO : 0;
                    todas.add(new long[] {pos.asLong(), em, tipo, st.canOcclude() ? 1 : 0});
                });
            }
        }
        todas.sort((a, b) -> Double.compare(BlockPos.of(a[0]).distToCenterSqr(cam), BlockPos.of(b[0]).distToCenterSqr(cam)));
        FUENTES.addAll(todas.subList(0, Math.min(64, todas.size())));
        ultimasFuentes = FUENTES.size();
    }

    private static boolean solido(Level l, double x, double y, double z) {
        BlockPos b = BlockPos.containing(x, y, z);
        return !l.getBlockState(b).getCollisionShape(l, b).isEmpty();
    }

    private static void asegurarMarca() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || marca != null && !marca.isRemoved() && marca.level() == mc.level) {
            return;
        }
        Vec3 c = Draw.camPos();
        Escena e = new Escena(CoreEntities.ESCENA.get(), mc.level);
        e.setId(1_999_997_001);
        e.moveTo(c.x, c.y, c.z, 0F, 0F);
        //#if MC >= 1.20.2
        //$$ mc.level.addEntity(e);
        //#else
        mc.level.putNonPlayerEntity(e.getId(), e);
        //#endif
        marca = e;
    }

    /** Qué tan oscuro está (0 = de día al aire libre; 1 = de noche o bajo tierra). */
    public static float oscuridad(Level level, BlockPos pos) {
        //#if MC >= 26.1
        //$$ long tod = Math.floorMod(level.getDefaultClockTime(), 24000L);      // (en 26.x el día lo lleva el reloj de la dimensión)
        //#else
        long tod = Math.floorMod(level.getDayTime(), 24000L);
        //#endif
        double c = Math.cos(((tod / 24000.0) - 0.25) * 2 * Math.PI);
        double day = 0.5 + 2 * Math.max(-0.25, Math.min(0.25, c));
        int skyDark = (int) ((1 - day) * 11 + level.getRainLevel(1F) * 3);
        int sky = level.getBrightness(LightLayer.SKY, pos) - skyDark;
        return Math.max(0F, Math.min(1F, (12 - sky) / 9F));
    }

    // ------------------------------------------------------------------ el dibujo de este cuadro

    /** Cuadritos listos: x, y, z, u, v, r, g, b, a, luz por esquina (4 esquinas por cuadrito), relativos a la marca. */
    public static final class Capa {
        float[] v = new float[320];
        int n;

        void add(double x, double y, double z, double u, double w, float r, float g, float b, float a, int luz) {
            if (n + 10 > v.length) {
                v = java.util.Arrays.copyOf(v, v.length * 2);
            }
            v[n++] = (float) x;
            v[n++] = (float) y;
            v[n++] = (float) z;
            v[n++] = (float) u;
            v[n++] = (float) w;
            v[n++] = r;
            v[n++] = g;
            v[n++] = b;
            v[n++] = a;
            v[n++] = luz;
        }
    }

    /** Todo lo de este cuadro, por textura. */
    public static final class Foto {
        final Capa luz = new Capa(), chispa = new Capa(), destello = new Capa(), onda = new Capa(), rayo = new Capa(), humo = new Capa();
    }

    private static final int FULL = 0xF000F0;

    static Foto foto(Escena e, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        Foto f = new Foto();
        Vec3 base = e.position();
        Vec3 cam = Draw.camPos();
        Quaternionf q = Draw.camRot();
        Vector3f cr = q.transform(new Vector3f(1, 0, 0)), cu = q.transform(new Vector3f(0, 1, 0));
        double time = (com.axeliscore.plat.Reloj.ms() % 3_600_000L) / 1000.0;
        // el humo de atrás hacia adelante (es transparente)
        List<P> humos = new ArrayList<>();
        for (P p : PS) {
            float t = Math.min(1F, (p.edad + pt) / p.vida);
            double x = p.ox + (p.x - p.ox) * pt - base.x, y = p.oy + (p.y - p.oy) * pt - base.y, z = p.oz + (p.z - p.oz) * pt - base.z;
            float[] col = mezcla(p.c1, p.c2, t);
            float rot = p.orot + (p.rot - p.orot) * pt;
            switch (p.tipo) {
                case LUZ -> {
                    float b = p.brillo * suave(0, 0.15F, t) * (1 - suave(0.55F, 1F, t));
                    frente(f.luz, x, y, z, lerp(p.tam, p.tam2, t), rot, col, b, cr, cu);
                }
                case FUEGO -> {
                    float flick = 0.8F + 0.2F * (float) Math.sin(time * 23 + p.semilla);
                    float b = p.brillo * (float) Math.pow(1 - t, 1.2) * suave(0, 0.1F, t) * flick;
                    frente(f.luz, x, y, z, lerp(p.tam, p.tam2, t), rot, col, b, cr, cu);
                }
                case DESTELLO -> {
                    float s = (float) Math.sin(Math.PI * t);
                    frente(f.destello, x, y, z, p.tam * (0.55F + 0.45F * s), rot, col, p.brillo * s, cr, cu);
                }
                case CHISPA -> chispa(f.chispa, p, x, y, z, base, cam, col, p.brillo * (1 - t * t), cr);
                case ONDA -> {
                    float b = p.brillo * (float) Math.pow(1 - t, 1.5);
                    frente(f.onda, x, y, z, lerp(p.tam, p.tam2, 1 - (1 - t) * (1 - t)), 0, col, b, cr, cu);
                }
                case ONDA_SUELO -> {
                    float b = p.brillo * (float) Math.pow(1 - t, 1.5);
                    suelo(f.onda, x, y, z, lerp(p.tam, p.tam2, 1 - (1 - t) * (1 - t)), col, b);
                }
                case RAYO -> rayo(f.rayo, x, y, z, base, cam, p.tam, p.tam2, col, p.brillo * (float) Math.pow(Math.sin(Math.PI * t), 0.7));
                case TRAZO -> trazo(f.chispa, p, x, y, z, base, cam, col, t);
                case HUMO -> humos.add(p);
                default -> {
                }
            }
        }
        humos.sort((a, b) -> Double.compare(dist2(b, cam), dist2(a, cam)));
        for (P p : humos) {
            float t = Math.min(1F, (p.edad + pt) / p.vida);
            double x = p.ox + (p.x - p.ox) * pt, y = p.oy + (p.y - p.oy) * pt, z = p.oz + (p.z - p.oz) * pt;
            int luz = luzEn(mc.level, x, y, z);
            float a = p.brillo * suave(0, 0.2F, t) * (1 - t);
            float[] col = mezcla(p.c1, p.c2, t);
            humo(f.humo, x - base.x, y - base.y, z - base.z, lerp(p.tam, p.tam2, t), p.orot + (p.rot - p.orot) * pt, col, a, luz, cr, cu);
        }
        resplandores(mc, f, base, cam, pt, time, cr, cu);
        ultimasParticulas = PS.size();
        return f;
    }

    /** El halo de luz de lo que alumbra (antorchas en la mano, cosas en llamas, blazes...) y de las luces puestas en el mundo. */
    private static void resplandores(Minecraft mc, Foto f, Vec3 base, Vec3 cam, float pt, double time, Vector3f cr, Vector3f cu) {
        int n = 0;
        if (hayResplandor) {
            float osc = oscuridad(mc.level, BlockPos.containing(cam));
            for (long[] fu : FUENTES) {
                BlockPos bp = BlockPos.of(fu[0]);
                int em = (int) fu[1], tipo = (int) fu[2];
                boolean lleno = fu[3] == 1;
                float[] col = switch (tipo) {
                    case TIPO_FUEGO -> new float[] {1F, 0.66F, 0.3F};
                    case TIPO_ALMA -> new float[] {0.45F, 0.85F, 1F};
                    case TIPO_ROJO -> new float[] {1F, 0.3F, 0.22F};
                    case TIPO_MORADO -> new float[] {0.8F, 0.5F, 1F};
                    case TIPO_FRIO -> new float[] {0.82F, 0.93F, 1F};
                    default -> new float[] {1F, 0.9F, 0.7F};
                };
                long sem = fu[0];
                float flick = tipo == TIPO_FUEGO || tipo == TIPO_ALMA
                        ? (float) (0.84 + 0.09 * Math.sin(time * 8.3 + (sem & 63)) + 0.07 * Math.sin(time * 21.1 + (sem >> 6 & 63))) : 1F;
                float b = (lleno ? 0.2F : 0.36F) * osc * em / 15F * flick;
                double d = Math.sqrt(bp.distToCenterSqr(cam));
                float lejos = (float) Math.max(0, 1 - Math.max(0, d - 16) / 12);  // se apagan suave a lo lejos
                double tam = lleno ? 2.0 : 0.6 + em * 0.05;
                frente(f.luz, bp.getX() + 0.5 - base.x, bp.getY() + (lleno ? 0.5 : 0.6) - base.y, bp.getZ() + 0.5 - base.z, (float) tam, 0, col,
                        b * lejos, cr, cu);
                n++;
            }
            for (Entity e : mc.level.entitiesForRendering()) {
                if (n >= 32) {
                    break;
                }
                if (e.distanceToSqr(cam) > 32 * 32 || e instanceof Escena) {
                    continue;
                }
                if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
                    continue;                              // la mía en primera persona taparía la vista
                }
                int lv = Luces.nivelDe(e);
                if (lv < 7) {
                    continue;
                }
                Vec3 p = e.getPosition(pt);
                float[] col = {1F, 0.93F, 0.75F};
                boolean fuego = e.isOnFire();
                if (e instanceof LivingEntity le) {
                    ItemStack main = le.getMainHandItem(), off = le.getOffhandItem();
                    boolean bajo = e.isUnderWater();
                    int a = Luces.nivelObjeto(main, bajo), b = Luces.nivelObjeto(off, bajo);
                    if (Math.max(a, b) >= lv - 1 && Math.max(a, b) > 0) {
                        ItemStack st = a >= b ? main : off;
                        HumanoidArm brazo = a >= b ? le.getMainArm() : le.getMainArm().getOpposite();
                        float yaw = net.minecraft.util.Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot);
                        double yr = Math.toRadians(yaw);
                        Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr)), fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
                        double lado = brazo == HumanoidArm.RIGHT ? 1 : -1;
                        p = p.add(0, e.getBbHeight() * 0.46, 0).add(right.scale(0.38 * lado * e.getBbWidth() / 0.6)).add(fwd.scale(0.22));
                        fuego = Luces.deFuego(st.getItem());
                        if (Luces.deAlma(st.getItem())) {
                            col = new float[] {0.45F, 0.85F, 1F};
                        } else if (fuego) {
                            col = new float[] {1F, 0.68F, 0.32F};
                        }
                    } else {
                        p = p.add(0, e.getBbHeight() * 0.5, 0);
                        col = new float[] {1F, 0.62F, 0.28F};
                    }
                } else if (e instanceof ItemEntity it) {
                    p = p.add(0, 0.3, 0);
                    fuego = Luces.deFuego(it.getItem().getItem());
                    col = Luces.deAlma(it.getItem().getItem()) ? new float[] {0.45F, 0.85F, 1F}
                            : fuego ? new float[] {1F, 0.68F, 0.32F} : col;
                } else {
                    p = p.add(0, e.getBbHeight() * 0.5, 0);
                    col = new float[] {1F, 0.62F, 0.28F};
                    fuego = true;
                }
                float flick = fuego ? (float) (0.82 + 0.1 * Math.sin(time * 9.1 + e.getId()) + 0.08 * Math.sin(time * 23.7 + e.getId() * 3)) : 1F;
                float b = 0.42F * osc * lv / 15F * flick;
                double tam = 0.4 + lv * 0.07;
                frente(f.luz, p.x - base.x, p.y - base.y, p.z - base.z, (float) tam, 0, col, b, cr, cu);
                frente(f.luz, p.x - base.x, p.y - base.y, p.z - base.z, (float) tam * 0.3F, 0, new float[] {1F, 0.95F, 0.85F}, b * 1.6F, cr, cu);
                n++;
            }
        }
        ultimosResplandores = n;
    }

    // ------------------------------------------------------------------ formas

    /** Cuadrito de frente a la cámara (girado {@code rot}); la fuerza va en el color (se suma). */
    private static void frente(Capa c, double x, double y, double z, float tam, float rot, float[] col, float b, Vector3f cr, Vector3f cu) {
        if (b <= 0.003F) {
            return;
        }
        float h = tam / 2;
        double cs = Math.cos(rot), sn = Math.sin(rot);
        double ax = (cr.x() * cs + cu.x() * sn) * h, ay = (cr.y() * cs + cu.y() * sn) * h, az = (cr.z() * cs + cu.z() * sn) * h;
        double bx = (-cr.x() * sn + cu.x() * cs) * h, by = (-cr.y() * sn + cu.y() * cs) * h, bz = (-cr.z() * sn + cu.z() * cs) * h;
        float k = Math.min(1F, b);
        float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
        c.add(x - ax - bx, y - ay - by, z - az - bz, 0, 1, r, g, bl, 1, FULL);
        c.add(x + ax - bx, y + ay - by, z + az - bz, 1, 1, r, g, bl, 1, FULL);
        c.add(x + ax + bx, y + ay + by, z + az + bz, 1, 0, r, g, bl, 1, FULL);
        c.add(x - ax + bx, y - ay + by, z - az + bz, 0, 0, r, g, bl, 1, FULL);
    }

    /** Anillo acostado en el suelo. */
    private static void suelo(Capa c, double x, double y, double z, float radio, float[] col, float b) {
        if (b <= 0.003F) {
            return;
        }
        float k = Math.min(1F, b);
        float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
        c.add(x - radio, y, z - radio, 0, 0, r, g, bl, 1, FULL);
        c.add(x - radio, y, z + radio, 0, 1, r, g, bl, 1, FULL);
        c.add(x + radio, y, z + radio, 1, 1, r, g, bl, 1, FULL);
        c.add(x + radio, y, z - radio, 1, 0, r, g, bl, 1, FULL);
    }

    /** Raya de luz estirada hacia donde se mueve (vista desde la cámara). */
    private static void chispa(Capa c, P p, double x, double y, double z, Vec3 base, Vec3 cam, float[] col, float b, Vector3f cr) {
        if (b <= 0.003F) {
            return;
        }
        double wx = x + base.x, wy = y + base.y, wz = z + base.z;
        double dx = wx - cam.x, dy = wy - cam.y, dz = wz - cam.z;
        double dl = Math.max(1e-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
        dx /= dl;
        dy /= dl;
        dz /= dl;
        double vx = p.vx, vy = p.vy, vz = p.vz;
        double dot = vx * dx + vy * dy + vz * dz;
        double px = vx - dx * dot, py = vy - dy * dot, pz = vz - dz * dot;
        double pl = Math.sqrt(px * px + py * py + pz * pz);
        double ax, ay, az;
        if (pl < 1e-4) {
            ax = cr.x();
            ay = cr.y();
            az = cr.z();
        } else {
            ax = px / pl;
            ay = py / pl;
            az = pz / pl;
        }
        double sx = ay * dz - az * dy, sy = az * dx - ax * dz, sz = ax * dy - ay * dx;
        double largo = p.tam + Math.sqrt(vx * vx + vy * vy + vz * vz) * 2.2, ancho = p.tam * 0.32;
        double hx = ax * largo / 2, hy = ay * largo / 2, hz = az * largo / 2, wsx = sx * ancho / 2, wsy = sy * ancho / 2, wsz = sz * ancho / 2;
        float k = Math.min(1F, b);
        float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
        // la punta (u = 1) va hacia adelante
        c.add(x - hx - wsx, y - hy - wsy, z - hz - wsz, 0, 1, r, g, bl, 1, FULL);
        c.add(x + hx - wsx, y + hy - wsy, z + hz - wsz, 1, 1, r, g, bl, 1, FULL);
        c.add(x + hx + wsx, y + hy + wsy, z + hz + wsz, 1, 0, r, g, bl, 1, FULL);
        c.add(x - hx + wsx, y - hy + wsy, z - hz + wsz, 0, 0, r, g, bl, 1, FULL);
    }

    /** (API 16) La raya de una bala: un pedazo de largo {@code tam2} que corre por el camino y se apaga al llegar. */
    private static void trazo(Capa c, P p, double x, double y, double z, Vec3 base, Vec3 cam, float[] col, float t) {
        double len = Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
        if (len < 1e-3) {
            return;
        }
        double dx = p.vx / len, dy = p.vy / len, dz = p.vz / len;
        // la cabeza corre de 0 a 1.25 del camino; la cola va tam2 atrás (sin pasar del inicio ni del final)
        double cab = Math.min(len, len * t * 1.25 + 0.6), col0 = Math.max(0, cab - p.tam2);
        if (cab - col0 < 1e-3) {
            return;
        }
        double ax = x + dx * col0, ay = y + dy * col0, az = z + dz * col0;
        double bx = x + dx * cab, by = y + dy * cab, bz = z + dz * cab;
        double mx = (ax + bx) / 2 + base.x - cam.x, my = (ay + by) / 2 + base.y - cam.y, mz = (az + bz) / 2 + base.z - cam.z;
        double ml = Math.max(1e-4, Math.sqrt(mx * mx + my * my + mz * mz));
        // de lado: perpendicular al camino y a la vista
        double sx = dy * mz / ml - dz * my / ml, sy = dz * mx / ml - dx * mz / ml, sz = dx * my / ml - dy * mx / ml;
        double sl = Math.max(1e-4, Math.sqrt(sx * sx + sy * sy + sz * sz));
        double w = p.tam / 2;
        sx = sx / sl * w;
        sy = sy / sl * w;
        sz = sz / sl * w;
        float k = Math.min(1F, p.brillo * (1 - t * t));
        if (k <= 0.003F) {
            return;
        }
        float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
        c.add(ax - sx, ay - sy, az - sz, 0, 1, r, g, bl, 1, FULL);
        c.add(bx - sx, by - sy, bz - sz, 1, 1, r, g, bl, 1, FULL);
        c.add(bx + sx, by + sy, bz + sz, 1, 0, r, g, bl, 1, FULL);
        c.add(ax + sx, ay + sy, az + sz, 0, 0, r, g, bl, 1, FULL);
    }

    /** Columna de luz parada, siempre de frente a la cámara (gira solo de lado). */
    private static void rayo(Capa c, double x, double y, double z, Vec3 base, Vec3 cam, float ancho, float alto, float[] col, float b) {
        if (b <= 0.003F) {
            return;
        }
        double dx = x + base.x - cam.x, dz = z + base.z - cam.z;
        double l = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        double sx = -dz / l * ancho / 2, sz = dx / l * ancho / 2;
        float k = Math.min(1F, b);
        float r = col[0] * k, g = col[1] * k, bl = col[2] * k;
        c.add(x - sx, y, z - sz, 0, 1, r, g, bl, 1, FULL);
        c.add(x + sx, y, z + sz, 1, 1, r, g, bl, 1, FULL);
        c.add(x + sx, y + alto, z + sz, 1, 0, r, g, bl, 1, FULL);
        c.add(x - sx, y + alto, z - sz, 0, 0, r, g, bl, 1, FULL);
    }

    /** Bocanada de humo (transparente, con la luz del lugar). */
    private static void humo(Capa c, double x, double y, double z, float tam, float rot, float[] col, float a, int luz, Vector3f cr, Vector3f cu) {
        if (a <= 0.005F) {
            return;
        }
        float h = tam / 2;
        double cs = Math.cos(rot), sn = Math.sin(rot);
        double ax = (cr.x() * cs + cu.x() * sn) * h, ay = (cr.y() * cs + cu.y() * sn) * h, az = (cr.z() * cs + cu.z() * sn) * h;
        double bx = (-cr.x() * sn + cu.x() * cs) * h, by = (-cr.y() * sn + cu.y() * cs) * h, bz = (-cr.z() * sn + cu.z() * cs) * h;
        float al = Math.min(1F, a);
        c.add(x - ax - bx, y - ay - by, z - az - bz, 0, 1, col[0], col[1], col[2], al, luz);
        c.add(x + ax - bx, y + ay - by, z + az - bz, 1, 1, col[0], col[1], col[2], al, luz);
        c.add(x + ax + bx, y + ay + by, z + az + bz, 1, 0, col[0], col[1], col[2], al, luz);
        c.add(x - ax + bx, y - ay + by, z - az + bz, 0, 0, col[0], col[1], col[2], al, luz);
    }

    private static int luzEn(Level l, double x, double y, double z) {
        return LevelRenderer.getLightColor(l, BlockPos.containing(x, y, z));
    }

    private static double dist2(P p, Vec3 c) {
        double dx = p.x - c.x, dy = p.y - c.y, dz = p.z - c.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static float[] mezcla(int a, int b, float t) {
        float ar = ((a >> 16) & 255) / 255F, ag = ((a >> 8) & 255) / 255F, ab = (a & 255) / 255F;
        float br = ((b >> 16) & 255) / 255F, bg = ((b >> 8) & 255) / 255F, bb = (b & 255) / 255F;
        return new float[] {ar + (br - ar) * t, ag + (bg - ag) * t, ab + (bb - ab) * t};
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float suave(float a, float b, float x) {
        float k = Math.max(0F, Math.min(1F, (x - a) / (b - a)));
        return k * k * (3 - 2 * k);
    }
}
