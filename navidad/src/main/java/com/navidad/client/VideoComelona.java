package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Protagonista;
import com.navidad.Navidad;
import com.navidad.entidad.Buho;
import com.navidad.entidad.HombreJengibre;
import com.navidad.entidad.Pinguino;
import com.navidad.entidad.RegaloCayendo;
import com.navidad.entidad.Reno;
import com.navidad.entidad.TrineoSanta;
import com.navidad.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Video 1 · Nochebuena "La Comelona": las tomas que se regrabaron (v2) y las nuevas, en tercera persona y a 60 cuadros por segundo.
 * P1 = Axelis (el jugador, con su skin), P2 = Odette (un {@link Actor}). Con los movimientos naturales del Core 1.9.1: caminan con sus
 * piernas acelerando y frenando, abren las puertas y rodean los muebles, siempre a un bloque uno del otro, voltean en 0.3 a 0.5 s, se
 * desfasan y miran a los lados; la cámara sigue con un poquito de retraso y un balanceo de mano casi invisible.
 * <ul>
 *     <li>{@code navidad_comelona_antes} (la llanura normal; flujo "Grabar tomas" con bioma plains, piso grass_block y naturaleza si):
 *     T-02v2.</li>
 *     <li>{@code navidad_comelona} (la aldea de Santa en el mundo nevado): T-04v2, T-05v2, T-06v2, T-07v2, T-09v2-P1 y -P2, y las
 *     nuevas T-13 a
 *     T-19.</li>
 * </ul>
 */
final class VideoComelona {
    private VideoComelona() {
    }

    private static final String P2_PIEL = "Odette";
    private static final Actor[] P2 = new Actor[1];
    private static final Supplier<Entity> YO = Protagonista::entidadJugador, ELLA = () -> P2[0] == null ? null : P2[0].entidad();
    /** La puerta de la casa de Santa (la mitad de abajo). */
    private static final BlockPos PUERTA = new BlockPos(0, -60, -17);
    /** Dónde caen y se ganan el regalo (T-05v2) y la venganza (T-17). */
    private static final Vec3 REGALO = new Vec3(0.5, -60, 40.5);
    private static final Vec3 PINGUINO0 = new Vec3(12.5, -60, 52.5), FOCA0 = new Vec3(-10.5, -60, 52.5), BUHO0 = new Vec3(-12.5, -47.0, 58.5),
            RENO0 = new Vec3(-24.5, -45.0, 24.5);
    /** Lejos de todo (para cuando P1 no sale en la toma). */
    private static final Vec3 FUERA = new Vec3(22.5, -60, -8.5);

    /** Algo que se hace en cada tick del cliente o del servidor durante una toma (el regalo que baja derecho, el reno, el búho...). */
    private static volatile Runnable cadaTickCliente, cadaTickServidor;
    /** (Servidor) el animal de la toma. */
    private static Entity animal;
    /** T-05v2: P1 ya saltó por el regalo / ya lo atrapó. */
    private static boolean salto, atrapo;

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_comelona_antes", VideoComelona::antes);
        ClientTest.scenario(Navidad.MODID + "_comelona", VideoComelona::aldea);
        MinecraftForge.EVENT_BUS.addListener(VideoComelona::tickCliente);
        MinecraftForge.EVENT_BUS.addListener(VideoComelona::tickServidor);
    }

    private static void tickCliente(TickEvent.ClientTickEvent e) {
        Runnable r = cadaTickCliente;
        if (e.phase == TickEvent.Phase.START && r != null) {
            try {
                r.run();
            } catch (RuntimeException ex) {
                Navidad.LOGGER.warn("NAVIDAD_GRABAR cada tick (cliente): {}", ex.toString());
            }
        }
    }

    private static void tickServidor(TickEvent.ServerTickEvent e) {
        Runnable r = cadaTickServidor;
        if (e.phase == TickEvent.Phase.START && r != null) {
            try {
                r.run();
            } catch (RuntimeException ex) {
                Navidad.LOGGER.warn("NAVIDAD_GRABAR cada tick (servidor): {}", ex.toString());
            }
        }
    }

    // ------------------------------------------------------------------ lo de todas las tomas

    /** Las reglas de este video en cada toma: sin destellos ni avisos, una vista un poco cerrada. */
    private static Toma toma(String nombre, float seg, Grabadora.Camara cam, boolean conJugador) {
        Toma t = new Toma(nombre, seg, cam).sinDestellos().sinAvisos().fov(62F);
        return conJugador ? t.conJugador() : t;
    }

    /** Graba los dos intentos (A y B) de una toma, cada uno con su preparación. */
    private static void ab(ClientTest.Script t, String numero, IntConsumer preparar, long esperar, Function<Integer, Toma> toma) {
        for (int i = 0; i < 2; i++) {
            final int k = i;
            String n = numero + (k == 0 ? "A" : "B");
            if (!Grabadora.quiere(n)) {
                continue;
            }
            t.add("preparar " + n, esperar, () -> {
                cadaTickCliente = null;
                cadaTickServidor = null;
                preparar.accept(k);
            });
            Grabadora.grabar(t, toma.apply(k));
            t.add("soltar " + n, 400, () -> {
                cadaTickCliente = null;
                cadaTickServidor = null;
                Grabadora.soltar();
                Protagonista.get().cortar().natural().volteo(280);
                if (P2[0] != null) {
                    P2[0].cortar().natural().volteo(280).pararGesto();
                }
            });
        }
    }

    private static String ab(String numero, int k) {
        return numero + (k == 0 ? "A" : "B");
    }

    /** P2 (Odette) en un lugar, viendo hacia {@code mirando} (si no está, la crea). */
    private static Actor p2En(Vec3 donde, float mirando) {
        if (P2[0] == null || P2[0].entidad() == null) {
            P2[0] = Actor.crear("Odette", P2_PIEL, donde, mirando);
        }
        return P2[0].cortar().natural().volteo(280).pararGesto().ponerEn(donde, mirando).mirarAdelante().sostener(ItemStack.EMPTY)
                .agacharse(false);
    }

    /** P1 (el jugador) en un lugar (también para el servidor), viendo hacia {@code mirando}. */
    private static Protagonista p1En(ClientTest.Script t, Vec3 donde, float mirando) {
        t.cmd(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 0", donde.x, donde.y, donde.z, mirando));
        return Protagonista.get().cortar().natural().volteo(280).pararGesto().ponerEn(donde, mirando).mirarAdelante().agacharse(false);
    }

    private static void sinActores() {
        Actor.quitarTodos();
        P2[0] = null;
    }

    /**
     * La puerta de la casa de Santa cerrada (como la pone la aldea). Se cierra en el servidor: con {@code setblock} no se puede (cada mitad
     * copia si está abierta de la otra al ponerse).
     */
    private static void puertaCerrada(ClientTest.Script t) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            var st = l.getBlockState(PUERTA);
            if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d) {
                d.setOpen(null, l, st, PUERTA, false);
            } else {
                var b = net.minecraft.world.level.block.Blocks.SPRUCE_DOOR.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.SOUTH);
                l.setBlock(PUERTA, b.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 18);
                l.setBlock(PUERTA.above(), b.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18);
            }
        });
    }

    /** Sin las cajas de regalo que cayeron en las tomas de antes (afuera, donde se graba). */
    private static void sinCajas(ClientTest.Script t) {
        t.cmd("fill -14 -60 28 14 -59 54 minecraft:air replace navidad:caja_regalo");
    }

    /** Un sonido en donde está alguien (lo toca el servidor, así suena en la toma). */
    private static void sonidoEn(Supplier<Entity> quien, SoundEvent s, float vol, float tono) {
        Entity e = quien.get();
        if (e == null) {
            return;
        }
        Vec3 p = e.position();
        Prueba.sv(sp -> sp.serverLevel().playSound(null, p.x, p.y + 1, p.z, s, SoundSource.PLAYERS, vol, tono));
    }

    /** La cámara quieta (con un deslizamiento muy lento) que se calcula al empezar la toma (para lugares que se buscan al grabar). */
    private static Grabadora.Camara moverLuego(Supplier<Vec3[]> donde, float dura) {
        Grabadora.Camara[] c = new Grabadora.Camara[1];
        return s -> {
            if (c[0] == null || s <= 0.001F) {
                Vec3[] d = donde.get();
                c[0] = Grabadora.mover(d[0], d[1], d[2], d[3], dura);
            }
            return c[0].en(s);
        };
    }

    // ------------------------------------------------------------------ T-02v2: la llanura normal (antes de la Navidad)

    static void antes(ClientTest.Script t) {
        VideoGloton.prepararLlanura(t);
        // T-02v2 · pone el pino: ve a la cámara ("¿saben qué?"), baja la mirada solo un momento para ponerlo, sube despacio hasta la punta y
        // termina viendo a la cámara ("listo"). Cámara de lado y un poco de frente; P1 y el pino cerca, para que quepan los dos al centro.
        ab(t, "T-02v2", q -> {
            BlockPos pino = VideoNavidad.LUGAR.offset(0, 0, -1);
            t.cmd("fill " + pino.getX() + " -60 " + pino.getZ() + " " + pino.getX() + " -56 " + pino.getZ() + " minecraft:air");
            t.cmd("item replace entity @p weapon.mainhand with navidad:pino_navidad");
            p1En(t, VideoGloton.centro(0, 0.7), 180F);
        }, 1500, k -> {
            float lado = k == 0 ? 1F : -1F;
            Supplier<Vec3[]> cam = () -> {
                Vec3 p1 = VideoGloton.centro(0, 0.7), pino = VideoGloton.centro(0, -1.0);
                Vec3 medio = p1.scale(0.38).add(pino.scale(0.62)).add(0, 1.7, 0);
                return new Vec3[]{VideoGloton.centro(5.1 * lado, -2.35).add(0, k == 0 ? 1.9 : 2.35, 0),
                        VideoGloton.centro(4.8 * lado, -2.15).add(0, k == 0 ? 1.85 : 2.25, 0), medio, medio.add(0, 0.04, 0)};
            };
            return toma(ab("T-02v2", k), 7F, moverLuego(cam, 7F), true)
                    .en(0.3F, () -> Protagonista.get().volteo(200).mirarCamara())
                    .en(1.55F, () -> {
                        Vec3 pino = VideoGloton.centro(0, -1.0);
                        // abajo solo un momento (menos de medio segundo): ve el lugar, lo pone y sube despacio hasta la punta
                        Protagonista.get().volteo(300).mirar(pino.add(0, 0.2, 0)).esperar(0.2F)
                                .usarEn(VideoNavidad.LUGAR.offset(0, -1, -1), Direction.UP).esperar(0.1F)
                                .volteo(85).mirar(pino.add(0, 3.5, 0));
                    })
                    .en(3.8F, () -> Protagonista.get().volteo(200).mirarCamara())
                    .en(4.4F, () -> Protagonista.get().gesto(k == 0 ? Gestos.ASENTIR : Gestos.APLAUDIR));
        });
        t.add("fin", 500, Protagonista::soltar);
    }

    // ------------------------------------------------------------------ la aldea

    static void aldea(ClientTest.Script t) {
        VideoNavidad.set(t);
        t.add("hud", 200, () -> t.hud(false));
        t.add("nada en la mano y sin slimes", 600, () -> {
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
            t.cmd("gamerule doMobSpawning false");
            // (los slimes del mundo plano se parten al matarlos: en pacífico se van todos los monstruos)
            t.cmd("difficulty peaceful");
        });
        t.add("nochebuena", 2500, () -> t.cmd("navidad nochebuena"));
        t.add("de noche", 5000, () -> t.cmd("time set 17500"));

        nocheAfuera(t);
        casa(t);
        animales(t);

        t.add("fin", 800, () -> {
            cadaTickCliente = null;
            cadaTickServidor = null;
            CieloNavidad.forzar = -1F;
            sinActores();
            Protagonista.soltar();
            t.cmd("gamemode creative @a");
        });
    }

    // ------------------------------------------------------------------ de noche, afuera: T-04v2, T-05v2, T-17

    private static void nocheAfuera(ClientTest.Script t) {
        // T-04v2 · cámara baja detrás de P1 y P2: el trineo pasa bajito (9 bloques) justo encima de ellos, por el centro de la imagen, y
        // caen regalos en paracaídas; los dos lo siguen con la mirada y P2 señala
        ab(t, "T-04v2", q -> {
            t.cmd("time set 17500");
            CieloNavidad.forzar = -1F;
            VideoGloton.limpiarCielo(t);
            p1En(t, v(0.5, -60, 40.5), 180F);
            p2En(v(-1.0, -60, 40.6), 180F);
        }, 1800, k -> toma(ab("T-04v2", k), 8F,
                Camarografo.dosDetras(YO, ELLA).distancia(k == 0 ? 5.0F : 5.3F).altura(k == 0 ? 0.8F : 1.2F).mira(k == 0 ? 4.6F : 3.6F).adelante(6F).suave(0.8F)
                        .rumboFijo(), true)
                // A: viene de atrás de la cámara y se aleja por el centro; B: viene de enfrente, hacia ellos
                .en(0.1F, () -> VideoGloton.trineoPor(v(-0.25, -60, 40.6), k == 0 ? -Math.PI / 2 : Math.PI / 2, k == 0 ? 17 : 34, 9))
                .en(k == 0 ? 0.5F : 0.7F, () -> {
                    Supplier<Entity> tr = () -> VideoGloton.cerca(TrineoSanta.class, v(0.5, -51, 40.5));
                    Protagonista.get().volteo(170).mirar(tr);
                    P2[0].volteo(170).mirar(tr);
                })
                .en(k == 0 ? 2.5F : 3.0F, () -> regalosDelTrineo(1))
                .en(k == 0 ? 3.2F : 3.7F, () -> regalosDelTrineo(-1))
                .en(k == 0 ? 3.6F : 2.6F, () -> P2[0].gesto(Gestos.SENALAR_ARRIBA)));

        // T-05v2 · de lado: el regalo baja despacio y derecho; corren desde lados distintos (separados); P2 salta primero y P1 se lo gana en
        // el aire; P2 cae con las manos vacías y voltea a verlo
        ab(t, "T-05v2", q -> {
            t.cmd("time set 17500");
            CieloNavidad.forzar = -1F;
            VideoGloton.limpiarCielo(t);
            sinCajas(t);
            t.cmd("clear @a");
            p1En(t, REGALO.add(-7, 0, 0), -90F);
            p2En(REGALO.add(7, 0, 0), 90F);
        }, 1800, k -> toma(ab("T-05v2", k), 7.5F, k == 0
                ? Camarografo.tripode(REGALO.add(0, 1.6, 5.4), YO, ELLA).mira(1.8F).suave(0.7F)
                : Camarografo.tripode(REGALO.add(2.7, 1.1, 5.0), YO, ELLA).mira(1.9F).suave(0.7F), true)
                .en(0F, () -> {
                    salto = false;
                    atrapo = false;
                    cadaTickServidor = () -> regaloDerecho(true);
                    cadaTickCliente = () -> {
                        regaloDerecho(false);
                        atraparEnElAire();
                    };
                })
                // primero se ven entre ellos (rivales), luego al regalo que viene
                .en(0.3F, () -> {
                    Protagonista.get().mirar(ELLA);
                    P2[0].mirar(YO);
                })
                .en(1.0F, () -> soltarRegalo(REGALO.add(0, 15.5, 0)))
                .en(1.5F, () -> {
                    Supplier<Entity> r = VideoComelona::regaloQueBaja;
                    Protagonista.get().volteo(200).mirar(r);
                    P2[0].volteo(200).mirar(r);
                })
                .en(2.0F, () -> P2[0].correr(REGALO.add(0.68, 0, 0)).esperarA(() -> alto(ELLA) < 4.1, 3F)
                        .gesto(Gestos.ATRAPAR).saltar().volteo(200).mirar(YO).esperar(0.2F)
                        .gesto(k == 0 ? Gestos.ENCOGERSE : Gestos.TRISTE))
                .en(2.4F, () -> Protagonista.get().correr(REGALO.add(-0.62, 0, 0)).esperarA(() -> alto(YO) < 3.45, 3F)
                        .gesto(Gestos.ATRAPAR).hacer(() -> salto = true).saltar().esperar(0.1F).gesto(Gestos.CARGAR)));

        // T-17 · la venganza (justo después): P1 se va feliz con el regalo; P2 saca el lanzanieves y le dispara por la espalda; a P1 le llega
        // la nieve, se voltea y la ve
        ab(t, "T-17", q -> {
            t.cmd("time set 17500");
            CieloNavidad.forzar = -1F;
            VideoGloton.limpiarCielo(t);
            t.cmd("kill @e[type=minecraft:snowball]");
            sinCajas(t);
            t.cmd("clear @a");
            t.cmd("item replace entity @p weapon.mainhand with navidad:caja_regalo");
            p1En(t, REGALO.add(-0.62, 0, 0), 90F);
            p2En(REGALO.add(0.68, 0, 0), 90F).mirar(YO);
        }, 1800, k -> toma(ab("T-17", k), 7F, k == 0
                ? Camarografo.tripode(REGALO.add(-1.0, 1.6, 5.6), YO, ELLA).mira(1.25F).suave(0.7F)
                : Camarografo.hombro(ELLA).lado(0.95F).distancia(2.5F).altura(1.95F).mira(1.25F).adelante(3.2F).suave(0.6F).rumboFijo(), true)
                .en(0.2F, () -> Protagonista.get().gesto(Gestos.CARGAR).ir(REGALO.add(-2.9, 0, 0), 1.5F))
                .en(0.9F, () -> P2[0].sostener(new ItemStack(ModRegistry.LANZANIEVES.get())).golpear())
                .en(1.45F, () -> sonidoEn(ELLA, ModRegistry.LANZANIEVES_GIRA.get(), 0.7F, 1F))
                .en(1.75F, VideoComelona::disparar)
                .en(1.9F, VideoComelona::disparar)
                .en(2.05F, VideoComelona::disparar)
                .en(2.2F, VideoComelona::disparar)
                .en(1.9F, () -> nieveEnLaEspalda())
                .en(2.15F, () -> nieveEnLaEspalda())
                // le llega la nieve: frena, se voltea y la ve
                .en(2.0F, () -> Protagonista.get().cortar().esperar(0.15F).volteo(230).mirar(ELLA))
                .en(4.2F, () -> P2[0].gesto(k == 0 ? Gestos.ENCOGERSE : Gestos.SALUDAR)));
    }

    /** (Cliente) El regalo que baja en T-05v2 (o null). */
    private static Entity regaloQueBaja() {
        RegaloCayendo r = VideoGloton.cerca(RegaloCayendo.class, REGALO);
        return r != null && r.position().distanceTo(REGALO) < 30 ? r : null;
    }

    /** Qué tan arriba de alguien va el regalo (99 si no hay). */
    private static double alto(Supplier<Entity> quien) {
        Entity r = regaloQueBaja(), e = quien.get();
        return r == null || e == null ? 99 : r.getY() - e.getY();
    }

    /** Un regalo con paracaídas que baja justo ahí (sin destinatario: no se va de lado). */
    private static void soltarRegalo(Vec3 p) {
        Prueba.sv(sp -> {
            RegaloCayendo r = RegaloCayendo.soltar(sp.serverLevel(), p.x, p.y, p.z, new ItemStack(Items.DIAMOND), null);
            if (r != null) {
                r.setDeltaMovement(0, -0.1, 0);
            }
        });
    }

    /** El regalo de T-05v2 baja derecho, sin mecerse (en el servidor y en el cliente, para que no brinque). */
    private static void regaloDerecho(boolean servidor) {
        Level l = servidor ? servidorMundo() : Minecraft.getInstance().level;
        if (l == null) {
            return;
        }
        for (RegaloCayendo r : l.getEntitiesOfClass(RegaloCayendo.class, new AABB(REGALO, REGALO).inflate(6, 30, 6))) {
            r.setPos(REGALO.x, r.getY(), REGALO.z);
            r.setDeltaMovement(0, r.getDeltaMovement().y, 0);
        }
    }

    /** (Cliente) Si P1 ya saltó y va en lo más alto, atrapa el regalo. */
    private static void atraparEnElAire() {
        Minecraft mc = Minecraft.getInstance();
        Entity r = regaloQueBaja();
        if (!salto || atrapo || mc.player == null || mc.gameMode == null || r == null || mc.player.onGround()
                || mc.player.getDeltaMovement().y > 0.12) {
            return;
        }
        if (r.position().distanceTo(mc.player.getEyePosition()) < 2.8) {
            atrapo = true;
            mc.gameMode.attack(mc.player, r);
            mc.player.swing(InteractionHand.MAIN_HAND);
            Navidad.LOGGER.info("NAVIDAD_GRABAR P1 atrapó el regalo a {} sobre el suelo", String.format(Locale.ROOT, "%.2f", r.getY() + 60));
        }
    }

    /** Los regalos que avienta el trineo (de un lado o del otro del costal). */
    private static void regalosDelTrineo(int lado) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            TrineoSanta tr = null;
            for (TrineoSanta x : l.getEntitiesOfClass(TrineoSanta.class, sp.getBoundingBox().inflate(80))) {
                tr = x;
            }
            if (tr == null) {
                return;
            }
            Vec3 m = tr.getDeltaMovement();
            double h = Math.max(1e-4, m.horizontalDistance());
            Vec3 dir = new Vec3(m.x / h, 0, m.z / h), der = new Vec3(-dir.z, 0, dir.x).scale(lado);
            RegaloCayendo r = RegaloCayendo.soltar(l, tr.getX() + der.x * 1.3, tr.getY() + 1.9, tr.getZ() + der.z * 1.3,
                    new ItemStack(Items.EMERALD), null);
            if (r != null) {
                r.setDeltaMovement(der.x * 0.15 + dir.x * h * 0.5, 0.1, der.z * 0.15 + dir.z * h * 0.5);
            }
            l.sendParticles(ParticleTypes.END_ROD, tr.getX() + der.x * 1.3, tr.getY() + 1.9, tr.getZ() + der.z * 1.3, 8, 0.2, 0.2, 0.2, 0.05);
        });
    }

    /** P2 dispara una bola del lanzanieves a la espalda de P1 (sale de la boca del lanzanieves, con su sonido). */
    private static void disparar() {
        Entity a = ELLA.get(), b = YO.get();
        if (a == null || b == null) {
            return;
        }
        Vec3 boca = a.getEyePosition().add(a.getLookAngle().scale(0.7)).add(0, -0.4, 0);
        Vec3 blanco = b.position().add(0, 1.15, 0);
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            Snowball s = new Snowball(l, boca.x, boca.y, boca.z);
            Vec3 d = blanco.subtract(boca);
            s.shoot(d.x, d.y + d.horizontalDistance() * 0.03, d.z, 1.4F, 0.8F);
            l.addFreshEntity(s);
            l.playSound(null, boca.x, boca.y, boca.z, ModRegistry.LANZANIEVES_DISPARA.get(), SoundSource.PLAYERS, 0.6F,
                    0.95F + l.random.nextFloat() * 0.2F);
            l.sendParticles(ParticleTypes.SNOWFLAKE, boca.x, boca.y, boca.z, 3, 0.05, 0.05, 0.05, 0.04);
        });
    }

    /** La nieve que le pega a P1 en la espalda (polvo de nieve y el golpe). */
    private static void nieveEnLaEspalda() {
        Entity b = YO.get();
        if (b == null) {
            return;
        }
        Vec3 espalda = b.position().add(b.getLookAngle().multiply(-0.3, 0, -0.3)).add(0, 1.2, 0);
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            l.sendParticles(ParticleTypes.ITEM_SNOWBALL, espalda.x, espalda.y, espalda.z, 10, 0.15, 0.15, 0.15, 0.08);
            l.sendParticles(ParticleTypes.SNOWFLAKE, espalda.x, espalda.y, espalda.z, 6, 0.2, 0.2, 0.2, 0.03);
            l.playSound(null, espalda.x, espalda.y, espalda.z, ModRegistry.LANZANIEVES_IMPACTO.get(), SoundSource.PLAYERS, 0.8F, 1F);
        });
    }

    // ------------------------------------------------------------------ la casa de Santa: T-06v2, T-07v2, T-09v2, T-18

    /** La cámara atrás de la barra (A: alta en la esquina; B: más baja, junto a las galletas), siguiendo a quien entra. */
    private static Grabadora.Camara camaraBarra(int k, Supplier<Entity> quien) {
        return (k == 0 ? Camarografo.tripode(v(5.2, -57.2, -25.3), quien).mira(1.05F)
                : Camarografo.tripode(v(4.7, -58.25, -25.0), quien).mira(1.0F)).suave(0.9F)
                .limites(VideoGloton.CUARTO_MIN, VideoGloton.CUARTO_MAX);
    }

    private static void casa(ClientTest.Script t) {
        // T-06v2 · P1 abre la puerta, camina normal, pone las galletas y la leche, las acomoda y se va cerrando la puerta
        ab(t, "T-06v2", q -> {
            t.cmd("time set 16500");
            CieloNavidad.forzar = -1F;
            VideoGloton.limpiarCielo(t);
            sinActores();
            puertaCerrada(t);
            t.cmd(VideoGloton.setAire(VideoNavidad.GALLETAS));
            t.cmd("item replace entity @p weapon.mainhand with navidad:galletas_leche");
            p1En(t, v(0.5, -60, -15.0), 180F);
        }, 2500, k -> toma(ab("T-06v2", k), 8F, camaraBarra(k, YO), true)
                .en(0.1F, () -> Protagonista.get().caminar(v(3.4, -60, -21.5))
                        .mirar(v(4.5, -59.05, -22.6)).esperar(0.25F).usarEn(VideoNavidad.GALLETAS.below(), Direction.UP)
                        // (lo de la mano se quita después: si no, el servidor lo quita antes de ponerlas)
                        .esperar(0.3F).comando("item replace entity @p weapon.mainhand with minecraft:air")
                        .mirar(v(4.3, -59.0, -22.45)).golpear().esperar(0.3F)
                        .mirarAdelante().caminar(v(0.5, -60, -18.4)).caminar(v(0.5, -60, -15.6))
                        .volteo(260).mirar(v(0.5, -59.0, -17.0)).esperar(0.15F).puerta(PUERTA, false).esperar(0.25F)
                        .volteo(280).mirarAdelante().caminar(v(0.5, -60, -10.5))));

        // T-07v2 · P2 abre la puerta despacito, se asoma, voltea a los lados, camina agachada hasta la barra, se come las galletas (migajas
        // y sonido), eructa y voltea a la cámara: "yo no fui"
        ab(t, "T-07v2", q -> {
            t.cmd("time set 16500");
            CieloNavidad.forzar = -1F;
            sinActores();
            puertaCerrada(t);
            VideoGloton.ponerGalletas(t);
            p1En(t, FUERA, 180F);
            p2En(v(0.5, -60, -15.85), 180F);
        }, 2500, k -> toma(ab("T-07v2", k), 8.6F, camaraBarra(k, ELLA), false)
                // (se asoma viendo a un lado mientras entra, ve al otro en la puerta y va directo a la barra: así alcanza todo en 8 s)
                .en(0.05F, () -> P2[0].puerta(PUERTA, true).esperar(0.2F).agacharse(true).mirar(v(-4.5, -59.6, -21.0))
                        .ir(v(0.5, -60, -17.6), 7F).mirar(v(5.0, -59.6, -20.0)).esperar(0.25F)
                        .mirar(v(4.5, -59.1, -22.7)).ir(v(3.3, -60, -21.7), 7.5F)
                        .comer(new ItemStack(Items.COOKIE), 1.0F).hacer(VideoGloton::migajas).agacharse(false)
                        .volteo(260).mirarCamara().esperar(0.1F).gesto(k == 0 ? Gestos.NEGAR : Gestos.ENCOGERSE)));

        // T-09v2 · la mañana de los regalos: entran uno detrás del otro (con espacio); los regalos solo del lado de P1. Desde enfrente no
        // caben los dos en la franja del centro (el pino queda en medio), así que es una toma para cada uno:
        // T-09v2-P1: cámara junto a su pila (entre el pino y la chimenea): llega, ve sus regalos, voltea a la cámara y festeja.
        // T-09v2-P2: cámara en la esquina de su lado: llega a su lado vacío, mira los regalos de P1 y baja la cabeza.
        for (int quien = 0; quien < 2; quien++) {
            final boolean esP1 = quien == 0;
            String num = esP1 ? "T-09v2-P1" : "T-09v2-P2";
            ab(t, num, q -> {
                t.cmd("time set 25000");
                CieloNavidad.forzar = -1F;
                VideoGloton.limpiarCielo(t);
                sinActores();
                puertaCerrada(t);
                t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
                VideoGloton.regalosP1(t);
                p1En(t, v(0.5, -60, -15.3), 180F);
                p2En(v(0.5, -60, -13.3), 180F);
            }, 3500, k -> toma(ab(num, k), 8F, (esP1
                    ? Camarografo.tripode(k == 0 ? v(1.6, -58.35, -24.5) : v(2.4, -58.0, -24.6), YO).mira(1.1F)
                    : Camarografo.tripode(k == 0 ? v(-4.6, -58.3, -18.5) : v(-3.3, -57.9, -18.4), ELLA).mira(1.05F))
                    .suave(0.9F).limites(VideoGloton.CUARTO_MIN, VideoGloton.CUARTO_MAX), true)
                    .en(0.1F, () -> {
                        Protagonista.get().caminar(v(-0.4, -60, -21.9)).mirar(v(-0.5, -59.6, -23.6)).esperar(0.6F).volteo(220)
                                .mirarCamara().esperar(0.15F).gesto(Gestos.FESTEJAR);
                        P2[0].esperar(0.4F).caminar(v(-4.3, -60, -22.1)).mirar(v(-4.3, -60, -23.6)).esperar(0.5F)
                                .mirar(v(-0.5, -59.6, -23.8)).esperar(0.6F).gesto(Gestos.TRISTE);
                    }));
        }

        // T-18 · la burla: en la mañana, frente al pino, P2 sin regalos; el hombre de jengibre llega y se burla de ella; P2 lo voltea a ver
        Supplier<Entity> jengibre = () -> VideoGloton.cerca(HombreJengibre.class, v(-3, -60, -21));
        ab(t, "T-18", q -> {
            t.cmd("time set 25000");
            CieloNavidad.forzar = -1F;
            sinActores();
            VideoGloton.regalosP1(t);
            t.cmd("kill @e[type=navidad:hombre_jengibre]");
            p1En(t, FUERA, 180F);
            p2En(v(-4.2, -60, -21.4), 0F).mirar(v(-3.9, -60.2, -19.6));
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                HombreJengibre hj = ModRegistry.HOMBRE_JENGIBRE.get().create(l);
                if (hj != null) {
                    hj.moveTo(1.5, -60, -20.5, 97F, 0F);
                    hj.setYHeadRot(97F);
                    hj.yBodyRot = 97F;
                    hj.setPersistenceRequired();
                    l.addFreshEntity(hj);
                    hj.goalSelector.removeAllGoals(g -> true);
                    hj.targetSelector.removeAllGoals(g -> true);
                    animal = hj;
                }
            });
        }, 2500, k -> toma(ab("T-18", k), 7F, (k == 0 ? Camarografo.tripode(v(-3.5, -58.6, -17.9), ELLA, jengibre)
                : Camarografo.tripode(v(-2.2, -58.9, -18.1), ELLA, jengibre)).mira(0.9F).suave(0.8F)
                .limites(VideoGloton.CUARTO_MIN, VideoGloton.CUARTO_MAX), false)
                .en(0.2F, () -> P2[0].gesto(Gestos.TRISTE))
                .en(0.35F, () -> llevarAnimal(v(-3.05, -60, -21.2), 2.7, v(-4.2, -60, -21.4)))
                .en(2.5F, () -> jengibre("laugh", v(-4.2, -58.4, -21.4)))
                .en(3.0F, () -> P2[0].volteo(230).mirar(jengibre))
                .en(4.3F, () -> jengibre("cheer", v(-4.2, -58.4, -21.4)))
                .en(5.2F, () -> P2[0].gesto(k == 0 ? Gestos.NEGAR : Gestos.ENCOGERSE)));

        // T-19 (opcional) · P1 con su pingüino (bufanda y gorrito), que le trae un pescado; P2 al fondo, triste
        Supplier<Entity> pinguino = () -> VideoGloton.cerca(Pinguino.class, v(1.5, -60, 45.5));
        ab(t, "T-19", q -> {
            t.cmd("time set 30000");
            CieloNavidad.forzar = -1F;
            VideoGloton.limpiarCielo(t);
            sinActores();
            t.cmd("kill @e[type=navidad:pinguino]");
            sinCajas(t);
            t.cmd("clear @a");
            p1En(t, v(0.5, -60, 44.5), 0F);
            p2En(v(-0.9, -60, 41.2), 0F);
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                Pinguino pg = ModRegistry.PINGUINO.get().create(l);
                if (pg != null) {
                    pg.moveTo(5.5, -60, 48.5, 128F, 0F);
                    pg.setYHeadRot(128F);
                    pg.yBodyRot = 128F;
                    pg.tame(sp);
                    pg.setPersistenceRequired();
                    l.addFreshEntity(pg);
                    pg.goalSelector.removeAllGoals(g -> true);
                    animal = pg;
                }
            });
        }, 2500, k -> toma(ab("T-19", k), 7F, Camarografo.tripode(k == 0 ? v(0.9, -58.6, 49.9) : v(-0.4, -58.3, 49.7), YO, pinguino)
                .mira(0.8F).suave(0.8F), true)
                .en(0.2F, () -> P2[0].gesto(Gestos.TRISTE))
                .en(0.4F, () -> Protagonista.get().volteo(200).mirar(pinguino))
                .en(0.5F, () -> llevarAnimal(v(1.35, -60, 45.4), 1.9, v(0.5, -60, 44.5)))
                .en(2.7F, VideoComelona::pescado)
                .en(3.0F, () -> Protagonista.get().agacharse(true))
                .en(3.8F, () -> Protagonista.get().agacharse(false).volteo(220).mirarCamara())
                .en(4.2F, () -> Protagonista.get().gesto(Gestos.FESTEJAR))
                .en(4.9F, () -> P2[0].volteo(200).mirar(YO))
                .en(5.6F, () -> P2[0].gesto(Gestos.TRISTE)));
    }

    /** El hombre de jengibre voltea a P2 y se burla (risa o festejo, con su sonido). */
    private static void jengibre(String accion, Vec3 ella) {
        Prueba.sv(sp -> {
            if (animal instanceof HombreJengibre hj) {
                hj.playAction(accion);
                hj.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.7F, 1.9F);
            }
        });
    }

    /** El pingüino suelta el pescado que trae, enfrente de P1 (lo levanta solo al tocarlo). */
    private static void pescado() {
        Prueba.sv(sp -> {
            if (animal instanceof Pinguino pg) {
                ServerLevel l = sp.serverLevel();
                Vec3 pico = pg.position().add(pg.getLookAngle().scale(0.35)).add(0, 0.65, 0);
                ItemEntity it = new ItemEntity(l, pico.x, pico.y, pico.z, new ItemStack(Items.COD));
                Vec3 hacia = sp.position().subtract(pico);
                it.setDeltaMovement(hacia.x * 0.08, 0.18, hacia.z * 0.08);
                it.setPickUpDelay(14);
                l.addFreshEntity(it);
                pg.gesto("happy");
                pg.playSound(ModRegistry.PINGUINO_FELIZ.get(), 1F, 1F);
            }
        });
    }

    // ------------------------------------------------------------------ el montaje "se vino con todo" (3 a 4 s): T-13 a T-16

    private static void animales(ClientTest.Script t) {
        // T-13 · cámara baja de lado: un pingüino se avienta de panza en la nieve y se desliza
        Supplier<Entity> ping = () -> VideoGloton.cerca(Pinguino.class, PINGUINO0.add(8, 0, 0));
        ab(t, "T-13", q -> {
            t.cmd("time set 30000");
            CieloNavidad.forzar = -1F;
            sinActores();
            t.cmd("kill @e[type=navidad:pinguino]");
            p1En(t, v(0.5, -60, 30.5), 180F);
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                Pinguino pg = ModRegistry.PINGUINO.get().create(l);
                if (pg != null) {
                    pg.moveTo(PINGUINO0.x, PINGUINO0.y, PINGUINO0.z, -90F, 0F);
                    pg.setYHeadRot(-90F);
                    pg.yBodyRot = -90F;
                    pg.setPersistenceRequired();
                    l.addFreshEntity(pg);
                    pg.goalSelector.removeAllGoals(g -> true);
                    // con prisa (como si lo persiguieran): sobre la nieve se avienta de panza
                    pg.setTarget(sp);
                    animal = pg;
                }
            });
        }, 2000, k -> toma(ab("T-13", k), 4F, Camarografo.lado(ping).angulo(k == 0 ? 90 : 62).distancia(k == 0 ? 3.3F : 4.2F)
                .altura(k == 0 ? 0.45F : 0.9F).mira(0.35F).suave(0.25F).retraso(0.03F).rumboFijo(), false)
                .en(0.25F, () -> Prueba.sv(sp -> {
                    if (animal instanceof Pinguino pg) {
                        pg.setTarget(sp);
                        pg.getNavigation().moveTo(PINGUINO0.x + 40, PINGUINO0.y, PINGUINO0.z, 1.9);
                    }
                })));

        // T-14 · cámara cerca: la foca bebé aplaude
        ab(t, "T-14", q -> {
            t.cmd("time set 30000");
            CieloNavidad.forzar = -1F;
            sinActores();
            t.cmd("kill @e[type=navidad:foca]");
            p1En(t, v(0.5, -60, 30.5), 180F);
            t.cmd(String.format(Locale.ROOT, "summon navidad:foca %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Rotation:[0f,0f]}", FOCA0.x,
                    FOCA0.y, FOCA0.z));
        }, 2500, k -> toma(ab("T-14", k), 3.5F, k == 0
                ? Grabadora.mover(FOCA0.add(0, 0.72, 2.8), FOCA0.add(0, 0.62, 2.05), FOCA0.add(0, 0.38, 0), FOCA0.add(0, 0.38, 0), 3.5F)
                : Grabadora.mover(FOCA0.add(1.9, 0.95, 2.1), FOCA0.add(1.45, 0.8, 1.6), FOCA0.add(0, 0.33, 0), FOCA0.add(0, 0.35, 0), 3.5F), false)
                .en(0.45F, VideoComelona::focaAplaude)
                .en(2.0F, VideoComelona::focaAplaude));

        // T-15 · de noche: el búho nival vuela frente a la aurora (la cámara vuela a su lado)
        Supplier<Entity> buho = () -> VideoGloton.cerca(Buho.class, BUHO0.add(6, 0, 0));
        ab(t, "T-15", q -> {
            t.cmd("time set 17500");
            CieloNavidad.forzar = 1F;
            sinActores();
            t.cmd("kill @e[type=navidad:buho]");
            p1En(t, v(0.5, -60, 30.5), 180F);
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                Buho b = ModRegistry.BUHO.get().create(l);
                if (b != null) {
                    b.moveTo(BUHO0.x, BUHO0.y, BUHO0.z, -90F, 0F);
                    b.setYHeadRot(-90F);
                    b.yBodyRot = -90F;
                    b.setNoAi(true);
                    b.setNoGravity(true);
                    b.setPersistenceRequired();
                    l.addFreshEntity(b);
                    animal = b;
                }
            });
        }, 2500, k -> toma(ab("T-15", k), 4F, Camarografo.lado(buho).angulo(k == 0 ? 90 : 118).distancia(k == 0 ? 3.2F : 4.2F)
                .altura(k == 0 ? -0.6F : -1.4F).mira(0.35F).suave(0.3F).retraso(0.05F).rumboFijo(), false)
                .en(0F, () -> {
                    int[] n = {0};
                    cadaTickServidor = () -> volarBuho(n[0]++);
                })
                .en(1.6F, () -> Prueba.sv(sp -> {
                    if (animal != null) {
                        animal.playSound(ModRegistry.BUHO_ULULA.get(), 1F, 1F);
                    }
                })));

        // T-16 · de noche, de lado: P1 vuela montado en el reno sobre la aldea
        ab(t, "T-16", q -> {
            t.cmd("time set 17500");
            CieloNavidad.forzar = 1F;
            sinActores();
            t.cmd("kill @e[type=navidad:reno]");
            p1En(t, RENO0.add(0, 1.1, 0), -90F).exacto().mirar(RENO0.add(60, 0.6, 0));
            Prueba.sv(sp -> {
                ServerLevel l = sp.serverLevel();
                Reno r = ModRegistry.RENO.get().create(l);
                if (r != null) {
                    r.moveTo(RENO0.x, RENO0.y, RENO0.z, -90F, 0F);
                    r.setYHeadRot(-90F);
                    r.yBodyRot = -90F;
                    r.setNoGravity(true);
                    r.setPersistenceRequired();
                    l.addFreshEntity(r);
                    sp.startRiding(r, true);
                    animal = r;
                }
            });
        }, 3000, k -> toma(ab("T-16", k), 4F, k == 0
                ? Camarografo.lado(YO).angulo(80).distancia(4.4F).altura(1.7F).mira(1.0F).suave(0.4F).retraso(0.06F).rumboFijo()
                : Camarografo.lado(YO).angulo(55).distancia(7.0F).altura(3.4F).mira(0.5F).suave(0.5F).rumboFijo(), true)
                .en(0F, () -> {
                    int[] n = {0};
                    cadaTickCliente = () -> volarReno(n[0]++);
                }));
        t.add("bajar del reno", 600, () -> {
            cadaTickCliente = null;
            t.cmd("kill @e[type=navidad:reno]");
            t.cmd("tp @a 0.5 -60 30.5");
            CieloNavidad.forzar = -1F;
        });
    }

    private static void focaAplaude() {
        Prueba.sv(sp -> {
            for (var f : sp.serverLevel().getEntitiesOfClass(com.navidad.entidad.Foca.class, new AABB(FOCA0, FOCA0).inflate(4))) {
                f.aplaudir();
            }
        });
    }

    /** (Servidor) El búho vuela hacia el este, subiendo y bajando un poquito (aletea al subir, planea al bajar). */
    private static void volarBuho(int n) {
        if (!(animal instanceof Buho b) || !b.isAlive()) {
            return;
        }
        double x = BUHO0.x + n * 0.27, y = BUHO0.y + 0.45 * Math.sin(n * 0.13), z = BUHO0.z + 0.25 * Math.sin(n * 0.05);
        b.setPos(x, y, z);
        b.setYRot(-90F);
        b.setYHeadRot(-90F);
        b.yBodyRot = -90F;
    }

    /** (Cliente) El reno vuela hacia el este (con un vaivén suave); lo mueve el jugador que lo monta, así que se mueve aquí. */
    private static void volarReno(int n) {
        var p = Minecraft.getInstance().player;
        if (p == null || !(p.getVehicle() instanceof Reno r)) {
            return;
        }
        double vx = 0.33 + 0.02 * Math.sin(n * 0.07), vy = 0.03 * Math.cos(n * 0.16);
        r.setDeltaMovement(vx, vy, 0.004 * Math.sin(n * 0.05));
    }

    /**
     * (Servidor) Un mob que camina justo a un lugar sin su buscador de rutas (que se para antes o se desvía): acelera y frena poco a poco,
     * voltea a lo más 12° por tick y, al llegar, se voltea despacio hacia lo que tiene que ver.
     */
    private static final class Titere {
        final Entity e;
        final Vec3 a;
        final double max;
        double v;
        Vec3 ver;

        Titere(Entity e, Vec3 a, double bloquesPorSeg) {
            this.e = e;
            this.a = a;
            this.max = bloquesPorSeg / 20.0;
        }

        void tick() {
            if (!e.isAlive()) {
                return;
            }
            Vec3 d = new Vec3(a.x - e.getX(), 0, a.z - e.getZ());
            double l = d.length();
            double quiere = l < 0.06 ? 0 : Math.min(max, l * 0.22 + 0.015);
            v += net.minecraft.util.Mth.clamp(quiere - v, -max * 0.2, max * 0.12);
            float yaw = e.getYRot();
            if (l > 0.06 && v > 1e-3) {
                Vec3 dir = d.scale(1 / l);
                e.setDeltaMovement(dir.x * Math.min(v, l), e.getDeltaMovement().y, dir.z * Math.min(v, l));
                yaw = girar(yaw, (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
            } else {
                e.setDeltaMovement(0, e.getDeltaMovement().y, 0);
                if (ver != null) {
                    yaw = girar(yaw, (float) Math.toDegrees(Math.atan2(-(ver.x - e.getX()), ver.z - e.getZ())));
                }
            }
            e.setYRot(yaw);
            if (e instanceof net.minecraft.world.entity.LivingEntity le) {
                le.yBodyRot = yaw;
                le.setYHeadRot(yaw);
            }
        }

        private static float girar(float de, float a) {
            return de + net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(a - de), -12F, 12F);
        }

        boolean llego() {
            return Math.hypot(a.x - e.getX(), a.z - e.getZ()) < 0.15;
        }
    }

    /** (Servidor) El títere de la toma (o null). */
    private static Titere titere;

    /** (Servidor) Empieza a llevar al animal de la toma a un lugar (y que cada tick del servidor lo mueva). */
    private static void llevarAnimal(Vec3 a, double bps, Vec3 ver) {
        Prueba.sv(sp -> {
            if (animal != null) {
                titere = new Titere(animal, a, bps);
                titere.ver = ver;
            }
        });
        cadaTickServidor = () -> {
            Titere ti = titere;
            if (ti != null) {
                ti.tick();
            }
        };
    }

    /** (Servidor) El mundo de la partida (para lo que se hace cada tick). */
    private static ServerLevel servidorMundo() {
        var s = Minecraft.getInstance().getSingleplayerServer();
        return s == null ? null : s.overworld();
    }
}
