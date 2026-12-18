//#if MC < 1.20.5
package com.spiritlings.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Pieles;
import com.axeliscore.video.client.Protagonista;
import com.spiritlings.Spiritlings;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Las tomas de Spiritlings para redes (flujo "Grabar tomas", {@code mod=spiritlings}, {@code escenario=spiritlings_video},
 * {@code bioma=plains}, {@code piso=grass_block}, {@code naturaleza=si}). Cada toma en su archivo, horizontal, sin interfaz, con la
 * acción al centro (se recorta a vertical):
 * <ul>
 *     <li>{@code E-01_nace}: planta la semilla en la maceta, la riega tres veces con lava y nace Brasa.</li>
 *     <li>{@code E-02_los_seis}: paseo de cámara por los seis en sus tres formas.</li>
 *     <li>{@code E-03_paseo}: caminando con su compañero al hombro.</li>
 *     <li>{@code E-04_truco_<elemento>} (seis): cada truco con enemigos alrededor.</li>
 *     <li>{@code E-10_evolucion}: la evolución completa; {@code E-10b_forma_final}: la segunda, a su forma final.</li>
 *     <li>{@code E-11_susto}: se esconde detrás cuando aparece un creeper.</li>
 *     <li>{@code E-12_baile}: baila con el tocadiscos.</li>
 *     <li>{@code E-13_cabeza}: va sentado en la cabeza mientras su dueño camina.</li>
 *     <li>{@code E-16_tres_edades}: de bebé a joven y de joven a adulto, de corrido (Gota).</li>
 *     <li>{@code E-14_farol}: el farol al atardecer con todos alrededor; cae la noche y se duermen.</li>
 *     <li>{@code E-15_caida}: se tira de una torre de 30 bloques y Soplo lo atrapa: baja flotando.</li>
 *     <li>{@code E-18_pelea}: de noche, en su forma final y agresivo, pelea contra tres zombis (básico y habilidades).</li>
 *     <li>{@code E-19_vuelo}: montado en su forma final: sube, gira a un lado y al otro (se inclina), turbo y picada.</li>
 *     <li>{@code E-21_jinete}: el jinete visto de lado, quieto en el aire y volando a toda velocidad (para ver que va en su montura).</li>
 *     <li>{@code E-22_paseo}: el adulto camina a tu lado en cuatro patas y galopa cuando corres.</li>
 *     <li>{@code E-20_camas}: cada uno junto a su cama; cae la noche y se duermen en ella.</li>
 * </ul>
 */
final class VideoEspiritus {
    private static final Supplier<Entity> YO = Protagonista::entidadJugador;
    private static final String S = Spiritlings.MODID;

    private VideoEspiritus() {
    }

    static void registrar() {
        ClientTest.scenario(S + "_video", VideoEspiritus::escenario);
    }

    /** Deja el lugar limpio y al jugador en el origen mirando al sur, con ese compañero (o ninguno). */
    private static void limpio(ClientTest.Script t, String nombre, long espera, int hora, String elemento, Runnable extra) {
        t.add(nombre + ": preparar", espera, () -> {
            Protagonista.soltar();
            // (sin matar al espiritín: si no, se desmaya y ya no sale en la siguiente toma)
            t.cmd("kill @e[type=!player,type=!spiritlings:espiritin]");
            t.cmd(S + " curar");
            // el lugar, despejado (que no quede la fogata ni el tocadiscos de otra toma)
            t.cmd("fill -8 -60 -8 8 -56 26 minecraft:air");
            t.cmd("time set " + hora);
            t.cmd("clear @a");
            t.cmd("effect clear @a");
            t.cmd("tp @a 0.5 -60 0.5 0 0");
            if (elemento != null) {
                t.cmd(S + " dar " + elemento);
            }
            extra.run();
        });
    }

    private static void grabar(ClientTest.Script t, Grabadora.Toma toma) {
        Grabadora.grabar(t, toma.sinAvisos().fov(62F));
        t.add(toma.nombre() + ": soltar", 400, Grabadora::soltar);
    }

    private static void escenario(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule mobGriefing false");
            t.cmd("gamerule doFireTick false");
            t.cmd(S + " limpiar");
        });
        t.add("hud", 1200, () -> {
            t.hud(false);
            Pieles.ponerJugador(System.getProperty("axcore.piel", "Axelis705"));
        });

        // ---------------------------------------------------------------- E-01: nace de la semilla en una fogata (al atardecer)
        if (Grabadora.quiere("E-01_nace")) {
            // la maceta: planta la semilla, la riega tres veces con lava (crece cada vez) y al final nace Brasa
            String aqui = "execute positioned 0 -60 4 run " + S + " maceta ";
            net.minecraft.core.BlockPos maceta = new net.minecraft.core.BlockPos(0, -60, 4);
            limpio(t, "E-01", 3000, 12600, null, () -> {
                t.cmd(S + " limpiar");
                t.cmd("fill -1 -60 3 1 -60 5 minecraft:air");
                t.cmd(aqui + "poner");
                t.cmd(S + " maceta forzar fuego");
                t.cmd("item replace entity @a weapon.mainhand with " + S + ":semilla");
            });
            Grabadora.Toma toma = new Grabadora.Toma("E-01_nace", 16.5F, Grabadora.fija(new Vec3(4.6, -58.7, 3.6), new Vec3(0.5, -59.0, 3.4))).conJugador()
                    .en(0.2F, () -> Protagonista.get().cortar().natural().ponerEn(new Vec3(0.5, -60, 2.3), 0F).mirar(new Vec3(0.5, -59.3, 4.5)))
                    .en(1.0F, () -> Protagonista.get().usarEn(maceta, net.minecraft.core.Direction.UP))
                    .en(1.5F, () -> t.cmd("item replace entity @a weapon.mainhand with minecraft:lava_bucket"));
            // tres riegos: clic con la lava y, un segundo después, crece (por si un clic no llegara, el comando deja la maceta igual)
            for (int k = 0; k < 3; k++) {
                float t0 = 2.6F + k * 2.4F;
                int etapa = k + 1;
                toma = toma.en(t0, () -> Protagonista.get().usarEn(maceta, net.minecraft.core.Direction.UP))
                        .en(t0 + 0.5F, () -> t.cmd(aqui + "estado fuego " + etapa + " 0"))
                        .en(t0 + 1.3F, () -> t.cmd(aqui + "crecer"));
            }
            grabar(t, toma.en(9.6F, () -> t.cmd("clear @a"))
                    .en(10.4F, () -> Protagonista.get().usarEn(maceta, net.minecraft.core.Direction.UP))
                    .en(14.6F, () -> Protagonista.get().mirar(() -> espiritin())));
        }

        // ---------------------------------------------------------------- E-02: los doce, con la cámara paseando
        if (Grabadora.quiere("E-02_los_seis")) {
            limpio(t, "E-02", 3000, 12300, null, () -> {
                t.cmd(S + " llamar");
                t.cmd("tp @a 0.5 -60 -9.5 0 0");
                t.cmd("fill -6 -60 1 6 -56 8 minecraft:air");
                t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria");
            });
            grabar(t, new Grabadora.Toma("E-02_los_seis", 10F,
                    Grabadora.mover(new Vec3(-4.6, -57.8, -0.4), new Vec3(5.6, -57.8, -0.4), new Vec3(-4.2, -57.7, 5.0), new Vec3(5.2, -57.7, 5.0), 10F)));
            t.add("E-02: quitar", 800, () -> {
                t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria quitar");
                t.cmd(S + " llamar");
            });
        }

        // ---------------------------------------------------------------- E-03: caminando con su compañero
        if (Grabadora.quiere("E-03_paseo")) {
            limpio(t, "E-03", 7000, 6000, "agua", () -> {
            });
            t.add("E-03: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-03_paseo", 8.5F, Camarografo.frente(YO).distancia(4.2F).altura(1.9F).rumboFijo()).conJugador()
                    .en(0.1F, () -> Protagonista.get().cortar().exacto().ponerEn(new Vec3(0.5, -60, 0.5), 0F).caminar(new Vec3(0.5, -60, 22.5))));
        }

        // ---------------------------------------------------------------- E-04: los seis trucos
        String[] elementos = {"fuego", "agua", "tierra", "aire", "luz", "sombra"};
        int[] horas = {18000, 6000, 6000, 6000, 18000, 13200};
        for (int i = 0; i < elementos.length; i++) {
            String e = elementos[i], nombre = "E-04_truco_" + e;
            if (!Grabadora.quiere(nombre)) {
                continue;
            }
            limpio(t, nombre, 6500, horas[i], e, () -> {
                t.cmd("fill -6 -61 1 6 -61 9 minecraft:grass_block");
                t.cmd("fill -6 -60 1 6 -58 9 minecraft:air");
                if (e.equals("agua")) {
                    // un huerto recién sembrado alrededor: la marea lo hace crecer
                    t.cmd("fill -3 -61 -2 3 -61 3 minecraft:farmland[moisture=7]");
                    t.cmd("fill -3 -60 -2 3 -60 3 minecraft:wheat[age=1]");
                    t.cmd("setblock 0 -61 0 minecraft:grass_block");
                    t.cmd("setblock 0 -60 0 minecraft:air");
                } else if (e.equals("tierra")) {
                    String[] cosas = {"diamond", "emerald", "gold_ingot", "iron_ingot", "diamond", "emerald", "gold_ingot", "amethyst_shard"};
                    for (int k = 0; k < cosas.length; k++) {
                        double a = k * Math.PI * 2 / cosas.length;
                        t.cmd("summon minecraft:item " + (0.5 + Math.cos(a) * 5.5) + " -59.5 " + (0.5 + Math.sin(a) * 5.5) + " {PickupDelay:32767,Item:{id:\"minecraft:"
                                + cosas[k] + "\",Count:1b}}");
                    }
                }
            });
            t.add(nombre + ": enemigos", 900, () -> {
                t.cmd("tp @a 0.5 -60 0.5 0 0");
                t.cmd(S + " hombro");
                if (!e.equals("agua")) {
                    String[] husks = e.equals("aire") ? new String[] {"2.5 2.5", "-1.5 3", "0.5 -2.5"} : new String[] {"3 3.5", "-2.5 4", "0.5 5", "4 0.5", "-4 1"};
                    for (String h : husks) {
                        String[] q = h.split(" ");
                        t.cmd("summon minecraft:husk " + q[0] + " -60 " + q[1] + " {PersistenceRequired:1b}");
                    }
                }
            });
            grabar(t, new Grabadora.Toma(nombre, e.equals("aire") ? 5F : 4.6F, Camarografo.detras(YO).distancia(6.2F).altura(3.4F)).conJugador()
                    .en(0.8F, () -> t.cmd(S + " truco")));
            if (e.equals("agua")) {
                t.add(nombre + ": quitar huerto", 500, () -> {
                    t.cmd("fill -3 -60 -2 3 -60 3 minecraft:air");
                    t.cmd("fill -3 -61 -2 3 -61 3 minecraft:grass_block");
                });
            }
        }

        // ---------------------------------------------------------------- E-10: la evolución (de noche)
        if (Grabadora.quiere("E-10_evolucion")) {
            limpio(t, "E-10", 1500, 18000, null, () -> t.cmd(S + " limpiar"));
            t.add("E-10: nace", 7000, () -> t.cmd(S + " dar fuego"));
            t.add("E-10: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-10_evolucion", 8F, Camarografo.tripode(new Vec3(-1.2, -58.6, 4.8), YO).mira(1.5F)).conJugador()
                    .en(0.1F, () -> Protagonista.get().cortar().natural().ponerEn(new Vec3(0.5, -60, 0.5), 0F).mirar(() -> espiritin()))
                    .en(0.8F, () -> t.cmd(S + " lazo 700")));
        }

        // ---------------------------------------------------------------- E-10b: la forma final (sigue de la toma anterior, o lo prepara)
        // ---------------------------------------------------------------- E-17: las animaciones de cerca (las tres edades de un elemento)
        for (String el : new String[] {"fuego", "agua", "tierra", "aire", "luz", "sombra"}) {
            String nombre = "E-17_animaciones_" + el;
            if (!Grabadora.quiere(nombre)) {
                continue;
            }
            limpio(t, nombre, 2500, 6000, null, () -> {
                t.cmd(S + " llamar");
                t.cmd("tp @a 0.5 -60 -9.5 0 0");
                t.cmd("fill -6 -60 1 6 -56 8 minecraft:air");
                t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria edades " + el);
            });
            grabar(t, new Grabadora.Toma(nombre, 14F,
                    Grabadora.mover(new Vec3(3.6, -58.9, 1.5), new Vec3(-2.2, -58.9, 1.3), new Vec3(1.2, -59.0, 4.4), new Vec3(0.2, -59.0, 4.6), 14F))
                    .en(3.0F, () -> t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria gesto curioso"))
                    .en(5.4F, () -> t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria gesto colita"))
                    .en(7.6F, () -> t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria gesto estirar"))
                    .en(10.6F, () -> t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria gesto sacudir")));
            t.add(nombre + ": quitar", 800, () -> {
                t.cmd("execute positioned 0.5 -60 0.5 run " + S + " galeria quitar");
                t.cmd(S + " llamar");
            });
        }

        // ---------------------------------------------------------------- E-16: de bebé a adulto, de corrido
        if (Grabadora.quiere("E-16_tres_edades")) {
            limpio(t, "E-16", 1500, 6000, null, () -> t.cmd(S + " limpiar"));
            t.add("E-16: nace", 7000, () -> t.cmd(S + " dar agua"));
            t.add("E-16: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-16_tres_edades", 21F, Camarografo.tripode(new Vec3(-1.4, -58.5, 5.6), YO).mira(1.5F)).conJugador()
                    .en(0.1F, () -> Protagonista.get().cortar().natural().ponerEn(new Vec3(0.5, -60, 0.5), 0F).mirar(() -> espiritin()))
                    .en(1.5F, () -> t.cmd(S + " lazo 700"))
                    .en(11.0F, () -> t.cmd(S + " lazo 2000")));
        }
        if (Grabadora.quiere("E-10b_forma_final")) {
            limpio(t, "E-10b", 1500, 18000, null, () -> t.cmd(S + " limpiar"));
            t.add("E-10b: nace", 7000, () -> t.cmd(S + " dar luz"));
            t.add("E-10b: evoluciona", 6000, () -> t.cmd(S + " lazo 700"));
            t.add("E-10b: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-10b_forma_final", 8.5F, Camarografo.tripode(new Vec3(-1.4, -58.5, 5.6), YO).mira(1.5F)).conJugador()
                    .en(0.1F, () -> Protagonista.get().cortar().natural().ponerEn(new Vec3(0.5, -60, 0.5), 0F).mirar(() -> espiritin()))
                    .en(0.8F, () -> t.cmd(S + " lazo 2000")));
        }

        // ---------------------------------------------------------------- E-11: un creeper y se esconde
        if (Grabadora.quiere("E-11_susto")) {
            limpio(t, "E-11", 7000, 6000, "aire", () -> {
            });
            t.add("E-11: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-11_susto", 6F, Camarografo.lado(YO).distancia(5.4F).altura(1.7F).adelante(1.8F)).conJugador()
                    .en(1.2F, () -> t.cmd("summon minecraft:creeper 0.5 -60 4.0 {Rotation:[180f,0f],PersistenceRequired:1b,NoAI:1b}")));
        }

        // ---------------------------------------------------------------- E-12: baila con el tocadiscos
        if (Grabadora.quiere("E-12_baile")) {
            limpio(t, "E-12", 7000, 6000, "tierra", () -> t.cmd("setblock 2 -60 2 minecraft:jukebox"));
            t.add("E-12: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-12_baile", 7F, Camarografo.frente(YO).distancia(3.4F).altura(1.9F)).conJugador()
                    .en(0.3F, () -> t.cmd("setblock 2 -60 2 minecraft:jukebox[has_record=true]")));
            t.add("E-12: quitar", 500, () -> t.cmd("setblock 2 -60 2 minecraft:air"));
        }

        // ---------------------------------------------------------------- E-13: sentado en la cabeza (hay que estar quieto 8 s antes)
        if (Grabadora.quiere("E-13_cabeza")) {
            limpio(t, "E-13", 16000, 6000, "aire", () -> {
            });
            grabar(t, new Grabadora.Toma("E-13_cabeza", 7F, Camarografo.orbita(YO, 18F).distancia(3.6F).altura(2.3F)).conJugador()
                    .en(2.5F, () -> Protagonista.get().cortar().exacto().caminar(new Vec3(0.5, -60, 9.5))));
        }
        // ---------------------------------------------------------------- E-14: el farol de noche, con todos alrededor
        if (Grabadora.quiere("E-14_farol")) {
            limpio(t, "E-14", 1500, 12800, null, () -> {
                for (String e : elementos) {
                    t.cmd(S + " dar " + e);
                }
                t.cmd("fill -3 -60 4 3 -58 10 minecraft:air");
                t.cmd("execute positioned 0 -60 7 run " + S + " hogar");
            });
            t.add("E-14: llegan", 7000, () -> t.cmd("tp @a 0.5 -60 2.5 0 0"));
            // empieza al atardecer con todos dando vueltas; a media toma cae la noche y se acurrucan a dormir
            grabar(t, new Grabadora.Toma("E-14_farol", 10F,
                    Grabadora.mover(new Vec3(4.5, -57.6, 2.5), new Vec3(-3.5, -58.6, 4.0), new Vec3(0.5, -59.0, 7.5), new Vec3(0.5, -59.2, 7.5), 10F)).conJugador()
                    .en(4.5F, () -> t.cmd("time set 14500")));
        }
        // ---------------------------------------------------------------- E-15: se tira de una torre y Soplo lo atrapa
        if (Grabadora.quiere("E-15_caida")) {
            limpio(t, "E-15", 7000, 6000, "aire", () -> {
                t.cmd("fill -2 -60 -5 2 -31 1 minecraft:stone_bricks");
                // un puente que no se ve: el jugador busca un camino seguro y solo así sale de la torre (se quita antes de que llegue)
                t.cmd("fill -1 -31 2 1 -31 7 minecraft:barrier");
                t.cmd("tp @a 0.5 -30 -3.5 0 0");
            });
            t.add("E-15: al hombro", 600, () -> t.cmd(S + " hombro"));
            grabar(t, new Grabadora.Toma("E-15_caida", 10F, Camarografo.frente(YO).distancia(5.5F).altura(1.6F).rumboFijo()).conJugador()
                    .en(0.4F, () -> Protagonista.get().cortar().exacto().ponerEn(new Vec3(0.5, -30, -3.5), 0F).caminar(new Vec3(0.5, -30, 6.5)))
                    .en(1.1F, () -> t.cmd("fill -1 -31 2 1 -31 7 minecraft:air")));
            t.add("E-15: quitar la torre", 600, () -> {
                t.cmd("tp @a 0.5 -60 12.5 0 0");
                t.cmd("fill -2 -60 -5 2 -31 7 minecraft:air");
            });
        }
        // ---------------------------------------------------------------- E-18: pelea de noche (forma final, agresivo, contra zombis)
        if (Grabadora.quiere("E-18_pelea")) {
            limpio(t, "E-18", 3000, 18000, "fuego", () -> {
            });
            t.add("E-18: forma final", 14000, () -> t.cmd(S + " lazo 5000"));
            t.add("E-18: agresivo y zombis", 1200, () -> {
                t.cmd(S + " actitud 2");
                t.cmd(S + " hombro");
                oleada(t, 3, 12.5);
            });
            // zombis más duros y en tres oleadas, para que la pelea dure y se vean los tres tipos de ataque
            grabar(t, new Grabadora.Toma("E-18_pelea", 16F, Camarografo.orbita(VideoEspiritus::espiritin, 12F).distancia(7.5F).altura(2.6F).suave(0.6F))
                    .conJugador()
                    .en(5F, () -> oleada(t, 2, 11.5))
                    .en(10F, () -> oleada(t, 3, -10.5)));
        }
        // ---------------------------------------------------------------- E-19: montado, a volar (sube, gira, se inclina, baja en picada)
        if (Grabadora.quiere("E-19_vuelo")) {
            limpio(t, "E-19", 3000, 6000, "fuego", () -> {
            });
            t.add("E-19: forma final", 14000, () -> t.cmd(S + " lazo 5000"));
            t.add("E-19: monturas y montar", 1500, () -> {
                t.cmd(S + " monturas");
                t.cmd("ride @p mount @e[type=spiritlings:espiritin,limit=1,sort=nearest]");
                mirar(0F, 0F);
            });
            var opc = net.minecraft.client.Minecraft.getInstance().options;
            // despega antes de grabar (subiendo, la cámara de la toma queda por debajo y el lomo tapa al jinete)
            t.add("E-19: despegar", 2000, () -> {
                opc.keyJump.setDown(true);
                opc.keyUp.setDown(true);
            });
            t.add("E-19: ya arriba", 600, () -> opc.keyJump.setDown(false));
            Grabadora.Toma toma = new Grabadora.Toma("E-19_vuelo", 15F, Camarografo.detras(YO).distancia(8.5F).altura(3.8F).suave(0.7F)).conJugador()
                    .en(0.1F, () -> {
                        mirar(0F, -8F);
                        opc.keyUp.setDown(true);
                    })
                    .en(2.6F, () -> mirar(0F, 0F))
                    .en(5.2F, () -> t.cmd(S + " truco"))
                    .en(6.2F, () -> t.cmd(S + " truco"))
                    .en(8.6F, () -> t.cmd(S + " truco"))
                    .en(10F, () -> opc.keySprint.setDown(true))
                    .en(12.2F, () -> {
                        opc.keySprint.setDown(false);
                        mirar(sumaGiro, 30F);
                    })
                    .en(11.4F, () -> {
                        // unos zombis delante (caen al suelo) para que en la picada les suelte su meteoro
                        for (int k = -1; k <= 1; k++) {
                            t.cmd("execute at @p rotated ~ 0 run summon minecraft:zombie ^" + (k * 2) + " ^ ^16 {PersistenceRequired:1b}");
                        }
                    })
                    .en(12.8F, () -> t.cmd(S + " truco"))
                    .en(13.5F, () -> t.cmd(S + " truco"))
                    .en(14.2F, () -> mirar(sumaGiro, 0F))
                    .en(14.8F, () -> {
                        opc.keyUp.setDown(false);
                        opc.keyJump.setDown(false);
                    });
            // vueltas: a la derecha de 4 a 7 s y a la izquierda de 7.5 a 10 s (poco a poco, como con el ratón)
            for (int k = 0; k < 15; k++) {
                toma.en(4F + k * 0.2F, () -> girar(6F));
                toma.en(7.5F + k * 0.17F, () -> girar(-6F));
            }
            grabar(t, toma);
            t.add("E-19: bajarse", 800, () -> t.cmd("ride @p dismount"));
        }
        // ---------------------------------------------------------------- E-21: el jinete de lado (quieto en el aire y volando rápido)
        if (Grabadora.quiere("E-21_jinete")) {
            limpio(t, "E-21", 3000, 6000, "fuego", () -> {
            });
            t.add("E-21: forma final", 14000, () -> t.cmd(S + " lazo 5000"));
            t.add("E-21: montar", 1500, () -> {
                t.cmd(S + " monturas");
                t.cmd("ride @p mount @e[type=spiritlings:espiritin,limit=1,sort=nearest]");
                mirar(0F, 0F);
            });
            var o21 = net.minecraft.client.Minecraft.getInstance().options;
            t.add("E-21: despegar", 1500, () -> o21.keyJump.setDown(true));
            t.add("E-21: arriba", 800, () -> o21.keyJump.setDown(false));
            grabar(t, new Grabadora.Toma("E-21_jinete", 10F, Camarografo.lado(YO).distancia(7F).altura(1.2F).suave(0.25F)).conJugador()
                    .en(3.5F, () -> o21.keyUp.setDown(true))
                    .en(5.5F, () -> o21.keySprint.setDown(true))
                    .en(9.6F, () -> {
                        o21.keyUp.setDown(false);
                        o21.keySprint.setDown(false);
                    }));
            t.add("E-21: bajarse", 800, () -> t.cmd("ride @p dismount"));
        }
        // ---------------------------------------------------------------- E-22: el adulto camina a tu lado (y galopa cuando corres)
        if (Grabadora.quiere("E-22_paseo")) {
            limpio(t, "E-22", 3000, 6000, "fuego", () -> {
            });
            t.add("E-22: forma final", 14000, () -> {
                t.cmd(S + " lazo 5000");
                mirar(0F, 0F);
            });
            var o22 = net.minecraft.client.Minecraft.getInstance().options;
            grabar(t, new Grabadora.Toma("E-22_paseo", 12F, Camarografo.lado(YO).distancia(16F).altura(3.0F).suave(0.3F)).conJugador()
                    .en(0.8F, () -> o22.keyUp.setDown(true))
                    .en(5.0F, () -> o22.keySprint.setDown(true))
                    .en(8.5F, () -> {
                        o22.keySprint.setDown(false);
                        o22.keyUp.setDown(false);
                    }));
        }
        // ---------------------------------------------------------------- E-20: cada uno en su cama, del atardecer a la noche
        if (Grabadora.quiere("E-20_camas")) {
            limpio(t, "E-20", 3000, 11800, "agua", () -> {
            });
            t.add("E-20: camas", 3000, () -> {
                t.cmd("execute positioned 3 -60 5 run " + S + " hogar");
                t.cmd(S + " dar tierra");
                t.cmd("execute positioned -2 -60 7 run " + S + " hogar");
                t.cmd(S + " dar luz");
                t.cmd("execute positioned 1 -60 10 run " + S + " hogar");
                // el de fuego ya es adulto: su cama crece a grande (casi 3x3) y duerme encima de ella
                t.cmd(S + " dar fuego");
                t.cmd(S + " lazo 5000");
            });
            t.add("E-20: la cama del grande", 14000, () -> {
                t.cmd("execute positioned -4 -60 3 run " + S + " hogar");
                t.cmd(S + " dar sombra");
                t.cmd("tp @a 0.5 -60 -7.5 0 10");
            });
            t.add("E-20: que lleguen a su cama", 5000, () -> {
            });
            grabar(t, new Grabadora.Toma("E-20_camas", 12F,
                    Grabadora.mover(new Vec3(-7, -57.2, -1), new Vec3(7, -57.6, 1), new Vec3(-0.5, -59.6, 6.5), new Vec3(0, -59.6, 6.5), 12F)).conJugador()
                    .en(5.5F, () -> t.cmd("time set 17000")));
        }
        t.add("fin", 500, () -> {
            opcionesSueltas();
            Protagonista.soltar();
            // (sin matar al espiritín: si no, se desmaya y ya no sale en la siguiente toma)
            t.cmd("kill @e[type=!player,type=!spiritlings:espiritin]");
            t.cmd(S + " curar");
        });
    }

    /** Zombis (con más vida, para que la pelea dure) en fila, a cierta distancia. */
    private static void oleada(ClientTest.Script t, int cuantos, double z) {
        for (int k = 0; k < cuantos; k++) {
            t.cmd("summon minecraft:zombie " + (-3 + k * 3) + " -60 " + z
                    + " {PersistenceRequired:1b,Health:60f,Attributes:[{Name:\"generic.max_health\",Base:60d}]}");
        }
    }

    private static float sumaGiro;

    /** Hacia dónde mira el jugador (giro y cabeceo). */
    private static void mirar(float giro, float cabeceo) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null) {
            sumaGiro = giro;
            p.setYRot(giro);
            p.setXRot(cabeceo);
        }
    }

    /** Gira la vista un poco (como moviendo el ratón). */
    private static void girar(float grados) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null) {
            sumaGiro += grados;
            p.setYRot(sumaGiro);
        }
    }

    private static void opcionesSueltas() {
        var o = net.minecraft.client.Minecraft.getInstance().options;
        o.keyJump.setDown(false);
        o.keyUp.setDown(false);
        o.keySprint.setDown(false);
    }

    /** El espiritín del jugador (en el servidor del propio juego), para que el protagonista lo mire. */
    private static Entity espiritin() {
        var servidor = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return null;
        }
        return com.spiritlings.espiritu.Espiritus.afuera(servidor.getPlayerList().getPlayers().get(0));
    }
}
//#endif
