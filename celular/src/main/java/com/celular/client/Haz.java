package com.celular.client;

import com.celular.CelularReg;
import com.celular.HazEntity;
import com.celular.PhoneUse;
import com.celular.plat.client.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * El haz de luz de las linternas (la mía y la de los demás), dibujado dentro del mundo:
 * <ul>
 *   <li><b>círculo de luz</b> sobre los bloques donde apuntas: se "proyecta" como una lámpara de verdad sobre cada cara de bloque que
 *   toca (pisos, paredes, escalones), con centro más fuerte, orilla suave y sombras (lo que queda detrás de otro bloque no se ilumina).
 *   Es más fuerte cerca y más débil lejos, y depende de qué tan de frente le llega la luz;</li>
 *   <li><b>cono de luz</b> en el aire, que se ve más con lluvia y casi nada de día; el mío casi no se ve en primera persona;</li>
 *   <li><b>polvito</b> flotando dentro del haz;</li>
 *   <li><b>brillo del celular</b>: un puntito de luz en el celular de los demás que encandila si te apuntan a la cara.</li>
 * </ul>
 * Cada tick se calcula qué caras toca cada linterna (con sombras); cada cuadro se arma el dibujo con la posición exacta de la cabeza.
 * Lo dibuja {@link HazRenderer} a través de una marca invisible ({@link HazEntity}) que vive solo en este cliente.
 */
public final class Haz {
    private Haz() {
    }

    static final double RANGO = 28.0;
    /** Apertura del círculo de luz (mitad del ángulo) y del cono que se ve en el aire. */
    static final double TAN_SPOT = Math.tan(Math.toRadians(21));
    static final double TAN_HAZ = Math.tan(Math.toRadians(15));
    private static final int MAX_CARAS = 640, MAX_LUCES = 6;
    /** Color de la luz (blanco un poco cálido, como el LED de un celular). */
    private static final float TR = 1.0F, TG = 0.965F, TB = 0.91F;

    /** Una linterna vista en este tick. */
    static final class Luz {
        int id;
        long desde;
        float oscuro;
        /** Desde dónde y hacia dónde alumbraba la última vez que se calculó (si no se movió, no se vuelve a calcular). */
        Vec3 antesO = Vec3.ZERO, antesD = Vec3.ZERO;
        int edad;
        /** Caras que toca: 4 esquinas (x, y, z), la normal y qué tan oscuro está ahí = 16 números por cara. */
        final List<double[]> caras = new ArrayList<>();
    }

    private static final Map<Integer, Luz> LUCES = new HashMap<>();
    private static HazEntity marca;
    private static long vacioDesde;
    /** Para las pruebas: haces y caras iluminadas del último cuadro. */
    static int ultimosHaces, ultimasCaras;

    static {
        HazEntity.tickCliente = Haz::tick;
    }

    // ------------------------------------------------------------------ cada cuadro / cada tick

    /** Cada cuadro (desde {@link Flash#frame}): si alguien alumbra cerca, que exista la marca que dibuja. */
    static void frame(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (!LUCES.isEmpty() || hayAlguna(mc) || LetrasMundo.hay(mc)) {
            asegurarMarca(mc);
        }
    }

    private static boolean hayAlguna(Minecraft mc) {
        for (Player p : mc.level.players()) {
            if (encendida(mc, p) && p.distanceToSqr(mc.player) < 72 * 72) {
                return true;
            }
        }
        return false;
    }

    /** ¿Este jugador tiene la linterna prendida? (la mía la sé sin esperar al servidor). */
    static boolean encendida(Minecraft mc, Player p) {
        if (p.isSpectator()) {
            return false;
        }
        if (p == mc.player) {
            Object sc = ClientHooks.screen();
            return Flash.on && ClientHooks.hasPhone() && !(sc instanceof PhoneScreen) && !(sc instanceof CameraScreen);
        }
        return PhoneUse.get(p.getMainHandItem()) == PhoneUse.FLASH || PhoneUse.get(p.getOffhandItem()) == PhoneUse.FLASH;
    }

    private static void asegurarMarca(Minecraft mc) {
        Vec3 c = Draw.camPos();
        if (marca != null && !marca.isRemoved() && marca.level() == mc.level) {
            if (marca.position().distanceToSqr(c) < 40 * 40) {
                return;
            }
            quitarMarca(mc);                               // me teletransporté: la de antes quedó lejos y ahí ya no se mueve
        }
        HazEntity e = new HazEntity(CelularReg.HAZ.get(), mc.level);
        e.setId(1_999_998_001);
        e.moveTo(c.x, c.y, c.z, 0F, 0F);
        //#if MC >= 1.20.2
        //$$ mc.level.addEntity(e);
        //#else
        mc.level.putNonPlayerEntity(e.getId(), e);
        //#endif
        marca = e;
        vacioDesde = 0;
    }

    private static void quitarMarca(Minecraft mc) {
        if (marca != null) {
            if (mc.level != null && !marca.isRemoved()) {
                mc.level.removeEntity(marca.getId(), Entity.RemovalReason.DISCARDED);
            }
            marca = null;
        }
    }

    /** Salió del mundo. */
    static void reset() {
        LUCES.clear();
        LetrasMundo.reset();
        marca = null;
        vacioDesde = 0;
    }

    /** Cada tick (lo llama la marca): qué linternas hay y qué caras de bloques toca cada una. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || marca == null) {
            return;
        }
        Vec3 cam = Draw.camPos();
        if (marca.position().distanceToSqr(cam) > 36) {
            marca.moveTo(cam.x, cam.y, cam.z, 0F, 0F);   // la marca acompaña a la cámara (y no se dibuja "lejos")
        }
        List<Player> cerca = new ArrayList<>();
        for (Player p : mc.level.players()) {
            if (encendida(mc, p) && p.distanceToSqr(cam.x, cam.y, cam.z) < 72 * 72) {
                cerca.add(p);
            }
        }
        cerca.sort((a, b) -> Double.compare(a.distanceToSqr(cam.x, cam.y, cam.z), b.distanceToSqr(cam.x, cam.y, cam.z)));
        Set<Integer> vistos = new HashSet<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < Math.min(MAX_LUCES, cerca.size()); i++) {
            Player p = cerca.get(i);
            Luz l = LUCES.computeIfAbsent(p.getId(), k -> {
                Luz n = new Luz();
                n.id = k;
                n.desde = now;
                return n;
            });
            vistos.add(p.getId());
            calcular(mc.level, p, l, i < 3 ? MAX_CARAS : MAX_CARAS / 3);
        }
        LUCES.keySet().removeIf(k -> !vistos.contains(k));
        if (LUCES.isEmpty() && !LetrasMundo.hay(mc)) {
            if (vacioDesde == 0) {
                vacioDesde = now;
            } else if (now - vacioDesde > 3000) {
                quitarMarca(mc);
            }
        } else {
            vacioDesde = 0;
        }
    }

    /**
     * Qué caras de bloques ilumina el cono, desde el celular hasta donde llega (las que miran hacia la luz y no quedan detrás de otro
     * bloque). Va por rebanadas, de cerca a lejos: si son demasiadas, las que faltan son las del fondo.
     */
    private static void calcular(net.minecraft.client.multiplayer.ClientLevel level, Player p, Luz l, int max) {
        Vec3 d = p.getViewVector(1F), o = origen(p, d, 1F);
        if (l.edad++ % 5 != 0 && l.antesO.distanceToSqr(o) < 1e-4 && l.antesD.distanceToSqr(d) < 1e-5) {
            return;                                        // quieto: lo mismo de antes (se revisa cada tanto por si cambió un bloque)
        }
        l.antesO = o;
        l.antesD = d;
        l.caras.clear();
        HitResult hit = level.clip(new ClipContext(o, o.add(d.scale(RANGO)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double largo = Math.min(24, hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(o) + 5 : RANGO);
        Vec3[] b = base(d);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        it.unimi.dsi.fastutil.longs.LongOpenHashSet vistos = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        l.oscuro = 0;
        for (double s = 0.6; s <= largo; s += 0.8) {
            Vec3 c = o.add(d.scale(s));
            float osc = oscuridad(level, BlockPos.containing(c));
            l.oscuro = Math.max(l.oscuro, osc);
            if (osc < 0.02F) {
                continue;
            }
            double r = s * TAN_SPOT * 1.1 + 0.8;
            int n = (int) Math.ceil(r / 0.8);
            for (int i = -n; i <= n; i++) {
                for (int j = -n; j <= n; j++) {
                    double u = i * 0.8, w = j * 0.8;
                    if (u * u + w * w > r * r) {
                        continue;
                    }
                    m.set(Math.floor(c.x + b[0].x * u + b[1].x * w), Math.floor(c.y + b[0].y * u + b[1].y * w), Math.floor(c.z + b[0].z * u + b[1].z * w));
                    if (!vistos.add(m.asLong())) {
                        continue;
                    }
                    BlockState st = level.getBlockState(m);
                    if (st.isAir() || !st.canOcclude()) {
                        continue;                          // aire, hojas, vidrio, flores: la luz pasa o no se nota
                    }
                    VoxelShape sh = st.getCollisionShape(level, m);
                    if (sh.isEmpty()) {
                        continue;
                    }
                    for (AABB q : sh.toAabbs()) {
                        for (Direction dir : Direction.values()) {
                            double[] f = cara(m, q, dir);
                            if (f == null || !(alumbrada(level, p, o, d, m, q, dir, f))) {
                                continue;
                            }
                            f[15] = osc;
                            l.caras.add(f);
                            if (l.caras.size() >= max) {
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    /** De dónde sale la luz: del celular en la mano, no de los ojos (un poco abajo y al lado de la mano que lo tiene). */
    private static Vec3 origen(Player p, Vec3 d, float pt) {
        Vec3[] b = base(d);
        return p.getEyePosition(pt).add(b[0].scale(0.26 * lado(p))).add(b[1].scale(-0.2));
    }

    /** 1 = el celular está en la mano derecha; -1 = en la izquierda. */
    private static double lado(Player p) {
        boolean principal = PhoneUse.get(p.getMainHandItem()) == PhoneUse.FLASH || p == Minecraft.getInstance().player
                && p.getMainHandItem().getItem() instanceof com.celular.PhoneItem;
        if (!principal && PhoneUse.get(p.getOffhandItem()) != PhoneUse.FLASH && !(p.getOffhandItem().getItem() instanceof com.celular.PhoneItem)) {
            return 0.35;                                   // lo trae en el bolsillo: la luz sale del pecho
        }
        return (principal ? p.getMainArm() : p.getMainArm().getOpposite()) == HumanoidArm.RIGHT ? 1 : -1;
    }

    /** Las 4 esquinas de una cara de la caja (en el mundo) y su normal. */
    private static double[] cara(BlockPos m, AABB b, Direction dir) {
        double ax = m.getX() + b.minX, bx = m.getX() + b.maxX, ay = m.getY() + b.minY, by = m.getY() + b.maxY, az = m.getZ() + b.minZ,
                bz = m.getZ() + b.maxZ;
        double e = 0.003;                                   // un pelito afuera (si no, parpadea con el bloque)
        double[] f = new double[16];
        switch (dir) {
            case UP -> set(f, ax, by + e, az, ax, by + e, bz, bx, by + e, bz, bx, by + e, az);
            case DOWN -> set(f, ax, ay - e, az, bx, ay - e, az, bx, ay - e, bz, ax, ay - e, bz);
            case NORTH -> set(f, ax, ay, az - e, ax, by, az - e, bx, by, az - e, bx, ay, az - e);
            case SOUTH -> set(f, ax, ay, bz + e, bx, ay, bz + e, bx, by, bz + e, ax, by, bz + e);
            case WEST -> set(f, ax - e, ay, az, ax - e, ay, bz, ax - e, by, bz, ax - e, by, az);
            default -> set(f, bx + e, ay, az, bx + e, by, az, bx + e, by, bz, bx + e, ay, bz);
        }
        f[12] = dir.getStepX();
        f[13] = dir.getStepY();
        f[14] = dir.getStepZ();
        return f;
    }

    private static void set(double[] f, double... v) {
        System.arraycopy(v, 0, f, 0, 12);
    }

    /** ¿Le llega la luz a esta cara? Mira hacia la linterna, está dentro del cono, no la tapa el vecino ni otro bloque en el camino. */
    private static boolean alumbrada(Level level, Player p, Vec3 o, Vec3 d, BlockPos m, AABB b, Direction dir, double[] f) {
        double cx = (f[0] + f[6]) / 2, cy = (f[1] + f[7]) / 2, cz = (f[2] + f[8]) / 2;
        double vx = cx - o.x, vy = cy - o.y, vz = cz - o.z;
        if (f[12] * -vx + f[13] * -vy + f[14] * -vz <= 0.05) {
            return false;                                  // la cara mira hacia el otro lado
        }
        double t = vx * d.x + vy * d.y + vz * d.z;
        if (t < 0.4) {
            return false;
        }
        double lx = vx - d.x * t, ly = vy - d.y * t, lz = vz - d.z * t;
        if (Math.sqrt(lx * lx + ly * ly + lz * lz) > t * TAN_SPOT * 1.25 + 0.75) {
            return false;                                  // fuera del cono
        }
        if (enOrilla(b, dir) && tapada(level, m, dir)) {
            return false;                                  // pegada a otro bloque lleno: no se ve
        }
        // sombra: ¿algo se atraviesa entre la linterna y la cara?
        Vec3 meta = new Vec3(cx + f[12] * 0.06, cy + f[13] * 0.06, cz + f[14] * 0.06);
        BlockHitResult h = level.clip(new ClipContext(o, meta, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return h.getType() != HitResult.Type.BLOCK || h.getBlockPos().equals(m) || h.getLocation().distanceToSqr(meta) < 0.01;
    }

    private static boolean enOrilla(AABB b, Direction dir) {
        return switch (dir) {
            case UP -> b.maxY >= 0.999;
            case DOWN -> b.minY <= 0.001;
            case NORTH -> b.minZ <= 0.001;
            case SOUTH -> b.maxZ >= 0.999;
            case WEST -> b.minX <= 0.001;
            default -> b.maxX >= 0.999;
        };
    }

    /** ¿El vecino de ese lado tapa toda la cara? */
    private static boolean tapada(Level level, BlockPos m, Direction dir) {
        BlockPos n = m.relative(dir);
        VoxelShape ns = level.getBlockState(n).getCollisionShape(level, n);
        if (ns.isEmpty()) {
            return false;
        }
        for (AABB a : ns.toAabbs()) {
            boolean toca = switch (dir) {
                case UP -> a.minY <= 0.001;
                case DOWN -> a.maxY >= 0.999;
                case NORTH -> a.maxZ >= 0.999;
                case SOUTH -> a.minZ <= 0.001;
                case WEST -> a.maxX >= 0.999;
                default -> a.minX <= 0.001;
            };
            boolean llena = switch (dir.getAxis()) {
                case Y -> a.minX <= 0.001 && a.maxX >= 0.999 && a.minZ <= 0.001 && a.maxZ >= 0.999;
                case Z -> a.minX <= 0.001 && a.maxX >= 0.999 && a.minY <= 0.001 && a.maxY >= 0.999;
                default -> a.minZ <= 0.001 && a.maxZ >= 0.999 && a.minY <= 0.001 && a.maxY >= 0.999;
            };
            if (toca && llena) {
                return true;
            }
        }
        return false;
    }

    /**
     * Qué tan oscuro está ahí para la linterna (0 = de día al aire libre, la linterna casi no se nota; 1 = de noche o bajo tierra). Se
     * usa la luz del cielo menos lo que la oscurece la hora (el "oscurecimiento del cielo" del cliente no se actualiza solo).
     */
    static float oscuridad(net.minecraft.client.multiplayer.ClientLevel level, BlockPos pos) {
        long tod = Math.floorMod(WeatherApp.dayTime(level), 24000L);
        double c = Math.cos(((tod / 24000.0) - 0.25) * 2 * Math.PI);
        double day = 0.5 + 2 * Math.max(-0.25, Math.min(0.25, c));
        float lluvia = level.getRainLevel(1F);
        int skyDark = (int) ((1 - day) * 11 + lluvia * 3);
        int sky = level.getBrightness(LightLayer.SKY, pos) - skyDark;
        return Math.max(0F, Math.min(1F, (12 - sky) / 9F));
    }

    // ------------------------------------------------------------------ el dibujo de este cuadro

    /** Cuadritos listos para dibujar: x, y, z, u, v, r, g, b por esquina (4 esquinas por cuadrito), ya relativos a la marca. */
    static final class Capa {
        float[] v = new float[256];
        int n;

        void add(double x, double y, double z, double u, double w, float i) {
            if (n + 8 > v.length) {
                v = java.util.Arrays.copyOf(v, v.length * 2);
            }
            float k = Math.max(0F, Math.min(1F, i));
            v[n++] = (float) x;
            v[n++] = (float) y;
            v[n++] = (float) z;
            v[n++] = (float) u;
            v[n++] = (float) w;
            v[n++] = TR * k;
            v[n++] = TG * k;
            v[n++] = TB * k;
        }

        int quads() {
            return n / 32;
        }
    }

    /** Todo lo de este cuadro. */
    static final class Foto {
        final Capa spot = new Capa(), cono = new Capa(), motas = new Capa(), halo = new Capa();
        List<LetrasMundo.Lote> letras = List.of();
    }

    /** Arma el dibujo de este cuadro (lo pide el renderizador de la marca). */
    static Foto foto(HazEntity e, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        Foto f = new Foto();
        Vec3 base = e.getPosition(pt);
        f.letras = LetrasMundo.foto(mc, base, pt);
        if (LUCES.isEmpty()) {
            ultimosHaces = ultimasCaras = 0;
            return f.letras.isEmpty() ? null : f;
        }
        Vec3 cam = Draw.camPos();
        float oscCam = oscuridad(mc.level, BlockPos.containing(cam));
        float lluvia = mc.level.getRainLevel(pt);
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        Quaternionf q = Draw.camRot();
        Vector3f cr = q.transform(new Vector3f(1, 0, 0)), cu = q.transform(new Vector3f(0, 1, 0));
        long now = System.currentTimeMillis();
        int haces = 0, caras = 0;
        for (Luz l : LUCES.values()) {
            if (!(mc.level.getEntity(l.id) instanceof Player p)) {
                continue;
            }
            boolean mia = p == mc.player && mc.options.getCameraType().isFirstPerson();
            Vec3 o = p.getEyePosition(pt), d = p.getViewVector(pt);
            Vec3 sale = origen(p, d, pt);
            Vec3 lente = lente(p, o, d, pt, mia);
            HitResult hit = mc.level.clip(new ClipContext(o, o.add(d.scale(RANGO)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 fin = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : o.add(d.scale(RANGO));
            // al prender: luz, nada, luz (como el HUD)
            long t = now - l.desde;
            float prende = t < 70 ? 0.9F : t < 140 ? 0.2F : t < 200 ? 1F : t < 320 ? 0.85F : 1F;
            caras += spot(f.spot, l, sale, d, base, prende);
            cono(f.cono, lente, fin, base, cam, oscCam, lluvia, prende, mia, time, hit.getType() == HitResult.Type.BLOCK);
            motas(f.motas, l.id, lente, fin, base, oscCam, prende, mia, time, cr, cu);
            if (!mia) {
                halo(f.halo, lente, d, base, cam, oscCam, prende, cr, cu);
            }
            haces++;
        }
        ultimosHaces = haces;
        ultimasCaras = caras;
        return haces == 0 && f.letras.isEmpty() ? null : f;
    }

    /** Dónde está la luz del celular: en la mano estirada (para los demás o en tercera persona) o abajo a un lado (en primera persona). */
    private static Vec3 lente(Player p, Vec3 o, Vec3 d, float pt, boolean mia) {
        Vec3[] b = base(d);
        double lado = lado(p);
        if (mia) {
            return o.add(d.scale(0.45)).add(b[0].scale(0.3 * lado)).add(b[1].scale(-0.26));
        }
        double yr = Math.toRadians(net.minecraft.util.Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
        Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
        return p.getPosition(pt).add(0, p.isCrouching() ? 1.05 : 1.31, 0).add(right.scale(0.31 * lado)).add(d.scale(0.6)).add(b[1].scale(0.33));
    }

    /** Dos direcciones perpendiculares a d (derecha y arriba de quien mira hacia d). */
    private static Vec3[] base(Vec3 d) {
        Vec3 ref = Math.abs(d.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = d.cross(ref).normalize();
        Vec3 w = u.cross(d).normalize();
        return new Vec3[] {u, w};
    }

    private static float suave(double a, double b, double x) {
        double k = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return (float) (k * k * (3 - 2 * k));
    }

    /** El círculo de luz sobre las caras de los bloques (cada cara en 4 pedacitos, para que el círculo quede redondo). */
    private static int spot(Capa c, Luz l, Vec3 o, Vec3 d, Vec3 base, float prende) {
        if (l.caras.isEmpty() || l.oscuro < 0.02F) {
            return 0;
        }
        Vec3[] b = base(d);
        Vec3 u = b[0], w = b[1];
        double[] p = new double[27];
        double[] uv = new double[27];
        int n = 0;
        for (double[] f : l.caras) {
            // qué tan de frente le llega la luz a la cara
            double cx = (f[0] + f[6]) / 2 - o.x, cy = (f[1] + f[7]) / 2 - o.y, cz = (f[2] + f[8]) / 2 - o.z;
            double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
            double cos = -(f[12] * cx + f[13] * cy + f[14] * cz) / len;
            if (cos <= 0) {
                continue;
            }
            float k0 = 0.8F * (float) f[15] * prende;
            // 9 puntos: las esquinas, los medios y el centro
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    double a = i / 2.0, bb = j / 2.0;
                    int q = (i * 3 + j) * 3;
                    for (int k = 0; k < 3; k++) {
                        double e0 = f[k] + (f[9 + k] - f[k]) * a, e1 = f[3 + k] + (f[6 + k] - f[3 + k]) * a;
                        p[q + k] = e0 + (e1 - e0) * bb;
                    }
                    // proyección de la lámpara: dónde cae el punto en el círculo de luz
                    double vx = p[q] - o.x, vy = p[q + 1] - o.y, vz = p[q + 2] - o.z;
                    double t = vx * d.x + vy * d.y + vz * d.z;
                    if (t < 0.25) {
                        uv[q] = 0.002;
                        uv[q + 1] = 0.002;
                        uv[q + 2] = 0;
                        continue;
                    }
                    double lx = vx - d.x * t, ly = vy - d.y * t, lz = vz - d.z * t;
                    double s = t * TAN_SPOT;
                    uv[q] = clamp01(0.5 + 0.5 * (lx * u.x + ly * u.y + lz * u.z) / s);
                    uv[q + 1] = clamp01(0.5 + 0.5 * (lx * w.x + ly * w.y + lz * w.z) / s);
                    // más débil lejos (como una linterna de verdad) y si le llega de lado
                    uv[q + 2] = k0 * Math.sqrt(cos) / (1 + (t / 9) * (t / 9));
                }
            }
            int paso = len > 11 ? 2 : 1;                   // lejos basta la cara entera
            for (int i = 0; i < 2; i += paso) {
                for (int j = 0; j < 2; j += paso) {
                    int a = (i * 3 + j) * 3, bq = ((i + paso) * 3 + j) * 3, cq = ((i + paso) * 3 + j + paso) * 3, dq = (i * 3 + j + paso) * 3;
                    for (int q : new int[] {a, dq, cq, bq}) {
                        c.add(p[q] - base.x, p[q + 1] - base.y, p[q + 2] - base.z, uv[q], uv[q + 1], (float) uv[q + 2]);
                    }
                }
            }
            n++;
        }
        return n;
    }

    private static double clamp01(double v) {
        return Math.max(0.002, Math.min(0.998, v));
    }

    /** El cono de luz en el aire: dos conos (uno ancho y suave, otro angosto y más fuerte), más brillantes donde se ven de frente. */
    private static void cono(Capa c, Vec3 lente, Vec3 fin, Vec3 base, Vec3 cam, float osc, float lluvia, float prende, boolean mia, double time,
                             boolean pega) {
        Vec3 axis = fin.subtract(lente);
        double largo = axis.length();
        if (largo < 0.3 || osc < 0.02F) {
            return;
        }
        Vec3 a = axis.scale(1 / largo);
        Vec3[] b = base(a);
        double s0 = mia ? 0.8 : 0.06;
        double[] marcas = {s0, s0 + 0.35, s0 + 1.0, 2.5, 4.5, 7, 10, 14, 19, 24};
        List<Double> ss = new ArrayList<>();
        for (double s : marcas) {
            if (s >= s0 && s < largo - 0.05 && (ss.isEmpty() || s > ss.get(ss.size() - 1) + 0.1)) {
                ss.add(s);
            }
        }
        ss.add(largo);
        if (ss.size() < 2) {
            return;
        }
        float k = 0.17F * osc * (1 + 0.8F * lluvia) * prende * (mia ? 0.6F : 1F);
        int lados = 16;
        for (int capa = 0; capa < 2; capa++) {
            double ancho = capa == 0 ? 1.0 : 0.42;
            float fuerza = capa == 0 ? k : k * 1.15F;
            for (int i = 0; i + 1 < ss.size(); i++) {
                for (int j = 0; j < lados; j++) {
                    double[][] q = new double[4][];
                    int[][] idx = {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}};
                    for (int v = 0; v < 4; v++) {
                        double s = ss.get(idx[v][0]);
                        double ang = idx[v][1] * Math.PI * 2 / lados;
                        double r = (0.05 + s * TAN_HAZ) * ancho;
                        double nx = b[0].x * Math.cos(ang) + b[1].x * Math.sin(ang), ny = b[0].y * Math.cos(ang) + b[1].y * Math.sin(ang),
                                nz = b[0].z * Math.cos(ang) + b[1].z * Math.sin(ang);
                        double x = lente.x + a.x * s + nx * r, y = lente.y + a.y * s + ny * r, z = lente.z + a.z * s + nz * r;
                        double tx = cam.x - x, ty = cam.y - y, tz = cam.z - z;
                        double dist = Math.sqrt(tx * tx + ty * ty + tz * tz);
                        double vista = Math.pow(Math.abs((nx * tx + ny * ty + nz * tz) / Math.max(1e-4, dist)), 1.5);
                        // sale suave de la mano (si no, cerca del celular parecía un rayo láser)
                        float entra = mia ? suave(s0, s0 + 1.5, s) : capa == 0 ? suave(0, 1.2, s) : suave(0.3, 2.2, s);
                        // cerca de la superficie que alumbra se apaga un poquito (ahí manda el círculo de luz)
                        float sale = pega ? 1F - 0.4F * suave(largo - 1.2, largo, s) : 1F - suave(largo * 0.6, largo, s);
                        double cae = 1 / (1 + 0.08 * s + 0.003 * s * s);
                        float cerca = suave(0.2, 2.2, dist);
                        q[v] = new double[] {x, y, z, idx[v][1] * 3.0 / lados, s * 0.07 - time * 0.03,
                                fuerza * vista * entra * sale * cae * cerca};
                    }
                    for (double[] v : q) {
                        c.add(v[0] - base.x, v[1] - base.y, v[2] - base.z, v[3], v[4], (float) v[5]);
                    }
                }
            }
        }
    }

    /** Polvito que flota dentro del haz (solo se ve donde le da la luz). */
    private static void motas(Capa c, int seed, Vec3 lente, Vec3 fin, Vec3 base, float osc, float prende, boolean mia, double time, Vector3f cr,
                              Vector3f cu) {
        Vec3 axis = fin.subtract(lente);
        double largo = axis.length();
        if (largo < 1.2 || osc < 0.05F) {
            return;
        }
        Vec3 a = axis.scale(1 / largo);
        Vec3[] b = base(a);
        int n = mia ? 30 : 18;
        double hasta = Math.min(largo - 0.3, 9);
        for (int i = 0; i < n; i++) {
            double h1 = hash(seed, i, 1), h2 = hash(seed, i, 2), h3 = hash(seed, i, 3), h4 = hash(seed, i, 4), h5 = hash(seed, i, 5);
            double s = 1.0 + h1 * (hasta - 1.0) + Math.sin(time * 0.25 * (0.5 + h2) + h3 * 6.283) * 0.35;
            if (s < 0.8 || s > largo - 0.2) {
                continue;
            }
            double ang = h4 * 6.283 + time * 0.15 * (h2 - 0.5);
            double rad = Math.sqrt(h5) * (0.03 + s * TAN_HAZ) * 0.85;
            double x = lente.x + a.x * s + (b[0].x * Math.cos(ang) + b[1].x * Math.sin(ang)) * rad;
            double y = lente.y + a.y * s + (b[0].y * Math.cos(ang) + b[1].y * Math.sin(ang)) * rad + Math.sin(time * 0.4 + h1 * 6) * 0.04;
            double z = lente.z + a.z * s + (b[0].z * Math.cos(ang) + b[1].z * Math.sin(ang)) * rad;
            float brillo = (float) ((0.55 + 0.45 * Math.sin(time * (1.5 + h3 * 2) + h4 * 6)) / (1 + 0.12 * s)) * 0.9F * osc * prende;
            double tam = 0.016 + 0.014 * h2;
            mirando(c, x - base.x, y - base.y, z - base.z, tam, brillo, cr, cu);
        }
    }

    /** El brillo del celular: chiquito siempre; grande y fuerte si te apunta a la cara (encandila). */
    private static void halo(Capa c, Vec3 lente, Vec3 d, Vec3 base, Vec3 cam, float osc, float prende, Vector3f cr, Vector3f cu) {
        Vec3 to = cam.subtract(lente);
        double dist = to.length();
        if (dist < 0.3) {
            return;
        }
        double de = Math.max(0, d.dot(to.scale(1 / dist)));
        double enc = Math.pow(de, 14);
        float vis = Math.max(0.25F, osc) * prende;
        double tam = 0.12 + 1.5 * enc * Math.min(1, 6 / Math.max(1, dist) + 0.4);
        mirando(c, lente.x - base.x, lente.y - base.y, lente.z - base.z, tam, (float) ((0.35 + 1.1 * enc) * vis), cr, cu);
    }

    /** Un cuadrito de frente a la cámara. */
    private static void mirando(Capa c, double x, double y, double z, double tam, float brillo, Vector3f cr, Vector3f cu) {
        double rx = cr.x() * tam, ry = cr.y() * tam, rz = cr.z() * tam, ux = cu.x() * tam, uy = cu.y() * tam, uz = cu.z() * tam;
        c.add(x - rx - ux, y - ry - uy, z - rz - uz, 0, 1, brillo);
        c.add(x + rx - ux, y + ry - uy, z + rz - uz, 1, 1, brillo);
        c.add(x + rx + ux, y + ry + uy, z + rz + uz, 1, 0, brillo);
        c.add(x - rx + ux, y - ry + uy, z - rz + uz, 0, 0, brillo);
    }

    private static double hash(int seed, int i, int k) {
        double v = Math.sin(seed * 12.9898 + i * 78.233 + k * 37.719) * 43758.5453;
        return v - Math.floor(v);
    }
}
