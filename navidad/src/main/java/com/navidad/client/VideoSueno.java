package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Pieles;
import com.axeliscore.video.client.Protagonista;
import com.navidad.Navidad;
import com.navidad.bloque.CajaRegalo;
import com.navidad.bloque.CajaRegaloBE;
import com.navidad.entidad.Krampus;
import com.navidad.entidad.Pinguino;
import com.navidad.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Video "Mi sueño" (vertical, emotivo y tranquilo): P1 = Axel (el jugador, con su skin), P2 = Odette (un {@link Actor}), amigos.
 * Cámara lenta y suave, la acción al centro, luz cálida, sin interfaz. Cada escena con dos intentos (A y B).
 * <ul>
 *     <li>{@code navidad_sueno_pradera} (flujo "Grabar tomas" con bioma plains, piso grass_block y naturaleza si): el acantilado (E-01,
 *     E-06, E-12, E-13, E-14), la casita con lluvia (E-02), Canela (E-05c) y el camino de las mascotas (E-10).</li>
 *     <li>{@code navidad_sueno_nieve} (snowy_plains, snow_block): la aldea de Santa: descubrirla (E-03), el pino (E-04), el Krampus (E-05a, E-07), los regalos
 *     (E-08) y los amigos saltando (E-11).</li>
 * </ul>
 * Las tomas B de E-03, E-04 y E-14 se graban aparte a 120 cuadros por segundo (cámara lenta).
 */
final class VideoSueno {
    private VideoSueno() {
    }

    private static final String P1_PIEL = "Axelis705", P2_PIEL = "Odette";
    static final Actor[] P2 = new Actor[1];
    private static final List<Actor> AMIGOS = new ArrayList<>();
    static final Supplier<Entity> YO = Protagonista::entidadJugador, ELLA = () -> P2[0] == null ? null : P2[0].entidad();
    /** Los asientos solo del cliente (para sentar actores). */
    private static final List<ArmorStand> ASIENTOS = new ArrayList<>();
    private static int siguienteAsiento = -52000;

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_sueno_pradera", VideoSueno::pradera);
        ClientTest.scenario(Navidad.MODID + "_sueno_nieve", VideoSueno::nieve);
    }

    // ------------------------------------------------------------------ ayudas

    interface Hacer {
        Toma de(int k, String nombre);
    }

    static Toma toma(String nombre, float seg, Grabadora.Camara cam, boolean conJugador) {
        Toma t = new Toma(nombre, seg, cam).sinDestellos().sinAvisos().fov(60F);
        return conJugador ? t.conJugador() : t;
    }

    static void ab(ClientTest.Script t, String numero, IntConsumer preparar, long esperar, Hacer toma) {
        ab(t, numero, 2, preparar, esperar, toma);
    }

    /** Como {@link #ab} pero con {@code cuantas} tomas (A, B, C...). */
    static void ab(ClientTest.Script t, String numero, int cuantas, IntConsumer preparar, long esperar, Hacer toma) {
        for (int i = 0; i < cuantas; i++) {
            final int k = i;
            String n = numero + (char) ('A' + k);
            if (!Grabadora.quiere(n)) {
                continue;
            }
            t.add("preparar " + n, esperar, () -> preparar.accept(k));
            Grabadora.grabar(t, toma.de(k, n));
            t.add("soltar " + n, 400, () -> {
                Grabadora.soltar();
                Protagonista.get().cortar();
                if (P2[0] != null) {
                    P2[0].cortar().pararGesto();
                }
                for (Actor a : AMIGOS) {
                    a.cortar().pararGesto();
                }
            });
        }
    }

    static Actor p2En(Vec3 donde, float mirando) {
        if (P2[0] == null || P2[0].entidad() == null) {
            P2[0] = Actor.crear("Odette", P2_PIEL, donde, mirando);
        }
        return P2[0].cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().sostener(ItemStack.EMPTY).agacharse(false);
    }

    /** La skin que hay en la carpeta o, si no, una de muestra del Core. */
    private static String piel(String quiero, String muestra) {
        return Pieles.cargar(quiero) != null ? quiero : "axelis_core:textures/entity/persona/" + muestra + ".png";
    }

    /** Los amigos (NPC) en sus lugares: Rafa y cuatro de muestra del Core. */
    static void amigos(Vec3[] donde, float[] mirando) {
        String[][] quienes = {{"Rafa", "iker"}, {"Lu", "lu"}, {"Nilo", "nilo"}, {"Sol", "sol"}, {"Mara", "mara"}};
        for (int i = 0; i < donde.length && i < quienes.length; i++) {
            Actor a;
            if (i < AMIGOS.size() && AMIGOS.get(i).entidad() != null) {
                a = AMIGOS.get(i);
            } else {
                a = Actor.crear(quienes[i][0], piel(quienes[i][0], quienes[i][1]), donde[i], mirando[i]);
                if (i < AMIGOS.size()) {
                    AMIGOS.set(i, a);
                } else {
                    AMIGOS.add(a);
                }
            }
            a.cortar().pararGesto().ponerEn(donde[i], mirando[i]).mirarAdelante().agacharse(false);
        }
        while (AMIGOS.size() > donde.length) {
            AMIGOS.remove(AMIGOS.size() - 1).quitar();
        }
    }

    static void sinAmigos() {
        for (Actor a : AMIGOS) {
            a.quitar();
        }
        AMIGOS.clear();
    }

    static void sinP2() {
        levantar();
        if (P2[0] != null) {
            P2[0].quitar();
        }
        P2[0] = null;
    }

    static Protagonista p1En(ClientTest.Script t, Vec3 donde, float mirando) {
        t.cmd("ride @p dismount");
        t.cmd(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 0", donde.x, donde.y, donde.z, mirando));
        return Protagonista.get().cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().agacharse(false);
    }

    static void mano(ClientTest.Script t, String item) {
        t.cmd("item replace entity @p weapon.mainhand with " + item);
    }

    /**
     * P1 sentado: un soporte invisible (marcador) en el servidor y el jugador montado en él. {@code cadera} = dónde queda la cadera (el
     * borde de donde se sienta); el jugador monta 0.35 abajo del soporte y su cadera queda unos 0.65 arriba de sus pies.
     */
    static void sentarP1(ClientTest.Script t, Vec3 cadera, float mirando) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            for (ArmorStand a : l.getEntitiesOfClass(ArmorStand.class, sp.getBoundingBox().inflate(80), a -> a.getTags().contains("asiento_sueno"))) {
                a.discard();
            }
            sp.stopRiding();
            sp.teleportTo(sp.serverLevel(), cadera.x + 0.6 * Math.sin(Math.toRadians(mirando)), cadera.y, cadera.z - 0.6 * Math.cos(Math.toRadians(mirando)), mirando, 0);
            ArmorStand a = EntityType.ARMOR_STAND.create(l);
            if (a == null) {
                return;
            }
            a.moveTo(cadera.x, cadera.y - 0.65 + 0.35, cadera.z, mirando, 0);
            a.setInvisible(true);
            a.setNoGravity(true);
            a.setInvulnerable(true);
            a.addTag("asiento_sueno");
            setMarker(a);
            l.addFreshEntity(a);
            sp.setYRot(mirando);
            sp.startRiding(a, true);
        });
    }

    private static void setMarker(ArmorStand a) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        a.addAdditionalSaveData(tag);
        tag.putBoolean("Marker", true);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("NoGravity", true);
        a.readAdditionalSaveData(tag);
    }

    /** Un actor sentado: un soporte solo del cliente y el actor montado en él. */
    static void sentarActor(Actor actor, Vec3 cadera, float mirando) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || actor == null || actor.entidad() == null) {
            return;
        }
        ArmorStand a = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        setMarker(a);
        a.moveTo(cadera.x, cadera.y - 0.65 + 0.35, cadera.z, mirando, 0);
        a.setId(siguienteAsiento--);
        mc.level.putNonPlayerEntity(a.getId(), a);
        ASIENTOS.add(a);
        Entity e = actor.entidad();
        e.startRiding(a, true);
        e.setYRot(mirando);
        e.setYHeadRot(mirando);
    }

    /** Se paran todos los actores sentados y se quitan sus asientos. */
    static void levantar() {
        Minecraft mc = Minecraft.getInstance();
        for (ArmorStand a : ASIENTOS) {
            a.ejectPassengers();
            if (mc.level != null) {
                mc.level.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        ASIENTOS.clear();
    }

    static void limpiar(ClientTest.Script t) {
        t.cmd("clear @a navidad:saco_krampus");
        t.cmd("kill @e[type=minecraft:slime]");
        t.cmd("kill @e[type=minecraft:item]");
        t.cmd("kill @e[type=minecraft:wolf]");
        t.cmd("kill @e[type=minecraft:cat]");
        t.cmd("ride @p dismount");
        levantar();
    }

    /** Busca una mascota cerca (en el cliente, para la cámara). */
    static <T extends Entity> T cerca(Class<T> c) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? null : VideoNavidad.cerca(c, mc.player.position());
    }

    /** Canela (lobo con collar rojo) y el gato: de P1 (el jugador), sentados o no. */
    static void mascotas(ServerPlayer sp, Vec3 lobo, float yawLobo, Vec3 gato, float yawGato, boolean quietos) {
        ServerLevel l = sp.serverLevel();
        for (Entity e : l.getEntities((Entity) null, sp.getBoundingBox().inflate(120), e -> e instanceof Wolf || e instanceof Cat)) {
            e.discard();
        }
        if (lobo != null) {
            Wolf w = EntityType.WOLF.create(l);
            if (w != null) {
                w.moveTo(lobo.x, lobo.y, lobo.z, yawLobo, 0);
                w.setYHeadRot(yawLobo);
                w.yBodyRot = yawLobo;
                w.tame(sp);
                w.setCollarColor(DyeColor.RED);
                w.setOrderedToSit(quietos);
                w.setInSittingPose(quietos);
                w.setPersistenceRequired();
                l.addFreshEntity(w);
            }
        }
        if (gato != null) {
            Cat c = EntityType.CAT.create(l);
            if (c != null) {
                c.moveTo(gato.x, gato.y, gato.z, yawGato, 0);
                c.setYHeadRot(yawGato);
                c.yBodyRot = yawGato;
                c.tame(sp);
                c.setOrderedToSit(quietos);
                c.setInSittingPose(quietos);
                c.setPersistenceRequired();
                l.addFreshEntity(c);
            }
        }
    }

    /** Una mascota camina hacia donde va su dueño (se le pide seguido; así no se queda ni pasea sola). */
    static void mascotaA(Class<? extends net.minecraft.world.entity.Mob> c, Vec3 a, double vel) {
        Prueba.sv(sp -> {
            for (net.minecraft.world.entity.Mob m : sp.serverLevel().getEntitiesOfClass(c, sp.getBoundingBox().inflate(120))) {
                if (m instanceof net.minecraft.world.entity.TamableAnimal ta) {
                    ta.setOrderedToSit(false);
                    ta.setInSittingPose(false);
                }
                if (m.distanceToSqr(a) < 0.5) {
                    m.getNavigation().stop();
                } else {
                    m.getNavigation().moveTo(a.x, a.y, a.z, vel);
                }
            }
        });
    }

    private static void pedirSeguido(Toma tm, float desde, float hasta, Runnable r) {
        for (float s = desde; s <= hasta; s += 0.25F) {
            tm.en(s, r);
        }
    }

    /** Las tomas con otros mods de Axelis (cartas, billar, hockey), si este juego los trae (solo en la grabación con extras). */
    static void extra(ClientTest.Script t) {
        try {
            Class.forName("com.navidad.client.VideoSuenoExtra").getDeclaredMethod("tomas", ClientTest.Script.class).invoke(null, t);
        } catch (ClassNotFoundException e) {
            Navidad.LOGGER.info("NAVIDAD_GRABAR sin las tomas con otros mods (no vienen en esta grabación)");
        } catch (ReflectiveOperationException e) {
            Navidad.LOGGER.warn("NAVIDAD_GRABAR no se pudieron armar las tomas con otros mods: {}", e.toString());
        }
    }

    /** La mascota sonríe (si está el mod Animales vivos: su sonrisa al ver a su dueño). */
    static void sonreir(Entity e, int ticks) {
        if (e == null) {
            return;
        }
        try {
            Class.forName("com.animalesvivos.client.Sonrisas").getMethod("poner", int.class, int.class).invoke(null, e.getId(), ticks);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // sin el mod no hay sonrisa
        }
    }

    // ================================================================== LA PRADERA

    /** El acantilado: una meseta de x 0 a 34 (z −14 a 14), arriba en y −50 (se para en −49); la orilla mira al oeste (al sol). */
    static final double ARRIBA = -49;

    static void pradera(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule announceAdvancements false");
            t.cmd("navidad temporada no");
            t.cmd("navidad krampus visitas no");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 12.5 -60 30.5 0 0");
        });
        t.add("hud", 2000, () -> {
            t.hud(false);
            Pieles.ponerJugador(P1_PIEL);
        });
        t.add("acantilado", 3000, () -> Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            // la meseta: piedra con vetas de tierra y pasto arriba; la orilla del oeste un poco dentada
            for (int z = -14; z <= 14; z++) {
                int borde = (Math.abs(z) % 5 == 2) ? 1 : 0;
                for (int x = borde; x <= 34; x++) {
                    for (int y = -60; y <= -52; y++) {
                        l.setBlock(new BlockPos(x, y, z), (x + y + z) % 7 == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                    }
                    l.setBlock(new BlockPos(x, -51, z), Blocks.DIRT.defaultBlockState(), 2);
                    l.setBlock(new BlockPos(x, -50, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    l.setBlock(new BlockPos(x, -49, z), Blocks.AIR.defaultBlockState(), 2);
                    l.setBlock(new BlockPos(x, -48, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // flores y pasto bajo, menos en la orilla donde se sientan
            for (int z = -14; z <= 14; z++) {
                for (int x = 5; x <= 34; x++) {
                    int h = (x * 31 + z * 17) & 15;
                    if (h == 0) {
                        l.setBlock(new BlockPos(x, -49, z), Blocks.POPPY.defaultBlockState(), 2);
                    } else if (h == 1) {
                        l.setBlock(new BlockPos(x, -49, z), Blocks.DANDELION.defaultBlockState(), 2);
                    } else if (h == 2) {
                        l.setBlock(new BlockPos(x, -49, z), Blocks.CORNFLOWER.defaultBlockState(), 2);
                    }
                }
            }
            // un roble en la meseta (atrás) y dos faroles en postes para la noche
            l.setBlock(new BlockPos(9, -49, 6), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            l.setBlock(new BlockPos(9, -48, 6), Blocks.LANTERN.defaultBlockState(), 3);
            l.setBlock(new BlockPos(9, -49, 11), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            l.setBlock(new BlockPos(9, -48, 11), Blocks.LANTERN.defaultBlockState(), 3);
        }));
        t.add("roble", 1500, () -> t.cmd("place feature minecraft:oak 20 -49 -8"));
        t.add("casita", 2500, () -> Prueba.sv(sp -> casita(sp.serverLevel())));
        t.add("camino", 1500, () -> Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            for (int x = -48; x <= -6; x++) {
                for (int dz = 0; dz <= 1; dz++) {
                    int z = 24 + dz + (int) Math.round(Math.sin(x * 0.15) * 1.5);
                    l.setBlock(new BlockPos(x, -61, z), Blocks.DIRT_PATH.defaultBlockState(), 2);
                    l.setBlock(new BlockPos(x, -60, z), Blocks.AIR.defaultBlockState(), 2);
                    l.setBlock(new BlockPos(x, -60, z - 1 - dz), Blocks.AIR.defaultBlockState(), 2);
                }
                // sin pasto alto ni flores cerca del camino (tapaban a los que caminan)
                for (int z = 17; z <= 32; z++) {
                    BlockPos q = new BlockPos(x, -60, z);
                    BlockState b = l.getBlockState(q);
                    if (b.is(Blocks.GRASS) || b.is(Blocks.TALL_GRASS) || b.is(Blocks.FERN) || b.is(Blocks.LARGE_FERN)
                            || b.is(net.minecraft.tags.BlockTags.FLOWERS)) {
                        l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
                        l.setBlock(q.above(), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }));
        tomasPradera(t);
        extra(t);
        t.add("fin", 800, () -> {
            limpiar(t);
            sinP2();
            sinAmigos();
            Protagonista.soltar();
        });
    }

    /** La casita (x −42..−34, z −42..−34) con chimenea: paredes de madera, ventana al sur, fogata y farol adentro. */
    static final BlockPos CASA = new BlockPos(-38, -60, -38);

    static void casita(ServerLevel l) {
        int x0 = -42, x1 = -34, z0 = -42, z1 = -34;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                l.setBlock(new BlockPos(x, -61, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                for (int y = -60; y <= -56; y++) {
                    boolean pared = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean esquina = (x == x0 || x == x1) && (z == z0 || z == z1);
                    l.setBlock(new BlockPos(x, y, z), pared ? (esquina ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS).defaultBlockState()
                            : Blocks.AIR.defaultBlockState(), 2);
                }
                l.setBlock(new BlockPos(x, -55, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 2);
            }
        }
        // ventana grande al sur (por donde ve la cámara) y una al este
        for (int x = -40; x <= -36; x++) {
            for (int y = -59; y <= -58; y++) {
                l.setBlock(new BlockPos(x, y, z1), Blocks.GLASS_PANE.defaultBlockState(), 3);
            }
        }
        l.setBlock(new BlockPos(x1, -59, -38), Blocks.GLASS_PANE.defaultBlockState(), 3);
        // chimenea al norte: piedra, fogata y el tubo hacia arriba
        for (int x = -39; x <= -37; x++) {
            for (int y = -60; y <= -54; y++) {
                l.setBlock(new BlockPos(x, y, z0), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            }
        }
        l.setBlock(new BlockPos(-38, -60, z0 + 1), Blocks.CAMPFIRE.defaultBlockState(), 3);
        l.setBlock(new BlockPos(-39, -60, z0 + 1), Blocks.STONE_BRICK_STAIRS.defaultBlockState(), 3);
        l.setBlock(new BlockPos(-37, -60, z0 + 1), Blocks.STONE_BRICK_STAIRS.defaultBlockState(), 3);
        // muebles: alfombra, sillón, librero, farol
        for (int x = -40; x <= -36; x++) {
            for (int z = -39; z <= -37; z++) {
                l.setBlock(new BlockPos(x, -60, z), Blocks.RED_CARPET.defaultBlockState(), 2);
            }
        }
        l.setBlock(new BlockPos(-41, -60, -36), Blocks.BOOKSHELF.defaultBlockState(), 2);
        l.setBlock(new BlockPos(-41, -59, -36), Blocks.BOOKSHELF.defaultBlockState(), 2);
        l.setBlock(new BlockPos(-35, -60, -41), Blocks.BARREL.defaultBlockState(), 2);
        l.setBlock(new BlockPos(-35, -59, -41), Blocks.LANTERN.defaultBlockState(), 3);
        l.setBlock(new BlockPos(-41, -60, -41), Blocks.SPRUCE_STAIRS.defaultBlockState(), 3);
        // la puerta, al este
        l.setBlock(new BlockPos(x1, -60, -36), Blocks.AIR.defaultBlockState(), 3);
        l.setBlock(new BlockPos(x1, -59, -36), Blocks.AIR.defaultBlockState(), 3);
    }

    private static void tomasPradera(ClientTest.Script t) {
        // P1 sentado en la orilla, viendo al oeste; la cadera justo en la orilla
        Vec3 orilla = v(0.2, ARRIBA - 0.02, 0.5);

        // ---------------------------------------------------------- E-01 · atardecer solo: detrás de él, acercándose muy despacio
        ab(t, "E-01", k -> {
            limpiar(t);
            t.cmd("time set 12150");
            t.cmd("weather clear");
            sinP2();
            sinAmigos();
            Prueba.sv(sp -> mascotas(sp, null, 0, null, 0, true));
            p1En(t, v(1.5, ARRIBA, 0.5), 90F);
            sentarP1(t, orilla, 90F);
            // al montarse, el juego lo voltea: que vea al sol (oeste)
            Protagonista.get().mirar(v(-40, -50.5, 0.5));
        }, 3000, (k, n) -> toma(n, 8F,
                k == 0 ? Grabadora.mover(v(7.0, -47.1, 0.5), v(3.6, -47.75, 0.5), v(-14, -48.6, 0.5), v(-14, -48.9, 0.5), 8F)
                        : Grabadora.mover(v(5.8, -47.4, 4.2), v(3.0, -47.9, 2.4), v(-14, -48.7, -6.5), v(-14, -48.9, -4.0), 8F), true)
                .en(0.05F, () -> Protagonista.get().mirar(v(-40, -50.5, 0.5))));

        // ---------------------------------------------------------- E-02 · noche de lluvia: P1 en la casita junto a la chimenea; cámara afuera por la ventana
        ab(t, "E-02", k -> {
            limpiar(t);
            t.cmd("time set 14200");
            t.cmd("weather rain");
            sinP2();
            sinAmigos();
            p1En(t, v(-37.6, -60, -39.4), 180F).mirar(v(-37.5, -59.6, -41.5));
        }, 3000, (k, n) -> toma(n, 7F,
                k == 0 ? Grabadora.mover(v(-37.5, -58.5, -30.2), v(-37.5, -58.55, -31.6), v(-37.6, -59.0, -39.6), v(-37.6, -59.0, -39.8), 7F)
                        : Grabadora.mover(v(-35.0, -58.4, -30.6), v(-35.6, -58.5, -31.7), v(-37.6, -59.1, -39.5), v(-37.7, -59.1, -39.8), 7F), true)
                .en(2.2F, () -> Protagonista.get().mirar(v(-37.5, -59.8, -41.0)))
                .en(4.6F, () -> Protagonista.get().mirar(v(-40.5, -58.6, -38.5)))
                .en(6.0F, () -> Protagonista.get().mirar(v(-37.5, -59.8, -41.0))));

        // ---------------------------------------------------------- E-05c · Canela corre hacia P1 moviendo la cola (3 s)
        ab(t, "E-05c", k -> {
            limpiar(t);
            t.cmd("time set 11000");
            t.cmd("weather clear");
            sinP2();
            sinAmigos();
            mano(t, "minecraft:air");
            t.cmd("fill -32 -60 4 -14 -59 18 minecraft:air replace minecraft:grass");
            t.cmd("fill -32 -60 4 -14 -59 18 minecraft:air replace minecraft:tall_grass");
            p1En(t, v(-20.5, -60, 10.5), 90F).agacharse(true);
            Prueba.sv(sp -> mascotas(sp, v(-27.5, -60, 10.5), -90F, null, 0, true));
        }, 2500, (k, n) -> {
            Toma tm = toma(n, 3.5F,
                    k == 0 ? Camarografo.tripode(v(-22.6, -59.2, 16.2), () -> cerca(Wolf.class), YO).mira(0.6F).suave(0.8F)
                            : Camarografo.tripode(v(-19.6, -59.5, 12.6), () -> cerca(Wolf.class)).mira(0.4F).suave(0.7F), true);
            pedirSeguido(tm, 0.1F, 3.4F, () -> mascotaA(Wolf.class, v(-21.3, -60, 10.5), 1.6));
            tm.en(0.2F, () -> sonreir(cerca(Wolf.class), 90));
            return tm;
        });

        // ---------------------------------------------------------- E-06 · llega alguien: P1 de espaldas; P2 llega corriendo y él se gira
        ab(t, "E-06", k -> {
            limpiar(t);
            t.cmd("time set 11200");
            sinAmigos();
            p1En(t, v(6.5, ARRIBA, 0.5), 90F).mirar(v(-20, -50, 0.5));
            p2En(v(4.5, ARRIBA, 13.5), 180F);
        }, 2500, (k, n) -> toma(n, 7F,
                k == 0 ? Grabadora.mover(v(10.6, -47.5, -3.6), v(10.0, -47.6, -3.0), v(6.4, -48.2, 2.6), v(6.6, -48.2, 2.4), 7F)
                        : Camarografo.tripode(v(9.8, -47.6, -4.2), YO, ELLA).mira(1.4F).suave(1.4F), true)
                .en(0.5F, () -> P2[0].correr(v(7.4, ARRIBA, 2.2)))
                .en(2.6F, () -> Protagonista.get().mirar(ELLA))
                .en(3.4F, () -> P2[0].mirar(YO).gesto(Gestos.SALUDAR))
                .en(4.2F, () -> Protagonista.get().gesto(Gestos.SALUDAR)));

        // ---------------------------------------------------------- E-10 · las mascotas los siguen por el camino al atardecer
        ab(t, "E-10", k -> {
            limpiar(t);
            t.cmd("time set 11900");
            sinAmigos();
            mano(t, "minecraft:air");
            p1En(t, v(-10.5, -60, 24.6), 90F);
            p2En(v(-10.5, -60, 26.0), 90F);
            Prueba.sv(sp -> mascotas(sp, v(-8.0, -60, 24.8), 90F, v(-8.2, -60, 26.2), 90F, false));
        }, 3000, (k, n) -> {
            Toma tm = toma(n, 8F,
                    // A: detrás de ellos (y de las mascotas), caminando hacia el sol; B: de frente, un poco alta para librar el pasto
                    k == 0 ? Camarografo.detras(YO).angulo(12).distancia(6.0F).altura(1.9F).mira(1.0F).adelante(3F).suave(1.4F).rumboFijo()
                            : Camarografo.tripode(v(-26.0, -58.2, 22.4), YO, ELLA).mira(0.8F).suave(1.2F), true);
            tm.en(0.3F, () -> Protagonista.get().ir(v(-26.5, -60, 25.0), 2.4F))
                    .en(0.55F, () -> P2[0].ir(v(-26.5, -60, 26.4), 2.4F))
                    .en(3.0F, () -> P2[0].mirar(YO))
                    .en(4.2F, () -> P2[0].mirarAdelante())
                    .en(5.0F, () -> Protagonista.get().mirar(() -> cerca(Wolf.class)))
                    .en(0.4F, () -> {
                        sonreir(cerca(Wolf.class), 170);
                        sonreir(cerca(Cat.class), 170);
                    });
            for (float s = 0.6F; s <= 8F; s += 0.25F) {
                final float ss = s;
                tm.en(s, () -> {
                    Entity a = YO.get(), b = ELLA.get();
                    if (a != null) {
                        mascotaA(Wolf.class, a.position().add(1.6, 0, -0.4), 1.25);
                    }
                    if (b != null) {
                        mascotaA(Cat.class, b.position().add(1.5, 0, 0.3), 1.3);
                    }
                });
            }
            return tm;
        });

        // ---------------------------------------------------------- E-12 · noche tranquila: sentados (a distancia de amigos) en la meseta, viendo las estrellas
        ab(t, "E-12", k -> {
            limpiar(t);
            t.cmd("time set 18000");
            t.cmd("weather clear");
            sinAmigos();
            Prueba.sv(sp -> mascotas(sp, null, 0, null, 0, true));
            p1En(t, v(1.5, ARRIBA, 8.5), 90F);
            sentarP1(t, v(1.2, ARRIBA - 0.02, 7.6), 90F);
            Protagonista.get().mirar(v(-40, -46, 7.6));
            p2En(v(1.5, ARRIBA, 9.9), 90F);
            sentarActor(P2[0], v(1.2, ARRIBA - 0.02, 9.6), 90F);
            P2[0].mirar(v(-40, -46, 9.6));
        }, 3000, (k, n) -> toma(n, 8F,
                k == 0 ? Grabadora.mover(v(6.6, -47.2, 8.6), v(5.6, -47.4, 8.6), v(-14, -44.6, 8.6), v(-14, -43.6, 8.6), 8F)
                        : Grabadora.mover(v(-1.8, -48.4, 13.4), v(-2.2, -48.5, 12.6), v(1.3, -48.4, 8.6), v(1.3, -48.3, 8.6), 8F), true)
                .en(2.8F, () -> P2[0].mirar(v(-10, -38, 6)))
                .en(4.6F, () -> Protagonista.get().mirar(v(-12, -36, 10)))
                .en(5.8F, () -> P2[0].mirar(YO)));

        // ---------------------------------------------------------- E-13 · camino al amanecer: todos caminan hacia el acantilado
        ab(t, "E-13", k -> {
            limpiar(t);
            t.cmd("time set 23200");
            t.cmd("weather clear");
            mano(t, "minecraft:air");
            p1En(t, v(24.5, ARRIBA, 0.0), 90F);
            p2En(v(24.5, ARRIBA, 1.6), 90F);
            amigos(new Vec3[]{v(26.5, ARRIBA, -1.4), v(26.8, ARRIBA, 2.9), v(28.0, ARRIBA, 0.6), v(28.6, ARRIBA, -2.4)},
                    new float[]{90F, 90F, 90F, 90F});
            Prueba.sv(sp -> mascotas(sp, v(23.0, ARRIBA, -1.0), 90F, v(23.2, ARRIBA, 2.6), 90F, false));
        }, 3500, (k, n) -> {
            Toma tm = toma(n, 8F,
                    k == 0 ? Camarografo.detras(YO).angulo(-10).distancia(9.5F).altura(4.2F).mira(1.0F).adelante(4F).suave(1.4F).rumboFijo()
                            : Camarografo.tripode(v(6.0, -47.6, 4.8), YO, ELLA).mira(1.2F).suave(1.4F), true);
            tm.en(0.3F, () -> Protagonista.get().ir(v(4.5, ARRIBA, 0.0), 2.3F))
                    .en(0.6F, () -> P2[0].ir(v(4.5, ARRIBA, 1.6), 2.3F))
                    .en(0.8F, () -> AMIGOS.get(0).ir(v(6.5, ARRIBA, -1.4), 2.3F))
                    .en(1.1F, () -> AMIGOS.get(1).ir(v(6.8, ARRIBA, 2.9), 2.3F))
                    .en(0.95F, () -> AMIGOS.get(2).ir(v(8.0, ARRIBA, 0.6), 2.3F))
                    .en(1.3F, () -> AMIGOS.get(3).ir(v(8.6, ARRIBA, -2.4), 2.3F))
                    .en(3.4F, () -> P2[0].mirar(YO))
                    .en(4.6F, () -> P2[0].mirarAdelante());
            for (float s = 0.5F; s <= 8F; s += 0.25F) {
                tm.en(s, () -> {
                    Entity a = YO.get(), b = ELLA.get();
                    if (a != null) {
                        mascotaA(Wolf.class, a.position().add(-0.2, 0, -1.3), 1.2);
                    }
                    if (b != null) {
                        mascotaA(Cat.class, b.position().add(-0.2, 0, 1.2), 1.25);
                    }
                });
            }
            return tm;
        });

        // ---------------------------------------------------------- E-14 · final: el mismo lugar que E-01, al amanecer y con todos; la cámara sube al cielo
        ab(t, "E-14", 3, k -> {
            limpiar(t);
            t.cmd("time set 23850");
            t.cmd("weather clear");
            p1En(t, v(1.5, ARRIBA, 0.5), 90F);
            sentarP1(t, orilla, 90F);
            Protagonista.get().mirar(v(-40, -50.5, 0.5));
            p2En(v(1.5, ARRIBA, 2.1), 90F);
            sentarActor(P2[0], v(0.2, ARRIBA - 0.02, 2.0), 90F);
            P2[0].mirar(v(-40, -50.5, 2.0));
            amigos(new Vec3[]{v(1.8, ARRIBA, -1.4), v(1.9, ARRIBA, 3.6), v(2.9, ARRIBA, -2.6), v(3.0, ARRIBA, 4.6)},
                    new float[]{100F, 80F, 95F, 85F});
            Prueba.sv(sp -> mascotas(sp, v(1.4, ARRIBA, -0.9), 90F, v(1.5, ARRIBA, 3.2), 90F, true));
        }, 3500, (k, n) -> toma(n, 8F,
                k == 0 ? Grabadora.mover(v(7.0, -47.1, 0.5), v(7.8, -45.0, 0.8), v(-14, -48.6, 0.5), v(-14, -42.0, 0.8), 8F)
                        : k == 1 ? Grabadora.mover(v(7.0, -47.1, 0.5), v(8.0, -44.6, 1.0), v(-14, -48.6, 0.5), v(-14, -41.0, 1.0), 8F)
                        // C: de frente, en el aire frente a la orilla, con el sol saliendo detrás de ellos; sube despacio
                        : Grabadora.mover(v(-5.2, -48.0, 1.2), v(-5.8, -45.2, 1.2), v(1.2, -48.4, 1.2), v(30, -42.0, 1.2), 8F), true)
                .en(1.6F, () -> P2[0].mirar(YO))
                .en(2.6F, () -> Protagonista.get().mirar(ELLA))
                .en(3.6F, () -> {
                    P2[0].mirar(v(-40, -46, 2.0));
                    Protagonista.get().mirar(v(-40, -46, 0.5));
                })
                .en(1.2F, () -> AMIGOS.get(0).gesto(Gestos.SALUDAR))
                .en(2.0F, () -> AMIGOS.get(1).gesto(Gestos.SENALAR_ARRIBA)));
    }

    // ================================================================== LA NIEVE (la aldea de Santa)

    static void nieve(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule announceAdvancements false");
            t.cmd("navidad temporada si");
            t.cmd("navidad krampus visitas no");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 0 0");
        });
        t.add("aldea", 8000, () -> t.cmd("navidad aldea sin_gente"));
        t.add("ir al lugar", 4000, () -> t.cmd("tp @a 0.5 -60 47.5 180 10"));
        t.add("despejar", 2500, () -> Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-14, -60, 34), new BlockPos(14, -52, 56))) {
                if (!l.getBlockState(q).isAir()) {
                    l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (int[] f : new int[][]{{-6, 40}, {6, 40}}) {
                l.setBlock(new BlockPos(f[0], -60, f[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                l.setBlock(new BlockPos(f[0], -59, f[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                l.setBlock(new BlockPos(f[0], -58, f[1]), Blocks.LANTERN.defaultBlockState(), 3);
            }
        }));
        t.add("hud", 1500, () -> {
            t.hud(false);
            Pieles.ponerJugador(P1_PIEL);
        });
        tomasNieve(t);
        t.add("fin", 800, () -> {
            limpiar(t);
            sinP2();
            sinAmigos();
            Protagonista.soltar();
        });
    }

    static final BlockPos PINO = new BlockPos(0, -60, 42);

    private static void sinKrampus(ClientTest.Script t) {
        t.cmd("kill @e[type=navidad:krampus]");
        t.cmd("kill @e[type=navidad:krampusillo]");
        t.cmd("effect clear @a");
    }

    /** El Krampus quieto (sin cabeza propia: lo movemos nosotros), viendo hacia {@code mirando}. */
    static void krampus(ServerLevel l, Vec3 donde, float mirando) {
        for (Krampus k : l.getEntitiesOfClass(Krampus.class, new AABB(BlockPos.containing(donde)).inflate(80))) {
            k.discard();
        }
        Krampus k = ModRegistry.KRAMPUS.get().create(l);
        if (k == null) {
            return;
        }
        k.moveTo(donde.x, donde.y, donde.z, mirando, 0);
        k.setYHeadRot(mirando);
        k.yBodyRot = mirando;
        k.setNoAi(true);
        k.setPersistenceRequired();
        l.addFreshEntity(k);
    }

    static void krampusHace(String accion) {
        Prueba.sv(sp -> {
            for (Krampus k : sp.serverLevel().getEntitiesOfClass(Krampus.class, sp.getBoundingBox().inflate(80))) {
                k.playAction(accion, 0);
            }
        });
    }

    /** P1 le pega y el Krampus cae vencido (su muerte del mod: confeti, rayos y el saco que revienta). */
    static void krampusCae() {
        Prueba.sv(sp -> {
            for (Krampus k : sp.serverLevel().getEntitiesOfClass(Krampus.class, sp.getBoundingBox().inflate(80))) {
                k.setNoAi(false);
                k.hurt(sp.damageSources().playerAttack(sp), 1F);
                k.kill();
            }
        });
    }

    static Krampus elKrampus() {
        return cerca(Krampus.class);
    }

    private static void tomasNieve(ClientTest.Script t) {
        // ---------------------------------------------------------- E-03 · descubrir algo nuevo: P1 ve la aldea de Santa, un reno y un pingüino
        // (llega por la esquina sureste, viendo al noroeste: la pista de hielo, la plaza y el pino gigante contra el atardecer; la cámara
        // empieza pegada a su espalda y sube despacio para enseñar lo que ve; la B se graba aparte a 120 cuadros por segundo)
        Vec3 ve = v(33.5, -60, 33.5);
        Vec3 fw = v(-0.7071, 0, -0.7071), der = v(0.7071, 0, -0.7071);
        ab(t, "E-03", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 12500");
            t.cmd("weather clear");
            sinP2();
            sinAmigos();
            mano(t, "minecraft:air");
            p1En(t, ve, 135F).mirar(v(0.5, -50.0, 0.5));
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                for (Entity e : l.getEntities((Entity) null, new AABB(BlockPos.containing(ve)).inflate(14, 8, 14),
                        e -> e instanceof com.navidad.entidad.Reno || e instanceof com.navidad.entidad.Pinguino)) {
                    e.discard();
                }
                Vec3 pr = ve.add(fw.scale(3.6)).add(der.scale(-1.4));
                com.navidad.entidad.Reno r = ModRegistry.RENO.get().create(l);
                if (r != null) {
                    r.moveTo(pr.x, pr.y, pr.z, -20F, 0);
                    r.setYHeadRot(-20F);
                    r.yBodyRot = -20F;
                    r.setNoAi(true);
                    r.setPersistenceRequired();
                    l.addFreshEntity(r);
                }
                Vec3 pp = ve.add(fw.scale(3.0)).add(der.scale(1.3));
                for (Pinguino pg : l.getEntitiesOfClass(Pinguino.class, new AABB(BlockPos.containing(ve)).inflate(30))) {
                    pg.discard();
                }
                Pinguino pg = ModRegistry.PINGUINO.get().create(l);
                if (pg != null) {
                    pg.moveTo(pp.x, pp.y, pp.z, -60F, 0);
                    pg.setYHeadRot(-60F);
                    pg.yBodyRot = -60F;
                    pg.setNoAi(true);
                    pg.setPersistenceRequired();
                    l.addFreshEntity(pg);
                }
            });
        }, 3000, (k, n) -> {
            // de pegada a la espalda (a la altura de la cabeza) a 5 bloques atrás y 3.4 arriba, siempre con P1 abajo del cuadro
            Vec3 o0 = ve.add(fw.scale(-1.6)).add(0, 1.55, 0), o1 = ve.add(fw.scale(-5.2)).add(0, 3.5, 0);
            Vec3 m0 = ve.add(fw.scale(20)).add(0, 1.2, 0), m1 = ve.add(fw.scale(30)).add(0, 1.5, 0);
            if (k == 1) {
                o0 = o0.add(der.scale(0.5));
                o1 = o1.add(der.scale(0.9));
            }
            return toma(n, 8F, Grabadora.mover(o0, o1, m0, m1, 8F), true)
                    .en(2.4F, () -> Protagonista.get().mirar(ve.add(fw.scale(3.6)).add(der.scale(-1.4)).add(0, 1.2, 0)))
                    .en(4.2F, () -> Protagonista.get().mirar(v(0.5, -46.0, 0.5)))
                    .en(4.8F, () -> Protagonista.get().gesto(Gestos.SORPRESA));
        });

        // ---------------------------------------------------------- E-04 · "¿y si yo hago los míos?": P1 pone el pino y se ilumina con partículas
        ab(t, "E-04", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 12600");
            sinP2();
            sinAmigos();
            t.cmd("fill -1 -60 41 1 -57 43 minecraft:air");
            mano(t, "navidad:pino_navidad");
            p1En(t, v(1.6, -60, 40.4), 28F).mirar(v(0.5, -60.6, 42.5));
        }, 2500, (k, n) -> toma(n, 7F,
                k == 0 ? Grabadora.mover(v(4.9, -58.3, 46.6), v(4.5, -58.5, 45.8), v(1.0, -58.5, 41.5), v(1.0, -58.3, 41.5), 7F)
                        : Grabadora.mover(v(6.6, -58.6, 44.4), v(6.1, -58.7, 43.9), v(1.0, -58.6, 41.4), v(1.0, -58.4, 41.4), 7F), true)
                .en(1.0F, () -> Protagonista.usarBloque(PINO.below(), Direction.UP, Vec3.atCenterOf(PINO.below()).add(0, 0.5, 0)))
                .en(1.1F, () -> mano(t, "minecraft:air"))
                .en(1.4F, () -> Protagonista.get().mirar(Vec3.atBottomCenterOf(PINO).add(0, 1.4, 0)))
                .en(2.0F, () -> Prueba.sv(sp -> {
                    // se ilumina: el pino se llena de adornos, luces, guirnaldas y la estrella, con chispas
                    ServerLevel l = sp.serverLevel();
                    adornar(l, PINO);
                    Vec3 c = Vec3.atBottomCenterOf(PINO);
                    l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1.6, c.z, 80, 0.8, 1.2, 0.8, 0.04);
                    l.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + 1.6, c.z, 40, 0.9, 1.3, 0.9, 0.02);
                    l.playSound(null, PINO, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1F, 1.2F);
                    l.playSound(null, PINO, ModRegistry.CASCABELES.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
                }))
                .en(3.6F, () -> Protagonista.get().mirar(Vec3.atBottomCenterOf(PINO).add(0, 3.2, 0)))
                .en(5.0F, () -> Protagonista.get().gesto(Gestos.ASENTIR)));

        // ---------------------------------------------------------- E-05a · montaje: el Krampus cae vencido (3 s)
        ab(t, "E-05a", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 13000");
            sinP2();
            sinAmigos();
            mano(t, "minecraft:iron_sword");
            p1En(t, v(0.5, -60, 49.5), 180F);
            Prueba.sv(sp -> krampus(sp.serverLevel(), v(0.5, -60, 45.0), 0F));
        }, 3500, (k, n) -> toma(n, 3.5F,
                k == 0 ? Camarografo.tripode(v(4.8, -58.4, 49.6), VideoSueno::elKrampus).mira(2.2F).suave(0.8F)
                        : Camarografo.tripode(v(-3.6, -59.0, 50.6), VideoSueno::elKrampus).mira(2.6F).suave(0.8F), true)
                .en(0.3F, () -> Protagonista.get().mirar(VideoSueno::elKrampus))
                .en(0.7F, () -> Protagonista.get().golpear())
                .en(0.75F, VideoSueno::krampusCae)
                .en(1.2F, () -> t.cmd("clear @a navidad:saco_krampus"))
                .en(2.4F, () -> t.cmd("clear @a navidad:saco_krampus")));

        // ---------------------------------------------------------- E-07 · juntos contra el jefe: pelean, cae y los dos saltan de gusto
        ab(t, "E-07", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 13000");
            sinAmigos();
            mano(t, "minecraft:iron_sword");
            p1En(t, v(-1.2, -60, 49.5), 170F);
            p2En(v(2.2, -60, 49.6), 190F).sostener(new ItemStack(Items.IRON_SWORD));
            Prueba.sv(sp -> krampus(sp.serverLevel(), v(0.5, -60, 44.5), 0F));
        }, 3500, (k, n) -> toma(n, 8F,
                k == 0 ? Camarografo.tripode(v(0.6, -57.4, 55.5), YO, ELLA).mira(1.6F).suave(1.2F)
                        : Grabadora.mover(v(11.5, -57.6, 50.5), v(10.6, -57.8, 50.0), v(0.6, -58.0, 46.2), v(0.6, -58.0, 46.4), 8F), true)
                .en(0.4F, () -> krampusHace("varazos"))
                .en(0.9F, () -> Protagonista.get().caminar(v(-0.6, -60, 47.6)).mirar(VideoSueno::elKrampus).golpear())
                .en(1.2F, () -> P2[0].caminar(v(1.7, -60, 47.7)).mirar(VideoSueno::elKrampus).golpear())
                .en(2.0F, () -> krampusHace("pisoton"))
                .en(2.6F, () -> Protagonista.get().golpear())
                .en(3.0F, () -> P2[0].golpear())
                .en(3.6F, () -> Protagonista.get().golpear())
                .en(3.65F, VideoSueno::krampusCae)
                .en(3.9F, () -> t.cmd("clear @a navidad:saco_krampus"))
                .en(4.6F, () -> t.cmd("clear @a navidad:saco_krampus"))
                .en(5.6F, () -> t.cmd("clear @a navidad:saco_krampus"))
                .en(6.8F, () -> t.cmd("clear @a navidad:saco_krampus"))
                .en(4.8F, () -> {
                    Protagonista.get().mirar(ELLA).saltar();
                    P2[0].mirar(YO);
                })
                .en(5.1F, () -> P2[0].saltar(2).gesto(Gestos.FESTEJAR))
                .en(5.6F, () -> Protagonista.get().gesto(Gestos.FESTEJAR)));

        // ---------------------------------------------------------- E-08 · regalos: los dos abren un regalo al mismo tiempo, con luz dorada
        BlockPos caja1 = new BlockPos(-1, -60, 46), caja2 = new BlockPos(2, -60, 46);
        ab(t, "E-08", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 12600");
            sinAmigos();
            mano(t, "minecraft:air");
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                ponerPinoAdornado(l);
                String yo = sp.getGameProfile().getName();
                l.setBlock(caja1, Blocks.AIR.defaultBlockState(), 3);
                l.setBlock(caja2, Blocks.AIR.defaultBlockState(), 3);
                CajaRegalo.poner(l, caja1, Direction.SOUTH, new ItemStack(Items.COOKIE, 3), "Santa", yo, 0);
                CajaRegalo.poner(l, caja2, Direction.SOUTH, new ItemStack(Items.COOKIE, 3), "Santa", yo, 2);
            });
            // los dos de frente a la cámara, con su regalo enfrente y el pino adornado atrás
            p1En(t, v(-0.4, -60, 45.0), 0F).mirar(Vec3.atCenterOf(caja1));
            p2En(v(2.3, -60, 45.0), 0F).mirar(Vec3.atCenterOf(caja2));
        }, 3000, (k, n) -> toma(n, 7F,
                k == 0 ? Grabadora.mover(v(1.0, -58.3, 50.8), v(1.0, -58.5, 49.9), v(1.0, -59.0, 45.6), v(1.0, -58.8, 45.6), 7F)
                        : Grabadora.mover(v(4.9, -59.2, 49.6), v(4.5, -59.2, 49.1), v(1.0, -59.1, 45.8), v(1.0, -59.0, 45.8), 7F), true)
                .en(1.2F, () -> Protagonista.usarBloque(caja1, Direction.UP, Vec3.atCenterOf(caja1).add(0, 0.25, 0)))
                .en(1.25F, () -> {
                    P2[0].golpear();
                    Prueba.sv(sp -> abrirCaja(sp, caja2));
                })
                .en(1.4F, () -> Prueba.sv(sp -> {
                    // la luz dorada de los regalos
                    ServerLevel l = sp.serverLevel();
                    for (BlockPos c : new BlockPos[]{caja1, caja2}) {
                        Vec3 q = Vec3.atCenterOf(c);
                        com.axeliscore.fx.Efectos.lanzar(l, Navidad.MODID + ":regalo_santa", q.add(0, 0.4, 0));
                        l.sendParticles(ParticleTypes.WAX_ON, q.x, q.y + 0.8, q.z, 30, 0.4, 0.6, 0.4, 0.02);
                        l.sendParticles(ParticleTypes.END_ROD, q.x, q.y + 0.6, q.z, 12, 0.3, 0.5, 0.3, 0.03);
                    }
                }))
                .en(2.2F, () -> {
                    Protagonista.get().mirar(Vec3.atCenterOf(caja1).add(0, 1.3, 0));
                    P2[0].mirar(Vec3.atCenterOf(caja2).add(0, 1.3, 0));
                })
                .en(4.0F, () -> P2[0].mirar(YO).gesto(Gestos.FESTEJAR))
                .en(4.4F, () -> Protagonista.get().mirar(ELLA).gesto(Gestos.FESTEJAR)));

        // ---------------------------------------------------------- E-11 · muchos amigos: en la plaza de la aldea, todos saltando de alegría
        ab(t, "E-11", k -> {
            limpiar(t);
            sinKrampus(t);
            t.cmd("time set 12400");
            mano(t, "minecraft:air");
            p1En(t, v(-0.9, -60, 8.4), 0F);
            p2En(v(1.5, -60, 8.6), 0F);
            amigos(new Vec3[]{v(-3.1, -60, 7.4), v(3.7, -60, 7.6), v(-0.1, -60, 6.6), v(2.4, -60, 6.4), v(-2.3, -60, 5.6)},
                    new float[]{-10F, 10F, 0F, 5F, -5F});
        }, 3500, (k, n) -> {
            Toma tm = toma(n, 7F,
                    k == 0 ? Grabadora.mover(v(0.4, -57.9, 14.6), v(0.4, -58.1, 13.7), v(0.4, -58.3, 7.0), v(0.4, -58.1, 7.0), 7F)
                            : Grabadora.mover(v(3.0, -55.6, 14.2), v(2.6, -56.2, 13.4), v(0.4, -58.6, 7.4), v(0.4, -58.5, 7.4), 7F), true);
            tm.en(0.8F, () -> Protagonista.get().saltar(3))
                    .en(1.0F, () -> P2[0].saltar(3))
                    .en(1.2F, () -> Protagonista.get().gesto(Gestos.FESTEJAR))
                    .en(1.45F, () -> P2[0].gesto(Gestos.FESTEJAR));
            float[] cuando = {0.9F, 1.15F, 1.35F, 1.6F, 1.05F};
            for (int i = 0; i < 5; i++) {
                final int ii = i;
                tm.en(cuando[i], () -> {
                    if (ii < AMIGOS.size()) {
                        AMIGOS.get(ii).saltar(3).gesto(ii % 2 == 0 ? Gestos.FESTEJAR : Gestos.APLAUDIR);
                    }
                });
            }
            tm.en(4.6F, () -> {
                for (Actor a : AMIGOS) {
                    a.mirar(YO);
                }
            });
            return tm;
        });
    }

    /** El pino de la aldea para los regalos de E-08 (adornado, al fondo). */
    static void ponerPinoAdornado(ServerLevel l) {
        if (!(l.getBlockEntity(PINO) instanceof com.navidad.arbol.PinoBE)) {
            VideoPino.ponerPino(l, PINO);
        }
        adornar(l, PINO);
    }

    /** El pino lleno: adornos en todos sus lugares, las tiras de luces y guirnaldas y la estrella polar. */
    static void adornar(ServerLevel l, BlockPos b) {
        if (!(l.getBlockEntity(b) instanceof com.navidad.arbol.PinoBE be)) {
            Navidad.LOGGER.warn("NAVIDAD_GRABAR no hay pino en {}", b);
            return;
        }
        String[] mas = {"adorno_esfera_roja", "adorno_pajarito", "adorno_campanita", "adorno_esfera_dorada", "adorno_renito", "adorno_copo",
                "adorno_cristal", "adorno_pinguino", "adorno_galleta", "adorno_esfera_azul"};
        for (int i = 0; i < be.lugares.length; i++) {
            be.lugares[i] = mas[i % mas.length];
        }
        be.luces = com.navidad.arbol.PinoBE.MAX_TIRAS;
        be.guirnaldas = com.navidad.arbol.PinoBE.MAX_TIRAS;
        be.punta = "punta_polar";
        be.nivelVisto = com.navidad.arbol.NivelArbol.de(l, b).nivel();
        be.setChanged();
        BlockState st = l.getBlockState(b);
        l.sendBlockUpdated(b, st, st, 3);
    }

    /** P2 abre su regalo (ella no es un jugador: se abre aquí, igual que con un clic; lo que trae le llega al jugador). */
    static void abrirCaja(ServerPlayer sp, BlockPos pos) {
        ServerLevel l = sp.serverLevel();
        BlockState s = l.getBlockState(pos);
        if (s.getBlock() instanceof CajaRegalo && l.getBlockEntity(pos) instanceof CajaRegaloBE be && !s.getValue(CajaRegalo.ABRIENDO)) {
            be.abrir(sp);
            l.setBlock(pos, s.setValue(CajaRegalo.ABRIENDO, true), 3);
            l.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1F, 0.6F);
            l.playSound(null, pos, SoundEvents.WOOL_HIT, SoundSource.BLOCKS, 1F, 1.2F);
        }
    }
}
