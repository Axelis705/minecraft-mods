package com.aldeanosvivos.client;

import com.aldeanosvivos.Escondidas;
import com.aldeanosvivos.Golem;
import com.aldeanosvivos.Horizonte;
import com.aldeanosvivos.Pruebas;
import com.aldeanosvivos.Registro;
import com.aldeanosvivos.plat.Tipos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.1
//$$ import net.minecraft.world.entity.animal.golem.IronGolem;
//#else
import net.minecraft.world.entity.animal.IronGolem;
//#endif

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.aldeanosvivos.client.Fotos.check;
import static com.aldeanosvivos.client.Fotos.cmd;
import static com.aldeanosvivos.client.Fotos.foto;
import static com.aldeanosvivos.client.Fotos.fotoSinHud;
import static com.aldeanosvivos.client.Fotos.hasta;
import static com.aldeanosvivos.client.Fotos.paso;
import static com.aldeanosvivos.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static int encontradosAntes, lanzadosAntes, encontradosJugador, terminadosAntes, encontradosMarca, cargadosAntes, bajadosAntes;
    private static final List<Mob> NINOS = new ArrayList<>();
    private static Mob buscador;

    private static void camara(CameraType t) {
        Minecraft.getInstance().options.setCameraType(t);
    }

    /** La entidad como la ve el cliente (con su posición de este momento), si está; si no, la que se pasó. */
    private static Entity cliente(Entity e) {
        Entity c = Minecraft.getInstance().level.getEntity(e.getId());
        return c != null ? c : e;
    }

    /**
     * Pone la cámara (al jugador, volando para que no caiga) a {@code dist} bloques de un punto del piso, del lado {@code lado} (grados),
     * mirando a {@code mira} bloques sobre ese punto (la cara, o entre dos caras).
     */
    private static void camaraA(Vec3 pie, double mira, double dist, double lado, double alto) {
        double a = Math.toRadians(lado);
        double x = pie.x - Math.sin(a) * dist, z = pie.z + Math.cos(a) * dist, y = pie.y + alto;
        Vec3 ojo = new Vec3(x, y + 1.62, z), cara = new Vec3(pie.x, pie.y + mira, pie.z);
        Vec3 d = cara.subtract(ojo);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        if (alto > 0.05) {
            volar();
        } else {
            aterrizar();
        }
        cmd(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    /** Pone la cámara a {@code dist} bloques de la entidad, del lado {@code lado} (grados), mirándola a la cara. */
    private static void mirarA(Entity e, double dist, double lado, double alto) {
        camaraA(e.position(), e.getBbHeight() * 0.8, dist, lado, alto);
    }

    /**
     * Como {@link #camaraA}, pero busca un lado desde donde se vea de verdad: la cámara no puede quedar dentro de un bloque (sale negra)
     * ni con una casa, un árbol o pasto alto entre ella y lo que se quiere ver.
     */
    private static void libreA(Vec3 pie, double mira, double dist, double lado, double alto, String que, Entity... ver) {
        // primero, un lugar donde todo se vea bien; si no hay, uno donde al menos se vea lo importante (nunca dentro de un bloque)
        for (int vuelta = 0; vuelta < 2; vuelta++) {
            for (double d : new double[]{dist, dist + 0.8}) {
                for (int k = 0; k < 12; k++) {
                    double l = lado + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 30;
                    double a = Math.toRadians(l);
                    double x = pie.x - Math.sin(a) * d, z = pie.z + Math.cos(a) * d, y = pie.y + alto;
                    Vec3 ojo = new Vec3(x, y + 1.62, z), cara = new Vec3(pie.x, pie.y + mira, pie.z);
                    if (!lugarLibre(ojo, y) || !seVe(ojo, cara)) {
                        continue;
                    }
                    if (vuelta == 0 && (tapado(ojo, cara, ver) || estorba(ojo, ver) || !globosSeVen(ojo, ver))) {
                        continue;
                    }
                    Fotos.log("cámara libre a " + (int) l + "° de " + que + (vuelta == 0 ? "" : " (sin revisar globos ni niños cerca)"));
                    camaraA(pie, mira, d, l, alto);
                    return;
                }
            }
        }
        Fotos.log("no encontré un lado libre para " + que + ": se usa el pedido");
        camaraA(pie, mira, dist, lado, alto);
    }

    /** ¿La cámara (el jugador entero, de los pies a los ojos) cabe ahí sin estar dentro de un bloque? */
    private static boolean lugarLibre(Vec3 ojo, double y) {
        Minecraft mc = Minecraft.getInstance();
        for (double h : new double[]{0.2, 1.0, 1.62}) {
            BlockPos b = BlockPos.containing(ojo.x, y + h, ojo.z);
            if (!mc.level.getBlockState(b).getShape(mc.level, b).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** ¿Ningún bloque entre los dos puntos? */
    private static boolean seVe(Vec3 ojo, Vec3 punto) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level.clip(new ClipContext(ojo, punto, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player)).getType()
                == HitResult.Type.MISS;
    }

    /** ¿Se ven enteros los globitos de los que se quieren ver? (un niño junto a una pared tiene medio globo dentro de ella) */
    private static boolean globosSeVen(Vec3 ojo, Entity... ver) {
        for (Entity v : ver) {
            if (!(v instanceof Mob m) || !m.isBaby()) {
                continue;
            }
            Vec3 globo = v.position().add(0, v.getBbHeight() + 0.42, 0);
            Vec3 d = globo.subtract(ojo);
            double n = Math.sqrt(d.x * d.x + d.z * d.z);
            if (n < 0.01) {
                continue;
            }
            Vec3 lado = new Vec3(-d.z / n * 1.0, 0, d.x / n * 1.0);
            if (!seVe(ojo, globo.add(lado)) || !seVe(ojo, globo.subtract(lado))) {
                return false;
            }
        }
        return true;
    }

    /** ¿Hay otra criatura muy cerca de la cámara? (saldría enorme, tapando media foto) */
    private static boolean estorba(Vec3 ojo, Entity... ver) {
        Minecraft mc = Minecraft.getInstance();
        for (Entity o : mc.level.getEntitiesOfClass(Mob.class, new AABB(ojo, ojo).inflate(2.2, 3, 2.2))) {
            boolean es = false;
            for (Entity v : ver) {
                es |= v != null && v.getId() == o.getId();
            }
            double dx = o.getX() - ojo.x, dz = o.getZ() - ojo.z;
            if (!es && dx * dx + dz * dz < 2.2 * 2.2) {
                return true;
            }
        }
        return false;
    }

    /** ¿Hay otra criatura (un niño que pasa, el golem) entre la cámara y lo que se quiere ver? */
    private static boolean tapado(Vec3 ojo, Vec3 cara, Entity... ver) {
        Minecraft mc = Minecraft.getInstance();
        for (Entity o : mc.level.getEntitiesOfClass(Mob.class, new AABB(ojo, cara).inflate(1))) {
            boolean es = false;
            for (Entity v : ver) {
                es |= v != null && v.getId() == o.getId();
            }
            if (!es && o.getBoundingBox().inflate(0.15).clip(ojo, cara).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private static void mirarLibre(Entity e, double dist, double lado, double alto) {
        Entity t = cliente(e);
        libreA(t.position(), t.getBbHeight() * 0.8, dist, lado, alto, t.getName().getString(), t);
    }

    /**
     * La cámara de frente a un niño, del lado donde está el jugador (que lo acaba de encontrar o al que le dio algo), mirando a {@code mira}
     * bloques sobre sus pies: con la mira baja el niño y su globito quedan arriba del centro y no los tapan los letreros de abajo.
     */
    private static void deFrente(Entity e, double dist, double mira, double alto) {
        Minecraft mc = Minecraft.getInstance();
        Entity t = cliente(e);
        double vx = mc.player.getX() - t.getX(), vz = mc.player.getZ() - t.getZ();
        double lado = vx * vx + vz * vz < 0.01 ? t.getYRot() : Math.toDegrees(Math.atan2(-vx, vz));
        libreA(t.position(), mira, dist, lado, alto, t.getName().getString(), t);
    }

    /** La cámara de lado a dos (por ejemplo el que busca y el que encontró), lo bastante lejos para que salgan los dos con sus globitos. */
    private static void mirarDos(Entity a, Entity b, double dist, double alto) {
        Entity ca = cliente(a), cb = cliente(b);
        Vec3 medio = ca.position().add(cb.position()).scale(0.5);
        double dx = cb.getX() - ca.getX(), dz = cb.getZ() - ca.getZ(), sep = Math.sqrt(dx * dx + dz * dz);
        double lado = sep < 0.01 ? 180 : Math.toDegrees(Math.atan2(dz, dx));
        libreA(medio, 0.95, Math.max(dist, sep * 0.6 + 1.6), lado, alto, "los dos", ca, cb);
    }

    /** Gira la cámara (sin moverla) hacia una entidad: un poco arriba de su cabeza, para que también entre su globito. */
    private static void mirarHacia(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 d = new Vec3(e.getX(), e.getY() + e.getBbHeight() + 0.15, e.getZ()).subtract(mc.player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        mc.player.setYRot(yaw);
        mc.player.setXRot(Math.max(pitch, 4F)); // (un niño siempre queda abajo de los ojos: nunca mirar al cielo)
        mc.player.setYHeadRot(yaw);
    }

    /** El niño (aldeano bebé) más cerca del jugador, en el piso a su altura (no uno que va saltando por un techo). */
    private static Mob ninoCerca() {
        Minecraft mc = Minecraft.getInstance();
        Mob mejor = null;
        for (Mob m : mc.level.getEntitiesOfClass(Mob.class, mc.player.getBoundingBox().inflate(10),
                x -> x.isBaby() && Math.abs(x.getY() - mc.player.getY()) < 1.2 && mc.player.hasLineOfSight(x))) {
            if (mejor == null || m.distanceToSqr(mc.player) < mejor.distanceToSqr(mc.player)) {
                mejor = m;
            }
        }
        return mejor;
    }

    private static void volar() {
        Minecraft mc = Minecraft.getInstance();
        mc.player.getAbilities().flying = true;
        mc.player.onUpdateAbilities();
        // (si está parado en el piso, en el siguiente tick el juego le quita el vuelo antes de que llegue el tp y luego se cae:
        // un empujoncito hacia arriba y ya no toca el piso)
        Vec3 v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(v.x, 0.03, v.z);
        mc.player.setOnGround(false);
    }

    private static void aterrizar() {
        Minecraft mc = Minecraft.getInstance();
        mc.player.getAbilities().flying = false;
        mc.player.onUpdateAbilities();
    }

    /** Clic derecho a una entidad, como el jugador (en 1.20.1 "en un punto", que es lo que dispara el evento del mod). */
    private static void clicDerecho(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        EntityHitResult hit = new EntityHitResult(e, e.position().add(0, e.getBbHeight() * 0.6, 0));
        //#if MC >= 26.1
        //$$ mc.gameMode.interact(mc.player, e, hit, InteractionHand.MAIN_HAND);
        //#else
        mc.gameMode.interactAt(mc.player, e, hit, InteractionHand.MAIN_HAND);
        //#endif
    }

    /** La cámara de lado al golem, un poco abajo: el niño que avienta se ve en el aire contra el cielo. */
    private static void camaraGolem() {
        Minecraft mc = Minecraft.getInstance();
        for (IronGolem g : mc.level.getEntitiesOfClass(IronGolem.class, mc.player.getBoundingBox().inflate(16))) {
            mirarA(g, 5.4, 25, 0.3);
        }
    }

    /** De lado al golem que carga a un niño (un poco de frente), mirando a la altura de sus manos. */
    private static void camaraGolemLado() {
        Minecraft mc = Minecraft.getInstance();
        for (IronGolem g : mc.level.getEntitiesOfClass(IronGolem.class, mc.player.getBoundingBox().inflate(16))) {
            double a = Math.toRadians(g.getYRot());
            Vec3 medio = g.position().add(-Math.sin(a) * 0.8, 0, Math.cos(a) * 0.8);
            camaraA(medio, 2.3, 7.0, g.getYRot() + 70, 0.4);
        }
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2500, () -> {
            Pruebas.activa = true; // que nada empiece solo mientras se arma cada escena
            Fotos.reglas();
            cmd("weather clear");
            cmd("gamemode creative @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -16 " + Y + " -16 16 " + (Y + 10) + " 16 air");
            // la orilla: un barranco de 5 de alto con un estanque abajo (al poniente)
            cmd("fill 0 " + Y + " -5 7 " + (Y + 3) + " 5 stone");
            cmd("fill 0 " + (Y + 4) + " -5 7 " + (Y + 4) + " 5 grass_block");
            cmd("fill -9 " + (Y - 1) + " -6 -1 " + (Y - 1) + " 6 water");
            cmd("setblock 3 " + (Y + 5) + " 3 poppy");
            cmd("setblock 5 " + (Y + 5) + " -2 dandelion");
            cmd("setblock 2 " + (Y + 5) + " -3 cornflower");
            cmd("time set 12100");
            cmd("tp @p 5.5 " + (Y + 5) + " 0.5 90 0");
        });
        paso("sentarlos", 1500, () -> srv((l, p) -> {
            l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, -20, 20, Y + 12, 20)).forEach(Entity::discard);
            Mob papa = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, -0.5, false);
            Mob hijo = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, 0.5, true);
            Mob abuela = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, 2.5, false);
            long hasta = l.getGameTime() + 6000;
            boolean a = Horizonte.sentar(papa, new Horizonte.Lugar(new BlockPos(0, Y + 5, -1), Direction.WEST), hasta);
            boolean b = Horizonte.sentar(hijo, new Horizonte.Lugar(new BlockPos(0, Y + 5, 0), Direction.WEST), hasta);
            boolean c = Horizonte.sentar(abuela, new Horizonte.Lugar(new BlockPos(0, Y + 5, 2), Direction.WEST), hasta);
            check(a && b && c, "se sentaron en la orilla (" + a + b + c + ")");
        }));
        fotoSinHud("01_atardecer_de_espaldas", 2500, () -> {
            volar();
            cmd("tp @p 4.5 " + (Y + 5) + " 0.6 90 4");
        });
        fotoSinHud("02_orilla_de_frente", 1800, () -> {
            volar();
            cmd("tp @p -5.5 " + (Y + 3) + " 0.5 -90 -12");
        });
        fotoSinHud("03_orilla_de_lado", 1800, () -> {
            volar();
            cmd("tp @p -3.5 " + (Y + 5) + " 6.5 209 16");
        });
        paso("revisar sentados", 300, () -> srv((l, p) -> {
            List<Mob> s = l.getEntitiesOfClass(Mob.class, new AABB(-3, Y, -4, 3, Y + 8, 5), Entity::isPassenger);
            check(s.size() == 3, "siguen sentados mirando el horizonte (" + s.size() + ")");
        }));
        // en el llano (sin orillas cerca) se sientan en el pasto con las piernas estiradas, de frente al sol que se pone
        paso("pasto", 1500, () -> {
            cmd("fill 9 " + Y + " -24 28 " + (Y + 6) + " -6 air");
            srv((l, p) -> {
                Mob a = Pruebas.nuevo(l, Tipos.VILLAGER, 18.5, Y, -14.5, false);
                Mob n = Pruebas.nuevo(l, Tipos.VILLAGER, 18.5, Y, -16.5, true);
                long hasta = l.getGameTime() + 6000;
                Horizonte.Lugar la = Horizonte.buscar(l, a, true);
                boolean ok1 = la != null && la.suelo() && Horizonte.sentar(a, la, hasta);
                Horizonte.Lugar ln = Horizonte.buscar(l, n, true);
                boolean ok2 = ln != null && ln.suelo() && Horizonte.sentar(n, ln, hasta);
                check(ok1 && ok2, "se sentaron en el pasto (" + la + ", " + ln + ")");
            });
        });
        fotoSinHud("03b_sentados_en_el_pasto", 1500, () -> {
            Mob a = null;
            for (Mob m : mc.level.getEntitiesOfClass(Mob.class, new AABB(8, Y - 1, -26, 30, Y + 3, -4), Entity::isPassenger)) {
                a = m;
            }
            if (a != null) {
                camaraA(a.position(), 0.5, 4.6, 40, 0.1);
            }
        });

        // las escondidas entre niños, en un patio con casitas, pacas de paja, un árbol y flores
        paso("patio", 2000, () -> {
            srv((l, p) -> l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, -20, 20, Y + 12, 20)).forEach(Entity::discard));
            cmd("time set 6000");
            cmd("fill -10 " + Y + " 22 12 " + (Y + 8) + " 44 air");
            cmd("fill -10 " + (Y - 1) + " 22 12 " + (Y - 1) + " 44 grass_block");
            cmd("fill 4 " + Y + " 27 6 " + (Y + 2) + " 29 oak_planks");
            cmd("fill 4 " + (Y + 3) + " 27 6 " + (Y + 3) + " 29 spruce_slab");
            cmd("fill -6 " + Y + " 31 -4 " + (Y + 2) + " 33 cobblestone");
            cmd("fill -6 " + (Y + 3) + " 31 -4 " + (Y + 3) + " 33 oak_slab");
            cmd("fill 1 " + Y + " 36 2 " + (Y + 1) + " 36 hay_block");
            cmd("setblock -2 " + Y + " 24 hay_block");
            cmd("fill 7 " + Y + " 35 7 " + (Y + 3) + " 35 oak_log");
            cmd("fill 5 " + (Y + 3) + " 33 9 " + (Y + 5) + " 37 oak_leaves[persistent=true] replace air");
            cmd("fill -8 " + Y + " 26 -6 " + Y + " 28 tall_grass replace air");
            cmd("fill 8 " + Y + " 25 10 " + Y + " 26 poppy replace air");
            cmd("fill -3 " + Y + " 37 -1 " + Y + " 39 oxeye_daisy replace air");
            volar();
            cmd("tp @p 0.5 " + (Y + 7) + " 21.5 0 35");
        });
        paso("ninos", 1500, () -> srv((l, p) -> {
            NINOS.clear();
            buscador = Pruebas.nuevo(l, Tipos.VILLAGER, 0.5, Y, 31.5, true);
            for (int i = 0; i < 4; i++) {
                NINOS.add(Pruebas.nuevo(l, Tipos.VILLAGER, -0.5 + i * 0.6, Y, 30.5, true));
            }
        }));
        paso("a jugar", 2800, () -> srv((l, p) -> {
            Escondidas.contar = 200;
            encontradosAntes = Escondidas.encontradosTotal;
            boolean ok = Escondidas.empezar(l, buscador, NINOS, null);
            check(ok, "los niños empezaron a jugar a las escondidas");
        }));
        // (la cámara un poco alta: los que corren a esconderse pasan por abajo y no tapan al que cuenta)
        fotoSinHud("04_cuenta", 900, () -> mirarLibre(buscador, 2.4, 200, 1.0));
        paso("esperar que se escondan", 7500, () -> {
            volar();
            cmd("tp @p 0.5 " + (Y + 9) + " 19.5 0 38");
        });
        fotoSinHud("05_escondidos", 900, () -> {
        });
        paso("revisar escondidos", 200, () -> srv((l, p) -> {
            int lejos = 0;
            for (Mob n : NINOS) {
                if (n.distanceToSqr(buscador) > 9) {
                    lejos++;
                }
            }
            check(lejos >= 2, "se escondieron lejos del que cuenta (" + lejos + ")");
        }));
        // (el primero a veces lo encuentra antes, mientras se toma la foto de arriba: se espera al siguiente, para tomarla en el momento)
        paso("marca", 0, () -> encontradosMarca = Escondidas.encontradosTotal);
        hasta("encontrar a uno", 40000, () -> Escondidas.encontradosTotal > encontradosMarca);
        // el que busca y el que encontró, de lado: "¡Te encontré!" y "¡Ay, me encontraste!"
        fotoSinHud("06_te_encontre", 150, () -> {
            Entity n = mc.level.getEntity(Escondidas.ultimoEncontrado);
            if (n != null) {
                mirarDos(buscador, n, 3.0, 0.9);
            } else {
                mirarLibre(buscador, 3.4, 150, 0.9);
            }
        });
        hasta("todos", 60000, () -> Escondidas.encontradosTotal >= encontradosAntes + NINOS.size());
        // el que buscaba, con su «¡Los encontré a todos!»
        fotoSinHud("07_los_encontro_a_todos", 300, () -> mirarLibre(buscador, 2.8, 180, 0.6));
        paso("revisar juego", 300, () -> check(Escondidas.encontradosTotal >= encontradosAntes + NINOS.size(),
                "el que buscaba los encontró a todos (" + (Escondidas.encontradosTotal - encontradosAntes) + ")"));

        // ahora juega el jugador: agachado, mano vacía, clic derecho a un niño
        // (junto al niño: el servidor no deja hacer clic a algo a más de 6 bloques)
        paso("invitar", 1500, () -> {
            cmd("clear @p");
            mirarA(NINOS.get(0), 2.2, 180, 0);
            mc.options.keyShift.setDown(true);
        });
        paso("clic al nino", 350, () -> {
            Entity n = mc.level.getEntity(NINOS.get(0).getId());
            if (n != null) {
                clicDerecho(n);
            }
            mc.options.keyShift.setDown(false);
        });
        foto("08_tu_cuentas", 0, () -> deFrente(NINOS.get(0), 3.0, 0.2, 0.1));
        paso("revisar invitacion", 200, () -> check(Escondidas.juegos() == 1, "el niño invitó a jugar (" + Escondidas.juegos() + " juego)"));
        paso("contar", 10500, () -> {
            encontradosJugador = Escondidas.encontradosTotal;
            terminadosAntes = Escondidas.terminados;
        });
        // el jugador los busca: va junto a cada uno (a menos de 3.4 bloques y viéndolo, lo encontró)
        // (juegan todos los niños libres de cerca: también el que buscaba antes)
        for (int i = 0; i < 6; i++) {
            final int k = i;
            paso("buscar " + k, 250, () -> srv((l, p) -> {
                for (Mob n : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(30, 6, 30), Escondidas::escondido)) {
                    Vec3 v = n.position().add(n.getLookAngle().multiply(1.6, 0, 1.6));
                    p.teleportTo(v.x, n.getY(), v.z);
                    return; // uno por paso
                }
            }));
            hasta("encontrado " + k, 5000, () -> Escondidas.encontradosDelJugador() >= k + 1 || Escondidas.terminados > terminadosAntes);
            if (i == 0) {
                // recién encontrado el primero: se le ve con su globito (y abajo, cuántos llevas y cuánto tiempo queda)
                // (la cámara da un pasito atrás y lo mira de frente: el niño, su globito encima y abajo el letrero)
                foto("09_me_encontraste", 100, () -> {
                    Entity n = mc.level.getEntity(Escondidas.ultimoEncontrado);
                    if (n != null) {
                        deFrente(n, 3.2, 0.2, 0.1);
                    } else if (ninoCerca() != null) {
                        mirarHacia(ninoCerca());
                    }
                });
            }
        }
        // al encontrar al último: "¡Ganaste!", y el niño más cercano te avienta tu regalo
        hasta("fin del juego", 15000, () -> Escondidas.terminados > terminadosAntes);
        // el niño que te da el regalo, de frente, con su "¡Toma, es para ti!"
        foto("10_regalo", 60, () -> {
            Entity n = mc.level.getEntity(Escondidas.ultimoRegalo);
            if (n != null) {
                deFrente(n, 3.2, 0.2, 0.1);
            } else if (ninoCerca() != null) {
                mirarHacia(ninoCerca());
            }
        });
        // el regalo vuela hacia el jugador y casi siempre lo recoge solo: se busca en el suelo o en su inventario
        hasta("regalo", 9000, () -> !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                mc.player.getBoundingBox().inflate(16), e -> e.getItem().is(Registro.CORONA.get())).isEmpty()
                || mc.player.getInventory().contains(new net.minecraft.world.item.ItemStack(Registro.CORONA.get())));
        paso("ponerse la corona", 1500, () -> {
            boolean tiene = mc.player.getInventory().contains(new net.minecraft.world.item.ItemStack(Registro.CORONA.get()))
                    || !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, mc.player.getBoundingBox().inflate(16),
                    e -> e.getItem().is(Registro.CORONA.get())).isEmpty();
            cmd("kill @e[type=item]");
            cmd("clear @p");
            cmd("item replace entity @p armor.head with aldeanos_vivos:corona_flores");
            check(tiene, "los niños regalaron la corona de flores al encontrarlos a todos");
        });
        fotoSinHud("11_corona", 1500, () -> {
            cmd("tp @p 0.5 " + Y + " 26.5 180 10");
            camara(CameraType.THIRD_PERSON_FRONT);
        });
        paso("camara normal", 300, () -> camara(CameraType.FIRST_PERSON));
        paso("revisar corona", 300, () -> srv((l, p) -> check(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
                .is(Registro.CORONA.get()), "la corona de flores en la cabeza")));

        // el golem juega con los niños y regala flores
        paso("golem", 1800, () -> {
            // (en el mundo plano salen slimes: el golem los persigue y deja de jugar, como debe ser; para la prueba, fuera)
            Fotos.sinSlimes(); // (sin /kill: los partiría en slimes chicos)
            srv((l, p) -> l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, 15, 20, Y + 12, 50)).forEach(Entity::discard));
            cmd("fill -10 " + Y + " -40 10 " + (Y + 8) + " -20 air");
            cmd("tp @p 0.5 " + Y + " -24.5 180 10");
            srv((l, p) -> {
                IronGolem g = (IronGolem) Pruebas.nuevo(l, Tipos.IRON_GOLEM, 0.5, Y, -30.5, false);
                List<Mob> ninos = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    ninos.add(Pruebas.nuevo(l, Tipos.VILLAGER, -1.5 + i * 1.6, Y, -28.5, true));
                }
                lanzadosAntes = Golem.lanzados;
                cargadosAntes = Golem.cargados;
                bajadosAntes = Golem.bajados;
                Golem.jugar(g, ninos);
            });
        });
        // el golem agarra a un niño, lo levanta, lo avienta y lo cacha (como a un bebé), y luego lo baja
        paso("camara golem", 400, AutoTest::camaraGolem);
        hasta("cargar", 20000, () -> Golem.cargados > cargadosAntes);
        // de lado (ya se sabe hacia dónde mira el golem: hacia el niño que carga): se ven los brazos arriba y el niño en el aire
        paso("camara de lado", 300, AutoTest::camaraGolemLado);
        hasta("en el aire", 9000, () -> Golem.enElAire(2, 5));
        fotoSinHud("12_golem_avienta", 0, () -> {
        });
        hasta("lo cacha", 9000, Golem::sosteniendo);
        fotoSinHud("13_golem_lo_carga", 0, () -> {
        });
        hasta("lo baja", 20000, () -> Golem.bajados > bajadosAntes);
        paso("revisar golem", 200, () -> check(Golem.lanzados > lanzadosAntes && Golem.bajados > bajadosAntes,
                "el golem cargó a un niño, lo aventó y lo cachó (" + (Golem.lanzados - lanzadosAntes) + " veces) y lo bajó"));
        paso("flor", 2500, () -> {
            aterrizar();
            srv((l, p) -> {
                for (IronGolem g : l.getEntitiesOfClass(IronGolem.class, new AABB(-10, Y - 1, -40, 10, Y + 6, -20))) {
                    l.getEntitiesOfClass(Mob.class, g.getBoundingBox().inflate(12), m -> m != g).forEach(Entity::discard);
                    g.moveTo(0.5, Y, -27.5, 0, 0);
                    Golem.ofrecer(g, p);
                }
            });
        });
        // (el golem camina hacia ti con la flor: la cámara se pone de frente a él, a 4 bloques, para que salga completo)
        fotoSinHud("14_golem_flor", 400, () -> {
            for (IronGolem g : mc.level.getEntitiesOfClass(IronGolem.class, mc.player.getBoundingBox().inflate(14))) {
                deFrente(g, 4.4, g.getBbHeight() * 0.5, 0.0);
            }
        });
        paso("tomar la flor", 1200, () -> {
            for (Entity e : mc.level.getEntitiesOfClass(IronGolem.class, mc.player.getBoundingBox().inflate(8))) {
                clicDerecho(e);
            }
        });
        foto("15_flor_tomada", 300, () -> {
        });
        paso("revisar flor", 300, () -> srv((l, p) -> {
            int n = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (p.getInventory().getItem(i).is(Items.POPPY)) {
                    n++;
                }
            }
            check(n >= 1, "el golem te regaló una flor");
        }));
        paso("libre", 200, () -> Pruebas.activa = false);
        Fotos.fin();
    }
}
