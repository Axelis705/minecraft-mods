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
import com.navidad.arbol.NivelArbol;
import com.navidad.arbol.PinoBE;
import com.navidad.arbol.PinoNavidad;
import com.navidad.arbol.PuntosArbol;
import com.navidad.bloque.CajaRegalo;
import com.navidad.entidad.Pinguino;
import com.navidad.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Video 3 · "El reto del pino" (Short vertical): mismo pino, tres minutos; el más bonito se lleva el mejor regalo de Santa. P1 = Axel (el
 * jugador, con su skin) decora en serio y llega a Legendario; P2 = Odette (un {@link Actor}) cuelga un solo adorno y se distrae con un
 * pingüino. A medianoche aparecen los regalos: P1 abre uno épico (luz morada) y el de P2 es común (luz dorada).
 * <p>Escenario {@code navidad_pino} del flujo "Grabar tomas" (mundo nevado): la aldea de Santa en (0, -60, 0) y los dos pinos al sur, en la
 * nieve, con la aldea al fondo. Cada toma con dos intentos (A y B); las tomas donde el pino sube de nivel también con el título del mod
 * ("-titulo").
 * <p>El pino de P1 se arma por etapas (ver {@link #etapa}) para que cada toma del montaje termine justo cuando sube de nivel: T-03 a
 * Precioso, T-04 a Espectacular y T-06 (la estrella polar) a Legendario. T-05 (guirnaldas) no puede subir: de Espectacular (70) al siguiente
 * nivel (100) solo se llega con la estrella.
 */
final class VideoPino {
    private VideoPino() {
    }

    private static final String P1_PIEL = "Axelis705", P2_PIEL = "Odette";
    private static final Actor[] P2 = new Actor[1];
    private static final Supplier<Entity> YO = Protagonista::entidadJugador, ELLA = () -> P2[0] == null ? null : P2[0].entidad();

    /** Los dos pinos (su bloque de abajo): el de P1 al oeste y el de P2 al este, a 5 bloques (los dos caben en la franja vertical de una toma amplia). */
    static final BlockPos B1 = new BlockPos(-3, -60, 42), B2 = new BlockPos(2, -60, 42);
    /** Dónde se para cada uno, enfrente de su pino (viendo al norte). */
    static final Vec3 S1 = new Vec3(-2.5, -60, 44.25), S2 = new Vec3(2.5, -60, 44.25);
    /** Los lugares del pino de P1 que se llenan EN CÁMARA en T-03 (del lado de enfrente, de abajo hacia arriba). */
    private static final int[] RESERVA = {7, 14, 20};
    /** El lugar del único adorno de P2 (al frente, a media altura). */
    private static final int LUGAR_P2 = 8;
    private static final String[] DISTINTOS = {"adorno_esfera_roja", "adorno_esfera_azul", "adorno_esfera_dorada", "adorno_baston",
            "adorno_mono", "adorno_campanita", "adorno_copo", "adorno_galleta", "adorno_pina", "adorno_cristal"};
    /** Los regalos bajo el pino de P1 (el primero, el del frente, es el épico que abre en T-12). */
    static final BlockPos[] REGALOS_P1 = {B1.offset(0, 0, 1), B1.offset(-1, 0, 1), B1.offset(-1, 0, 0), B1.offset(1, 0, 0), B1.offset(1, 0, -1)};
    static final BlockPos REGALO_P2 = B2.offset(0, 0, 1);

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static Vec3 c1() {
        return Vec3.atBottomCenterOf(B1);
    }

    static Vec3 c2() {
        return Vec3.atBottomCenterOf(B2);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_pino", VideoPino::escenario);
    }

    // ------------------------------------------------------------------ ayudas

    private static Toma toma(String nombre, float seg, Grabadora.Camara cam, boolean conJugador) {
        Toma t = new Toma(nombre, seg, cam).sinDestellos().sinAvisos().fov(62F);
        return conJugador ? t.conJugador() : t;
    }

    /**
     * Graba los intentos A y B de una toma (cada uno con su preparación). Con {@code titulo}, también "A-titulo" y "B-titulo": la misma toma
     * con el título del mod en pantalla (la subida de nivel).
     */
    /** Arma una toma con su nombre (intento {@code k}: 0 = A, 1 = B). */
    interface Hacer {
        Toma de(int k, String nombre);
    }

    private static void ab(ClientTest.Script t, String numero, boolean titulo, IntConsumer preparar, long esperar, Hacer toma) {
        for (int v = 0; v < (titulo ? 2 : 1); v++) {
            for (int i = 0; i < 2; i++) {
                final int k = i;
                final boolean conTitulo = v == 1;
                String n = numero + (k == 0 ? "A" : "B") + (conTitulo ? "-titulo" : "");
                if (!Grabadora.quiere(n)) {
                    continue;
                }
                t.add("preparar " + n, esperar, () -> preparar.accept(k));
                Toma tm = toma.de(k, n);
                if (conTitulo) {
                    tm.conTextos();
                }
                Grabadora.grabar(t, tm);
                t.add("soltar " + n, 400, () -> {
                    Grabadora.soltar();
                    Protagonista.get().cortar();
                    if (P2[0] != null) {
                        P2[0].cortar().pararGesto();
                    }
                });
            }
        }
    }

    /** P2 (Odette) en un lugar, viendo hacia {@code mirando} (si no está, la crea). */
    private static Actor p2En(Vec3 donde, float mirando) {
        if (P2[0] == null || P2[0].entidad() == null) {
            P2[0] = Actor.crear("Odette", P2_PIEL, donde, mirando);
        }
        return P2[0].cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().sostener(ItemStack.EMPTY).agacharse(false);
    }

    private static void sinP2() {
        if (P2[0] != null) {
            P2[0].quitar();
        }
        P2[0] = null;
    }

    /** P1 (el jugador) en un lugar (también para el servidor), viendo hacia {@code mirando}. */
    private static Protagonista p1En(ClientTest.Script t, Vec3 donde, float mirando) {
        t.cmd(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 0", donde.x, donde.y, donde.z, mirando));
        return Protagonista.get().cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().agacharse(false);
    }

    private static void mano(ClientTest.Script t, String item) {
        t.cmd("item replace entity @p weapon.mainhand with " + item);
    }

    /** Dónde está el lugar {@code i} de un pino (en el mundo). */
    static Vec3 lugar(BlockPos pino, int i) {
        float[] q = PuntosArbol.LUGARES[i];
        float e = PinoNavidad.ESCALA;
        return Vec3.atBottomCenterOf(pino).add(q[0] * e, q[1] * e, q[2] * e);
    }

    static Vec3 punta(BlockPos pino) {
        float[] q = PuntosArbol.PUNTA;
        float e = PinoNavidad.ESCALA;
        return Vec3.atBottomCenterOf(pino).add(q[0] * e, q[1] * e, q[2] * e);
    }

    /** P1 hace clic en el pino justo en {@code donde} (con lo que trae en la mano), como un jugador: el bloque del pino a esa altura. */
    static void clicPino(BlockPos pino, Vec3 donde) {
        int alto = Math.max(0, Math.min(2, (int) Math.floor(donde.y - pino.getY())));
        Protagonista.usarBloque(pino.above(alto), Direction.SOUTH, donde);
    }

    // ------------------------------------------------------------------ el lugar (servidor)

    /** Pone un pino de Navidad de tres bloques (sin registrarlo a nadie: así Santa no deja regalos solo). */
    static void ponerPino(ServerLevel l, BlockPos b) {
        BlockState abajo = ModRegistry.PINO_NAVIDAD.get().defaultBlockState();
        l.setBlock(b, abajo, 3);
        l.setBlock(b.above(), abajo.setValue(PinoNavidad.HALF, DoubleBlockHalf.UPPER), 3);
        l.setBlock(b.above(2), abajo.setValue(PinoNavidad.HALF, DoubleBlockHalf.UPPER).setValue(PinoNavidad.PUNTA, true), 3);
    }

    static int total(ServerLevel l, BlockPos b) {
        return NivelArbol.de(l, b).total();
    }

    private static boolean reservado(int i) {
        for (int r : RESERVA) {
            if (r == i) {
                return true;
            }
        }
        return false;
    }

    /** Cuelga un adorno (sin festejo) en el primer lugar libre que no esté reservado para la cámara. */
    private static boolean colgarCallado(PinoBE be, String id) {
        for (int i = 0; i < be.lugares.length; i++) {
            if (be.lugares[i].isEmpty() && !reservado(i)) {
                be.lugares[i] = id;
                return true;
            }
        }
        return false;
    }

    /**
     * El pino de P1 como debe estar antes de cada toma (sin festejar: el nivel ya "visto" es el que tiene, así solo se festeja la subida que
     * pasa en cámara):
     * <ol start="0">
     *     <li>pelón (T-02)</li>
     *     <li>Bonito, 33 puntos: 10 adornos distintos + los de la casa (T-03 cuelga 3 raros distintos: 38, 43, 48 → Precioso)</li>
     *     <li>Precioso, 60–62 puntos (T-04 pone 3 tiras de luces: +4, +3, +3 → 70, Espectacular)</li>
     *     <li>Espectacular, 70–72, con luces (T-05 pone 3 guirnaldas: +3, +2, +2; no sube)</li>
     *     <li>84–87, con luces y guirnaldas (T-06 pone la estrella polar: +16 → Legendario)</li>
     *     <li>terminado: Legendario, con la estrella polar y todos los lugares llenos (T-07 en adelante)</li>
     * </ol>
     */
    static void etapa(ServerLevel l, int e) {
        if (!(l.getBlockEntity(B1) instanceof PinoBE be)) {
            Navidad.LOGGER.warn("NAVIDAD_GRABAR no está el pino de P1 en {}", B1);
            return;
        }
        Arrays.fill(be.lugares, "");
        be.luces = 0;
        be.guirnaldas = 0;
        be.punta = "";
        if (e >= 1) {
            for (String id : DISTINTOS) {
                colgarCallado(be, id);
            }
            while (total(l, B1) < 33 && colgarCallado(be, "adorno_esfera_roja")) {
                // relleno de 1 punto
            }
        }
        int t1 = total(l, B1);
        if (e >= 2) {
            be.lugares[RESERVA[0]] = "adorno_pajarito";
            be.lugares[RESERVA[1]] = "adorno_pinguino";
            be.lugares[RESERVA[2]] = "adorno_renito";
            while (total(l, B1) + 4 <= 62 && colgarCallado(be, "adorno_cristal")) {
                // de 4 en 4
            }
            while (total(l, B1) < 60 && colgarCallado(be, "adorno_esfera_roja")) {
                // y de 1 en 1
            }
        }
        if (e >= 3) {
            be.luces = PinoBE.MAX_TIRAS;
        }
        if (e >= 4) {
            be.guirnaldas = PinoBE.MAX_TIRAS;
            while (total(l, B1) < 84 && colgarCallado(be, "adorno_cristal")) {
                // de 4 en 4
            }
        }
        if (e >= 5) {
            be.punta = "punta_polar";
            String[] mas = {"adorno_pajarito", "adorno_campanita", "adorno_renito", "adorno_copo", "adorno_pinguino", "adorno_esfera_dorada",
                    "adorno_galleta", "adorno_esfera_azul"};
            for (int i = 0, k = 0; i < be.lugares.length; i++) {
                if (be.lugares[i].isEmpty()) {
                    be.lugares[i] = mas[k++ % mas.length];
                }
            }
        }
        NivelArbol.Estado es = NivelArbol.de(l, B1);
        be.nivelVisto = es.nivel();
        be.setChanged();
        BlockState st = l.getBlockState(B1);
        l.sendBlockUpdated(B1, st, st, 3);
        Navidad.LOGGER.info("NAVIDAD_GRABAR pino de P1 etapa {}: {} puntos (antes de los de T-03: {}), nivel {}, casa {}", e, es.total(), t1,
                es.nivel(), es.casa());
    }

    /** El pino de P2: pelón o con su único adorno (Arbolito). */
    static void pinoP2(ServerLevel l, boolean conAdorno) {
        if (!(l.getBlockEntity(B2) instanceof PinoBE be)) {
            return;
        }
        Arrays.fill(be.lugares, "");
        be.luces = 0;
        be.guirnaldas = 0;
        be.punta = "";
        if (conAdorno) {
            be.lugares[LUGAR_P2] = "adorno_esfera_roja";
        }
        be.nivelVisto = NivelArbol.de(l, B2).nivel();
        be.setChanged();
        BlockState st = l.getBlockState(B2);
        l.sendBlockUpdated(B2, st, st, 3);
    }

    /** P2 cuelga su adorno (ella no es un jugador: se cuelga aquí, con el mismo sonido y brillitos que al colgarlo de verdad). */
    static void p2Cuelga(ServerLevel l) {
        pinoP2(l, true);
        Vec3 p = lugar(B2, LUGAR_P2);
        l.sendParticles(ParticleTypes.END_ROD, p.x, p.y - 0.1, p.z, 5, 0.05, 0.05, 0.05, 0.015);
        l.playSound(null, B2, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.55F);
    }

    /** Quita las cajas de regalo de alrededor de los pinos. */
    static void sinRegalos(ServerLevel l) {
        for (BlockPos q : BlockPos.betweenClosed(B1.offset(-3, -1, -3), B2.offset(3, 2, 3))) {
            if (l.getBlockState(q).is(ModRegistry.CAJA_REGALO.get())) {
                l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** Las cajas de regalo de medianoche: varias bajo el pino de P1 (la del frente, épica) y una sola bajo el de P2 (común). */
    static void regalo(ServerLevel l, BlockPos q, int cual, boolean efecto) {
        String yo = l.getServer().getPlayerList().getPlayers().isEmpty() ? "" : l.getServer().getPlayerList().getPlayers().get(0).getGameProfile().getName();
        ItemStack dentro = switch (cual) {
            case 0 -> new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
            case 1 -> new ItemStack(Items.DIAMOND, 3);
            case 2 -> new ItemStack(Items.EMERALD, 5);
            case 3 -> new ItemStack(Items.GOLD_INGOT, 4);
            case 4 -> new ItemStack(Items.AMETHYST_SHARD, 6);
            default -> new ItemStack(Items.COOKIE);
        };
        Direction mira = cual == 5 || cual == 0 ? Direction.SOUTH : cual % 2 == 0 ? Direction.EAST : Direction.WEST;
        l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
        CajaRegalo.poner(l, q, mira, dentro, "Santa", yo, new int[]{0, 2, 1, 3, 2, 1}[cual]);
        if (efecto) {
            com.axeliscore.fx.Efectos.lanzar(l, Navidad.MODID + ":regalo_santa", Vec3.atBottomCenterOf(q));
        }
    }

    static void todosLosRegalos(ServerLevel l) {
        sinRegalos(l);
        for (int i = 0; i < REGALOS_P1.length; i++) {
            regalo(l, REGALOS_P1[i], i, false);
        }
        regalo(l, REGALO_P2, 5, false);
    }

    /** El pingüino: con su cabeza (camina, para seguirlo) o quieto en su lugar. */
    static void pinguino(ServerLevel l, Vec3 donde, float mirando, boolean quieto) {
        for (Pinguino p : l.getEntitiesOfClass(Pinguino.class, new AABB(B1).inflate(40))) {
            p.discard();
        }
        Pinguino p = ModRegistry.PINGUINO.get().create(l);
        if (p == null) {
            return;
        }
        p.moveTo(donde.x, donde.y, donde.z, mirando, 0);
        p.setYHeadRot(mirando);
        p.yBodyRot = mirando;
        p.setPersistenceRequired();
        p.setNoAi(quieto);
        l.addFreshEntity(p);
    }

    /** El pingüino camina hacia {@code a} (se lo vuelve a pedir seguido: así no se le olvida ni pasea por su cuenta). */
    static void pinguinoA(Vec3 a, double vel) {
        Prueba.sv(sp -> {
            for (Pinguino p : sp.serverLevel().getEntitiesOfClass(Pinguino.class, new AABB(B1).inflate(40))) {
                if (p.distanceToSqr(a) < 0.35) {
                    p.getNavigation().stop();
                } else {
                    p.getNavigation().moveTo(a.x, a.y, a.z, vel);
                }
            }
        });
    }

    static Pinguino elPinguino() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc.level == null ? null : VideoNavidad.cerca(Pinguino.class, mc.player.position());
    }

    /** Que salga una estrella fugaz dentro de {@code ticks} (en Nochebuena salen solas cada 7 a 20 s: muy poco para una toma). */
    static void fugazEn(int ticks) {
        try {
            java.lang.reflect.Field f = CieloNavidad.class.getDeclaredField("siguienteFugaz");
            f.setAccessible(true);
            f.setInt(null, Math.max(1, ticks));
        } catch (ReflectiveOperationException ex) {
            Navidad.LOGGER.warn("NAVIDAD_GRABAR no se pudo pedir la estrella fugaz: {}", ex.toString());
        }
    }

    // ------------------------------------------------------------------ el escenario

    static void escenario(ClientTest.Script t) {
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
            t.cmd("navidad ciclo dias 4");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 0 0");
        });
        t.add("aldea", 8000, () -> t.cmd("navidad aldea sin_gente"));
        t.add("ir al lugar", 4000, () -> t.cmd("tp @a 0.5 -60 47.5 180 10"));
        t.add("los dos pinos, faroles y adornos de la casa de P1", 2500, () -> Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            // el lugar libre (nada de la aldea cerca: sus bloques navideños contarían para los pinos)
            for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-14, -60, 34), new BlockPos(14, -52, 56))) {
                if (!l.getBlockState(q).isAir()) {
                    l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            ponerPino(l, B1);
            ponerPino(l, B2);
            // faroles normales (no cuentan como adornos navideños): atrás en medio y a los lados
            for (int[] f : new int[][]{{0, 39}, {-9, 46}, {8, 46}}) {
                l.setBlock(new BlockPos(f[0], -60, f[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                l.setBlock(new BlockPos(f[0], -59, f[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                l.setBlock(new BlockPos(f[0], -58, f[1]), Blocks.LANTERN.defaultBlockState(), 3);
            }
            // los adornos de la casa de P1: atrás y a su izquierda (a más de 5 bloques del pino de P2, para que a ella no le cuenten)
            String[][] deco = {{"esfera_roja", "-6", "41"}, {"esfera_dorada", "-5", "39"}, {"farolito", "-6", "43"}, {"esfera_verde", "-4", "39"},
                    {"esfera_plata", "-7", "42"}};
            for (String[] d : deco) {
                Block b = com.navidad.bloque.deco.Deco.block(d[0]);
                if (b != null) {
                    l.setBlock(new BlockPos(Integer.parseInt(d[1]), -60, Integer.parseInt(d[2])), b.defaultBlockState(), 3);
                } else {
                    Navidad.LOGGER.warn("NAVIDAD_GRABAR no existe el adorno {}", d[0]);
                }
            }
            etapa(l, 0);
            pinoP2(l, false);
        }));
        t.add("nochebuena", 2500, () -> t.cmd("navidad nochebuena"));
        t.add("hud", 1500, () -> {
            t.hud(false);
            Pieles.ponerJugador(P1_PIEL);
        });

        tomas(t);

        t.add("fin", 800, () -> {
            CieloNavidad.forzar = -1;
            Pieles.ponerJugador(P1_PIEL);
            sinP2();
            Protagonista.soltar();
        });
    }

    private static void tomas(ClientTest.Script t) {
        // ---------------------------------------------------------- T-02 · al atardecer, sobre el hombro: llegan a sus pinos pelones
        ab(t, "T-02", false, k -> {
            t.cmd("time set 12300");
            limpiar(t);
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 0);
                pinoP2(sp.serverLevel(), false);
                sinRegalos(sp.serverLevel());
                pinguino(sp.serverLevel(), v(60, -60, 60), 0, true);
            });
            mano(t, "minecraft:air");
            p1En(t, v(-1.5, -60, 51.6), 180F);
            p2En(v(1.6, -60, 52.6), 180F);
        }, 2200, (k, n) -> toma(n, 6F,
                k == 0 ? Camarografo.hombro(YO).lado(-0.75F).distancia(2.6F).altura(2.0F).mira(1.5F).adelante(3F).suave(0.7F).rumboFijo()
                        : Camarografo.hombro(YO).lado(-0.95F).distancia(3.0F).altura(2.4F).mira(1.4F).adelante(3F).suave(0.7F).rumboFijo(), true)
                .en(0.4F, () -> Protagonista.get().caminar(S1).mirar(c1().add(0, 1.6, 0)))
                .en(0.85F, () -> P2[0].caminar(v(1.3, -60, 47.6)).caminar(S2).mirar(c2().add(0, 1.6, 0)))
                .en(3.9F, () -> Protagonista.get().mirar(ELLA))
                .en(4.4F, () -> P2[0].mirar(YO))
                .en(5.0F, () -> {
                    Protagonista.get().mirar(c1().add(0, 1.6, 0));
                    P2[0].gesto(Gestos.ASENTIR);
                }));

        // ---------------------------------------------------------- T-03 a T-06 · el montaje de P1 (de lado), cada una termina al subir de nivel
        // T-03 · adornos 3D (3 raros distintos en el frente): sube a Precioso con el tercero
        String[] t03 = {"navidad:adorno_pajarito", "navidad:adorno_pinguino", "navidad:adorno_renito"};
        ab(t, "T-03", true, k -> preparaMontaje(t, 1), 2200, (k, n) -> {
            Toma tm = toma(n, 4F, camaraLado(k), true);
            for (int i = 0; i < 3; i++) {
                final int ii = i;
                float s = 0.2F + i * 1.05F;
                tm.en(s, () -> {
                    mano(t, t03[ii]);
                    Protagonista.get().mirar(lugar(B1, RESERVA[ii]));
                });
                tm.en(s + 0.55F, () -> clicPino(B1, lugar(B1, RESERVA[ii])));
            }
            return tm;
        });
        // T-04 · tres tiras de luces: sube a Espectacular con la tercera
        ab(t, "T-04", true, k -> preparaMontaje(t, 2), 2200, (k, n) -> {
            Toma tm = toma(n, 4F, camaraLado(k), true);
            tm.en(0.15F, () -> mano(t, "navidad:adorno_luces 3"));
            Vec3[] dondes = {lugar(B1, 0).add(0.1, 0.25, 0), lugar(B1, 8).add(0, 0.2, 0), lugar(B1, 15).add(0, 0.15, 0)};
            for (int i = 0; i < 3; i++) {
                final Vec3 d = dondes[i];
                float s = 0.35F + i * 1.05F;
                tm.en(s, () -> Protagonista.get().mirar(d));
                tm.en(s + 0.5F, () -> clicPino(B1, d));
            }
            return tm;
        });
        // T-05 · tres guirnaldas doradas (de Espectacular no se puede subir más hasta la estrella)
        ab(t, "T-05", false, k -> preparaMontaje(t, 3), 2200, (k, n) -> {
            Toma tm = toma(n, 4F, camaraLado(k), true);
            tm.en(0.15F, () -> mano(t, "navidad:adorno_guirnalda 3"));
            Vec3[] dondes = {lugar(B1, 7).add(0, 0.2, 0), lugar(B1, 14).add(0, 0.1, 0), lugar(B1, 20).add(0, 0.1, 0)};
            for (int i = 0; i < 3; i++) {
                final Vec3 d = dondes[i];
                float s = 0.35F + i * 1.05F;
                tm.en(s, () -> Protagonista.get().mirar(d));
                tm.en(s + 0.5F, () -> clicPino(B1, d));
            }
            return tm;
        });
        // T-06 · primer plano: corona con la estrella polar de cristal y llega a Legendario
        ab(t, "T-06", true, k -> preparaMontaje(t, 4), 2200, (k, n) -> toma(n, 4F,
                k == 0 ? Grabadora.mover(c1().add(2.45, 2.2, 1.15), c1().add(2.1, 2.45, 0.95), c1().add(0, 2.75, 0.25), c1().add(0, 3.0, 0.15), 4F)
                        : Grabadora.mover(c1().add(-1.6, 0.9, 2.9), c1().add(-1.4, 1.0, 2.6), c1().add(0.1, 2.5, 0.3), c1().add(0, 2.85, 0.15), 4F), true)
                .en(0.15F, () -> {
                    mano(t, "navidad:punta_polar");
                    Protagonista.get().mirar(punta(B1));
                })
                .en(1.25F, () -> Protagonista.get().saltar())
                .en(1.45F, () -> clicPino(B1, punta(B1)))
                .en(2.6F, () -> Protagonista.get().mirar(punta(B1).add(0, 0.6, 0))));

        // ---------------------------------------------------------- T-07 · aérea que sube: el pino de P1 terminado
        ab(t, "T-07", false, k -> {
            t.cmd("time set 12800");
            limpiar(t);
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), false);
            });
            mano(t, "minecraft:air");
            p1En(t, c1().add(-1.35, 0, 1.55), 150F).mirar(c1().add(0, 2.0, 0));
            p2En(S2, 180F).mirar(c2().add(0, 1.6, 0));
        }, 2200, (k, n) -> toma(n, 6F,
                k == 0 ? Grabadora.mover(c1().add(1.2, 0.8, 3.1), c1().add(3.6, 6.4, 7.6), c1().add(0, 1.5, 0), c1().add(0, 1.9, 0), 6F)
                        : Grabadora.mover(c1().add(1.9, 1.1, 2.4), c1().add(5.2, 6.8, 5.6), c1().add(0, 1.7, 0), c1().add(0, 1.9, 0), 6F), true)
                .en(2.6F, () -> Protagonista.get().mirar(punta(B1)))
                .en(4.4F, () -> Protagonista.get().gesto(Gestos.ASENTIR)));

        // ---------------------------------------------------------- T-08 · de frente a P2: cuelga UN adorno y se queda viendo su pino
        ab(t, "T-08", false, k -> {
            t.cmd("time set 12800");
            limpiar(t);
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), false);
            });
            p1En(t, S1, 180F).mirar(c1().add(0, 1.6, 0));
            p2En(S2, 180F).sostener(new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                    new net.minecraft.resources.ResourceLocation(Navidad.MODID, "adorno_esfera_roja")))).mirar(lugar(B2, LUGAR_P2));
        }, 2200, (k, n) -> toma(n, 5F,
                k == 0 ? Camarografo.tripode(c2().add(2.4, 1.5, 0.35), ELLA).mira(1.45F).suave(0.8F)
                        : Camarografo.tripode(c2().add(-2.3, 1.35, 0.45), ELLA).mira(1.4F).suave(0.8F), false)
                .en(0.9F, () -> P2[0].golpear())
                .en(1.05F, () -> {
                    Prueba.sv(sp -> p2Cuelga(sp.serverLevel()));
                    P2[0].sostener(ItemStack.EMPTY);
                })
                .en(1.6F, () -> P2[0].mirar(c2().add(0, 1.9, 0)))
                .en(3.2F, () -> P2[0].gesto(Gestos.ASENTIR)));

        // ---------------------------------------------------------- T-09 · de lado: llega el pingüino, P2 lo sigue y se agacha junto a él
        Vec3 pingFin = v(4.75, -60, 45.95);
        ab(t, "T-09", false, k -> {
            t.cmd("time set 12800");
            limpiar(t);
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                pinguino(sp.serverLevel(), v(7.4, -60, 46.0), 90F, false);
            });
            p1En(t, S1, 180F).mirar(c1().add(0, 1.6, 0));
            p2En(S2, 180F).mirar(c2().add(0, 1.6, 0));
        }, 2500, (k, n) -> {
            Toma tm = toma(n, 8F,
                    k == 0 ? Camarografo.tripode(v(3.7, -58.5, 51.4), ELLA, VideoPino::elPinguino).mira(0.9F).suave(1.2F)
                            : Camarografo.tripode(v(0.9, -58.4, 50.6), ELLA, VideoPino::elPinguino).mira(0.85F).suave(1.2F), false);
            for (float s = 0.1F; s < 5.2F; s += 0.25F) {
                tm.en(s, () -> pinguinoA(pingFin, 0.9));
            }
            tm.en(1.3F, () -> P2[0].mirar(VideoPino::elPinguino))
                    .en(2.3F, () -> P2[0].caminar(v(3.85, -60, 45.75)).mirar(VideoPino::elPinguino))
                    .en(4.6F, () -> P2[0].agacharse(true))
                    .en(6.4F, () -> P2[0].gesto(Gestos.FESTEJAR));
            return agachada(tm, 4.7F, 8F);
        });

        // ---------------------------------------------------------- T-10 · el cielo de Nochebuena (baja mirando al cielo): aurora, estrella, fugaces y Santa
        ab(t, "T-10", false, k -> {
            t.cmd("time set 17200");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                pinguino(sp.serverLevel(), v(6.6, -60, 45.2), -90F, true);
            });
            sinP2();
            // el jugador (no sale) cerca de la cámara: la nieve y las chispitas caen alrededor de él
            p1En(t, k == 0 ? v(0.0, -60, 49.5) : v(0.0, -60, 36.5), 180F);
        }, 4500, (k, n) -> toma(n, 8F,
                k == 0 ? Grabadora.mover(v(0.0, -53.5, 52.5), v(0.0, -57.6, 51.0), v(0.0, -27.0, 12.0), v(0.0, -57.4, 40.0), 8F)
                        : Grabadora.mover(v(0.0, -54.0, 33.0), v(0.0, -57.8, 34.6), v(40.0, -33.0, 73.0), v(0.0, -57.8, 43.0), 8F), false)
                .en(0.1F, () -> fugazEn(30))
                .en(0.2F, () -> VideoGloton.trineoPor(k == 0 ? v(0.5, -60, 22) : v(14, -60, 60), k == 0 ? 0.0 : Math.PI, 34, k == 0 ? 26 : 24))
                .en(3.0F, () -> fugazEn(25)));

        // ---------------------------------------------------------- T-11 · medianoche, encuadre amplio: aparecen los regalos
        ab(t, "T-11", false, k -> {
            t.cmd("time set 18000");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                sinRegalos(sp.serverLevel());
                pinguino(sp.serverLevel(), v(60, -60, 60), 0, true);
            });
            sinP2();
            p1En(t, v(0.0, -60, 51.5), 180F);
        }, 3000, (k, n) -> {
            Toma tm = toma(n, 6F,
                    k == 0 ? Grabadora.mover(v(0.0, -55.4, 54.6), v(0.0, -55.9, 53.4), v(0.0, -58.4, 42.6), v(0.0, -58.6, 42.6), 6F)
                            : Grabadora.mover(v(-5.5, -56.6, 53.4), v(-4.9, -56.9, 52.5), v(0.3, -58.4, 42.6), v(0.3, -58.6, 42.6), 6F), false);
            for (int i = 0; i < REGALOS_P1.length; i++) {
                final int ii = i;
                tm.en(1.1F + i * 0.28F, () -> Prueba.sv(sp -> {
                    regalo(sp.serverLevel(), REGALOS_P1[ii], ii, true);
                    if (ii == 0) {
                        sp.serverLevel().playSound(null, B1, ModRegistry.CASCABELES.get(), SoundSource.BLOCKS, 1F, 1F);
                    }
                }));
            }
            tm.en(3.1F, () -> Prueba.sv(sp -> {
                regalo(sp.serverLevel(), REGALO_P2, 5, true);
                sp.serverLevel().playSound(null, B2, ModRegistry.CASCABELES.get(), SoundSource.BLOCKS, 1F, 1.05F);
            }));
            return tm;
        });

        // ---------------------------------------------------------- T-12 · primer plano: P1 abre su regalo épico (luz morada)
        ab(t, "T-12", false, k -> {
            t.cmd("time set 18300");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                todosLosRegalos(sp.serverLevel());
            });
            sinP2();
            mano(t, "minecraft:air");
            p1En(t, c1().add(0, 0, 2.05), 180F).mirar(Vec3.atCenterOf(REGALOS_P1[0]));
        }, 2500, (k, n) -> toma(n, 9F,
                k == 0 ? Grabadora.mover(c1().add(1.95, 1.05, 2.05), c1().add(1.65, 0.95, 1.85), c1().add(0, 0.75, 1.3), c1().add(0, 0.85, 1.25), 9F)
                        : Grabadora.mover(c1().add(-1.85, 1.15, 2.6), c1().add(-1.6, 1.05, 2.35), c1().add(0.05, 0.7, 1.3), c1().add(0.05, 0.85, 1.25), 9F), true)
                .en(0.4F, () -> Protagonista.get().agacharse(true))
                .en(1.3F, () -> Protagonista.usarBloque(REGALOS_P1[0], Direction.UP, Vec3.atCenterOf(REGALOS_P1[0]).add(0, 0.25, 0)))
                .en(2.0F, () -> Protagonista.get().mirar(Vec3.atCenterOf(REGALOS_P1[0]).add(0, 1.4, 0)))
                .en(4.3F, () -> Protagonista.get().agacharse(false))
                .en(4.8F, () -> Protagonista.get().gesto(Gestos.FESTEJAR)));

        // ---------------------------------------------------------- T-13 · primer plano: el regalo de P2 (lo abre el jugador con la skin de Odette)
        ab(t, "T-13", false, k -> {
            t.cmd("time set 18300");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                todosLosRegalos(sp.serverLevel());
            });
            sinP2();
            Pieles.ponerJugador(P2_PIEL);
            mano(t, "minecraft:air");
            p1En(t, c2().add(0, 0, 2.05), 180F).mirar(Vec3.atCenterOf(REGALO_P2));
        }, 2500, (k, n) -> toma(n, 6F,
                k == 0 ? Grabadora.mover(c2().add(1.95, 1.05, 2.05), c2().add(1.65, 0.95, 1.85), c2().add(0, 0.75, 1.3), c2().add(0, 0.85, 1.25), 6F)
                        : Grabadora.mover(c2().add(-1.9, 1.1, 2.1), c2().add(-1.65, 1.0, 1.9), c2().add(0, 0.75, 1.3), c2().add(0, 0.85, 1.25), 6F), true)
                .en(0.4F, () -> Protagonista.get().agacharse(true))
                .en(1.1F, () -> Protagonista.usarBloque(REGALO_P2, Direction.UP, Vec3.atCenterOf(REGALO_P2).add(0, 0.25, 0)))
                .en(1.8F, () -> Protagonista.get().mirar(Vec3.atCenterOf(REGALO_P2).add(0, 1.3, 0)))
                .en(3.9F, () -> Protagonista.get().agacharse(false))
                .en(4.3F, () -> Protagonista.get().gesto(Gestos.ENCOGERSE)));
        t.add("skin de Axel otra vez", 1200, () -> Pieles.ponerJugador(P1_PIEL));

        // ---------------------------------------------------------- T-14 · final, de frente: P2 agachada con el pingüino; P1 al fondo con su pino brillante
        ab(t, "T-14", false, k -> {
            t.cmd("time set 18600");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                sinRegalos(sp.serverLevel());
                pinguino(sp.serverLevel(), v(4.55, -60, 44.45), 60F, true);
            });
            Pieles.ponerJugador(P1_PIEL);
            p1En(t, v(-1.6, -60, 44.3), 160F).mirar(c1().add(0, 2.2, 0));
            p2En(v(3.8, -60, 45.3), -66F).agacharse(true).mirar(() -> elPinguino());
        }, 3000, (k, n) -> agachada(toma(n, 6F,
                k == 0 ? Camarografo.tripode(v(6.75, -58.85, 46.6), ELLA).mira(0.9F).suave(0.9F)
                        : Camarografo.tripode(v(7.4, -58.3, 47.9), ELLA).mira(0.8F).suave(0.9F), true)
                .en(1.2F, () -> P2[0].mirarCamara())
                .en(1.9F, () -> P2[0].gesto(Gestos.FESTEJAR))
                .en(3.4F, () -> P2[0].mirar(() -> elPinguino()))
                .en(2.6F, () -> Protagonista.get().gesto(Gestos.ASENTIR)), 0F, 6F));

        // ---------------------------------------------------------- T-01 · gancho (se graba al final): los dos pinos terminados, de noche
        ab(t, "T-01", false, k -> {
            t.cmd("time set 17000");
            limpiar(t);
            CieloNavidad.forzar = 1F;
            Prueba.sv(sp -> {
                etapa(sp.serverLevel(), 5);
                pinoP2(sp.serverLevel(), true);
                sinRegalos(sp.serverLevel());
                pinguino(sp.serverLevel(), v(3.4, -60, 44.85), 20F, true);
            });
            Pieles.ponerJugador(P1_PIEL);
            p1En(t, S1, 0F);
            p2En(S2, 0F);
        }, 3000, (k, n) -> toma(n, 6F,
                k == 0 ? Grabadora.mover(v(0.0, -56.6, 54.4), v(0.0, -57.3, 52.6), v(0.0, -58.3, 42.8), v(0.0, -58.35, 42.8), 6F)
                        : Grabadora.mover(v(-1.6, -59.0, 53.0), v(-1.1, -58.6, 51.6), v(0.2, -57.6, 42.6), v(0.2, -57.8, 42.6), 6F), true)
                .en(0.8F, () -> Protagonista.get().mirar(c2().add(0, 1.5, 0)))
                .en(1.3F, () -> P2[0].mirar(() -> elPinguino()))
                .en(3.0F, () -> Protagonista.get().mirarCamara())
                .en(3.6F, () -> P2[0].mirarCamara())
                .en(4.2F, () -> P2[0].gesto(Gestos.ENCOGERSE)));
    }

    /**
     * P2 agachada de {@code desde} a {@code hasta} segundos de la toma: en cada cuadro (al actor no le baja la pose de agachado solo; así se
     * dibuja agachada).
     */
    private static Toma agachada(Toma tm, float desde, float hasta) {
        for (float s = desde; s <= hasta; s += 1F / Grabadora.FPS) {
            tm.en(s, () -> {
                Entity e = ELLA.get();
                if (e != null) {
                    e.setShiftKeyDown(true);
                    e.setPose(net.minecraft.world.entity.Pose.CROUCHING);
                }
            });
        }
        return tm;
    }

    /** Sin trineos, regalos cayendo, cosas sueltas ni slimes (salen solos en el mundo plano). */
    private static void limpiar(ClientTest.Script t) {
        VideoGloton.limpiarCielo(t);
        t.cmd("kill @e[type=minecraft:slime]");
    }

    /** Antes de cada toma del montaje: el pino de P1 en su etapa, P2 junto a su pino pelón, de tarde. */
    private static void preparaMontaje(ClientTest.Script t, int etapa) {
        t.cmd("time set 12500");
        limpiar(t);
        CieloNavidad.forzar = -1F;
        Prueba.sv(sp -> {
            etapa(sp.serverLevel(), etapa);
            pinoP2(sp.serverLevel(), false);
            sinRegalos(sp.serverLevel());
        });
        mano(t, "minecraft:air");
        p1En(t, S1, 180F).mirar(c1().add(0, 1.4, 0));
        p2En(S2, 180F).mirar(c2().add(0, 1.6, 0));
    }

    /** La cámara de lado del montaje: A desde el este (entre los dos pinos), B en diagonal desde enfrente a la derecha. */
    private static Grabadora.Camara camaraLado(int k) {
        return k == 0 ? Camarografo.lado(YO).angulo(90).distancia(3.7F).altura(1.9F).mira(2.0F).adelante(0.95F).suave(0.8F).rumboFijo()
                : Camarografo.lado(YO).angulo(128).distancia(4.1F).altura(2.2F).mira(1.95F).adelante(0.9F).suave(0.8F).rumboFijo();
    }
}
