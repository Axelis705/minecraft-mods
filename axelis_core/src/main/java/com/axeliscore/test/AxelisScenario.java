package com.axeliscore.test;

import com.axeliscore.fx.client.Hud;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.DemoScreen;
import com.axeliscore.ui.Toasts;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/**
 * Prueba con cliente del estilo Axelis (escenario "axelis"): la pantalla de muestra con ese tema (botones, lista con su cuadro,
 * barras, tarjetas, ajustes), los avisos y una pantalla de juego de ejemplo dibujada con los pinceles de {@link Axelis} (barra de
 * jefe, panel, monedas, un personaje que habla y el arma). {@link #muestra} sirve de receta para el HUD de un mod.
 */
final class AxelisScenario {
    private static volatile boolean proporcional;

    private AxelisScenario() {
    }

    private static final double G = CoreScenario.G;
    private static final ResourceLocation MARA = Ids.core("textures/entity/persona/mara.png");
    /** Se dibuja el HUD de ejemplo. */
    static boolean hud;
    private static int aciertosAntes;
    /** Se dibuja el cuadro del arma que hay en la mano. */
    static boolean tarjetaArma;

    static void register() {
        Hud.add((g, w, h) -> {
            if (hud) {
                muestra(g, w, h);
            }
            if (tarjetaArma) {
                // el cuadro que sale al pasar el ratón por un arma de un mod con el estilo
                net.minecraft.world.item.ItemStack st = net.minecraft.client.Minecraft.getInstance().player.getMainHandItem();
                com.axeliscore.ui.InfoCard c = com.axeliscore.ui.client.Tooltips.cardFor(st, false);
                if (c != null) {
                    com.axeliscore.ui.client.Cards.draw(g, c, 24, 40, 1F);
                }
            }
        });
        ClientTest.scenario("axelis", AxelisScenario::pasos);
        ClientTest.scenario("pantalla", AxelisScenario::pantalla);
    }

    private static void limpiarChat() {
        //#if MC < 26.1
        net.minecraft.client.Minecraft.getInstance().gui.getChat().clearMessages(false);
        //#endif
    }

    private static void demo(java.util.function.Consumer<DemoScreen> fn) {
        if (Screens.current() instanceof DemoScreen d) {
            fn.accept(d);
        }
    }

    private static void pasos(ClientTest.Script t) {
        t.add("axelis: preparar", 6000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("kill @e[type=!player]");
            t.cmd("axeliscore galeria 0.5 -60 3.5 180");
            t.lookFrom(0.5, G, -2.5, 0.5, G + 1.4, 3.5);
            t.hud(true);
        });
        t.photo("1_botones", 1800, () -> {
            limpiarChat();
            Screens.open(new DemoScreen());
            demo(d -> {
                d.theme(5);
                d.showTab(0);
                UiScreen.fakeMouse = d.buttonCenter(2);
            });
        });
        t.photo("2_lista", 900, () -> demo(d -> {
            d.showTab(1);
            d.pickRow(2);
            UiScreen.fakeMouse = d.rowCenter(4);
        }));
        t.photo("3_barras", 900, () -> demo(d -> {
            UiScreen.fakeMouse = null;
            d.showTab(2);
        }));
        t.photo("4_tarjetas", 900, () -> demo(d -> {
            d.showTab(3);
            d.pick(8);
            UiScreen.fakeMouse = d.cellCenter(9);
        }));
        t.photo("5_ajustes", 800, () -> demo(d -> {
            UiScreen.fakeMouse = null;
            d.showTab(4);
        }));
        t.photo("6_temas", 800, () -> demo(d -> d.showTab(5)));
        t.photo("7_abriendo", 60, () -> {
            Screens.close();
            Screens.open(new DemoScreen());
            demo(d -> d.theme(5));
        });
        t.add("axelis: cerrar", 500, Screens::close);
        t.photo("8_juego", 1000, () -> {
            hud = true;
            t.lookFrom(0.5, G, -6.5, 0.5, G + 6, 3.5);
        });
        t.photo("8_avisos", 900, () -> {
            hud = false;
            Toasts.addAxelis(Items.WHEAT, Component.literal("Misión completada"), Component.literal("La primera cosecha"), 0);
            Toasts.addAxelis(Items.AIR, Component.literal("Oleada 4 superada"), Component.literal("+60 monedas"), Axelis.VERDE);
        });
        // la ventana de un NPC con el estilo (Mara, la de las pruebas, con el tema cambiado solo aquí)
        t.add("axelis: npc", 1800, () -> {
            hud = false;
            Toasts.limpiar();
            com.axeliscore.npc.CoreNpcs.MARA.tema(com.axeliscore.ui.Theme.AXELIS);
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("give @a minecraft:emerald 28");
            t.cmd("execute as @p run axeliscore npc reiniciar");
            t.cmd("execute positioned 0.5 -60 4.5 run axeliscore npc poner axelis_core:mara");
            t.lookFrom(0.5, G, 1.0, 0.5, G + 1.5, 4.5);
        });
        // el personaje de modelo propio (Mara): de cuerpo entero y su cara en cuatro emociones
        t.add("axelis: personaje quieto", 1200, () -> {
            // quieta y mirando a la cámara (si no, pasea y se sale de la foto)
            t.cmd("execute as @e[type=axelis_core:npc] run data merge entity @s {NoAI:1b}");
            t.cmd("tp @e[type=axelis_core:npc] 0.5 -60 4.5 180 0");
        });
        t.photo("9_personaje", 1200, () -> t.lookFrom(1.9, G, 1.9, 0.5, G + 2.3, 4.5));
        t.photo("9_cara_feliz", 1100, () -> {
            t.lookFrom(0.9, G, 2.9, 0.5, G + 2.25, 4.5);
            emocion("feliz");
        });
        t.add("axelis: la emoción llega al cliente", 100, () -> {
            var l = CoreScenario.cerca(com.axeliscore.npc.Npc.class);
            t.check(!l.isEmpty() && l.get(0).emocion().equals("feliz"), "la emoción del NPC llega al cliente");
        });
        t.photo("9_cara_contento", 1100, () -> emocion("contento"));
        t.photo("9_cara_alegre", 1100, () -> emocion("alegre"));
        t.photo("9_cara_apenado", 1100, () -> emocion("apenado"));
        t.photo("9_cara_enojado", 1100, () -> emocion("enojado"));
        t.photo("9_cara_sorprendido", 1100, () -> emocion("sorprendido"));
        t.photo("9_cara_triste", 1100, () -> emocion("triste"));
        t.photo("9_cara_pensativo", 1100, () -> emocion("pensativo"));
        // los cuatro personajes de muestra juntos y un gesto con el cuerpo (encogerse de hombros)
        t.add("axelis: los cuatro personajes", 1500, () -> {
            emocion("");
            for (String[] q : new String[][] {{"lu", "-1.3"}, {"nilo", "2.3"}, {"iker", "4.1"}}) {
                t.cmd("execute positioned " + q[1] + " -60 4.5 run axeliscore npc poner axelis_core:" + q[0]);
            }
        });
        t.photo("9_personajes", 1500, () -> {
            t.cmd("execute as @e[type=axelis_core:npc] run data merge entity @s {NoAI:1b}");
            t.cmd("execute as @e[type=axelis_core:npc] at @s run tp @s ~ ~ ~ 180 0");
            t.lookFrom(1.4, G, 0.4, 1.4, G + 2.3, 4.5);
        });
        t.photo("9_gesto", 700, () -> t.cmd("axeliscore probar shrug"));
        t.add("axelis: quitar los otros personajes", 400, () -> {
            for (String q : new String[] {"lu", "nilo", "iker"}) {
                t.cmd("kill @e[type=axelis_core:npc,nbt={AxNpc:\"axelis_core:" + q + "\"}]");
            }
        });
        t.add("axelis: cara normal", 500, () -> {
            emocion("");
            t.cmd("execute as @e[type=axelis_core:npc] run data merge entity @s {NoAI:0b}");
            t.lookFrom(0.5, G, 1.0, 0.5, G + 1.5, 4.5);
        });
        t.photo("9_npc_tienda", 1600, () -> {
            limpiarChat();
            NpcScenario.hablarCon("axelis_core:mara");
        });
        t.add("axelis: tienda", 700, () -> NpcScenario.conPantalla(s -> {
            s.mostrar(2);
            s.elegir("", 1);
            UiScreen.fakeMouse = s.fila(2);
        }));
        t.photo("9_npc_tienda_2", 900, () -> {
        });
        t.photo("9_npc_misiones", 800, () -> NpcScenario.conPantalla(s -> {
            UiScreen.fakeMouse = null;
            s.mostrar(1);
        }));
        t.photo("9_npc_hablar", 1500, () -> NpcScenario.conPantalla(s -> s.mostrar(0)));
        t.photo("9_npc_amistad", 700, () -> NpcScenario.conPantalla(s -> s.mostrar(3)));
        // una misión aceptada: el rastreador a la derecha y la marca sobre el NPC, y el diario de misiones
        t.add("axelis: elegir misión", 500, () -> NpcScenario.conPantalla(s -> {
            s.mostrar(1);
            s.elegir("axelis_core:pan", -1);
        }));
        t.add("axelis: aceptar misión", 900, () -> NpcScenario.conPantalla(s -> s.pulsar("axelis_core.mision.aceptar")));
        t.photo("9_rastreador", 900, () -> {
            Screens.close();
            t.lookFrom(-1.2, G, 0.2, -0.6, G + 1.7, 4.5);
        });
        t.add("axelis: se va el aviso", 4200, () -> {
        });
        t.photo("9_diario", 900, () -> com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.npc.NpcAcciones.DIARIO));
        t.add("axelis: diario con el estilo", 300, () -> {
            t.check(Screens.current() instanceof UiScreen u && u.tema() != null && u.tema().axelis, "el diario sale con el estilo Axelis");
            Screens.close();
        });
        // el diálogo del estilo: una franja de cristal abajo (escribiéndose y con las respuestas)
        t.photo("9_dialogo_escribiendo", 1300, () -> t.cmd("axeliscore efecto dialogo_axelis"));
        t.photo("9_dialogo_respuestas", 3600, () -> {
        });
        t.add("axelis: cerrar diálogo", 300, Screens::close);
        // la barra de jefe del estilo (el Coloso de muestra): se llena al aparecer, cambia de fase con su título y marca el daño
        t.add("axelis: jefe", 2600, () -> {
            Screens.close();
            UiScreen.fakeMouse = null;
            t.cmd("kill @e[type=!player]");
            // el Coloso empieza dormido (una estatua): desde lejos no despierta
            t.cmd("execute positioned 0.5 -60 -2.5 rotated 0 0 run axeliscore combate jefe dormido");
            t.lookFrom(3.0, G + 1.0, -3.2, 0.5, G + 4.4, 7.5);
        });
        t.photo("10_jefe_dormido", 300, AxelisScenario::limpiarChat);
        t.add("axelis: el jefe sigue dormido", 100, () -> {
            var j = CoreScenario.jefe();
            t.check(j != null && j.dormido(), "el Coloso empieza dormido y no despierta mientras el jugador está lejos");
        });
        // despierta: se levanta, ruge, sale su nombre en la franja chica de arriba y aparece la barra
        t.photo("10_jefe_despierta", 2450, () -> t.cmd("axeliscore combate despertar"));
        // mirando un poco por encima de su cabeza: así no sale la tarjeta de "lo que miras" y el jefe no tapa su barra
        t.add("axelis: termina de despertar", 1500, () -> t.lookFrom(3.0, G + 1.0, -1.2, 0.5, G + 4.9, 7.5));
        t.photo("10_jefe", 300, AxelisScenario::limpiarChat);
        t.photo("10_jefe_martillazo", 1000, () -> t.cmd("axeliscore combate ataque martillazo"));
        t.add("axelis: termina el martillazo", 2200, () -> {
        });
        t.photo("10_jefe_fase2_titulo", 450, () -> t.cmd("axeliscore combate fase 1"));
        t.add("axelis: termina la entrada", 2600, () -> {
        });
        t.photo("10_jefe_golpe", 250, () -> t.cmd("execute as @e[type=axelis_core:coloso] run damage @s 45"));
        t.add("axelis: jefe en el cliente", 100, () -> {
            var j = CoreScenario.jefe();
            t.check(j != null && j.barraAxelis() && j.fase() == 1, "el Coloso usa la barra del estilo Axelis y está en la fase 2");
            // el tamaño de la interfaz: se cambia a 2 y el Core lo regresa a 3 al momento (la ventana de verdad queda en 3)
            var mc = net.minecraft.client.Minecraft.getInstance();
            com.axeliscore.client.EscalaInterfaz.aplicar(2);
            boolean en2 = (int) mc.getWindow().getGuiScale() == 2;
            com.axeliscore.client.EscalaInterfaz.aplicar(3);
            t.check(en2 && mc.options.guiScale().get() == 3 && (int) mc.getWindow().getGuiScale() == 3,
                    "el Core cambia el tamaño de la interfaz al momento (2 y de vuelta a 3)");
            // daño proporcional: la regla (sin armadura 70 %, diamante ~23 %, armadura exagerada 21 %, nunca más del 90 %)
            var r = new com.axeliscore.combat.Proporcional();
            t.check(Math.abs(r.parte(14, 0, 0) - 0.70F) < 0.001F && Math.abs(r.parte(14, 20, 8) - 0.2333F) < 0.001F
                    && Math.abs(r.parte(14, 5000, 5000) - 0.21F) < 0.001F && Math.abs(r.parte(500, 0, 0) - 0.9F) < 0.001F,
                    "la regla del daño proporcional da las partes esperadas");
        });
        // daño proporcional de verdad: un jugador con 1000 de vida y la mejor armadura posible pierde el 21 % con un golpe de 14 del
        // Coloso, y un golpe de 5000 al Coloso le quita como mucho el 10 % de su vida (un poco menos: su armadura también cuenta)
        t.add("axelis: daño proporcional", 1500, () -> CoreScenario.onServer(l -> {
            var sp = l.getServer().getPlayerList().getPlayers().get(0);
            var j = l.getEntitiesOfClass(com.axeliscore.combat.Jefe.class, sp.getBoundingBox().inflate(40)).get(0);
            var modo = sp.gameMode.getGameModeForPlayer();
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var vida = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            var arm = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            var dur = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
            double vida0 = vida.getBaseValue(), arm0 = arm.getBaseValue(), dur0 = dur.getBaseValue();
            vida.setBaseValue(1000);
            arm.setBaseValue(30);
            dur.setBaseValue(20);
            sp.setHealth(1000F);
            com.axeliscore.plat.Plat.sinInvulnerable(sp);
            com.axeliscore.combat.Combate.danar(sp, com.axeliscore.combat.Combate.fuente(l, j), 14F);
            float queda = sp.getHealth();
            float jefe0 = j.getHealth();
            com.axeliscore.plat.Plat.sinInvulnerable(j);
            com.axeliscore.plat.Plat.hurt(j, l.damageSources().playerAttack(sp), 5000F);
            float jefe1 = j.getHealth();
            vida.setBaseValue(vida0);
            arm.setBaseValue(arm0);
            dur.setBaseValue(dur0);
            sp.setHealth(sp.getMaxHealth());
            sp.setGameMode(modo);
            com.axeliscore.AxelisCore.LOGGER.info("AXCORE_PROPORCIONAL jugador={} jefe={}->{}", queda, jefe0, jefe1);
            proporcional = Math.abs(queda - 790F) < 1F && jefe0 - jefe1 > 20F && jefe0 - jefe1 <= j.getMaxHealth() * 0.1F + 0.01F;
        }));
        t.add("axelis: daño proporcional (revisar)", 100, () -> t.check(proporcional,
                "con 1000 de vida y la mejor armadura el Coloso quita el 21 %, y un golpe de 5000 le quita como mucho el 10 % al Coloso"));
        // la fase 3: grietas de hielo, fragmentos que flotan alrededor y cuchillas en los brazos
        t.add("axelis: jefe a la fase 3", 3200, () -> t.cmd("axeliscore combate fase 2"));
        t.photo("10_jefe_fase3", 300, AxelisScenario::limpiarChat);
        // una criatura de un mod con el estilo (AxelisCore.estiloAxelis): barra de vida, número de daño y cuadro de "lo que miras"
        t.add("axelis: criatura", 1800, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("summon axelis_core:bestia 0.5 -60 4.5 {NoAI:1b}");
            t.lookFrom(1.6, G + 0.3, 0.6, 0.5, G + 0.8, 4.5);
        });
        t.photo("11_criatura_golpe", 350, () -> t.cmd("damage @e[type=axelis_core:bestia,limit=1] 6"));
        // los estados del propio jugador (fichas arriba de la barra de objetos)
        t.add("axelis: en supervivencia para los estados", 1200, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("gamemode survival @p");
        });
        t.photo("12_estados", 900, () -> {
            t.cmd("execute as @p run axeliscore combate estado quemado 30 2");
            t.cmd("execute as @p run axeliscore combate estado congelado 20");
            t.cmd("execute as @p run axeliscore combate estado sangrado 12");
            t.lookFrom(0.5, G, 0.5, 0.5, G + 1.2, 6.5);
        });
        t.add("axelis: quitar estados", 300, () -> {
            t.check(!com.axeliscore.combat.client.EstadosCliente.de(net.minecraft.client.Minecraft.getInstance().player.getId()).isEmpty(),
                    "el jugador tiene estados (se ven sus fichas)");
            t.cmd("execute as @p run axeliscore combate limpiar");
            t.cmd("gamemode creative @p");
        });
        // los minijuegos con el tema Axelis (se juegan solos)
        t.photo("13_juego_barra", 3000, () -> juego(new com.axeliscore.juego.client.BarraPunto().intentos(3).velocidad(1.1F)
                .zonas(0.20F, 0.06F), "Vendimia", "Detén la barra en la zona verde con Espacio"));
        t.photo("13_juego_aguja", 3200, () -> juego(new com.axeliscore.juego.client.Aguja().duracion(14).zona(0.24F).cortes(4.5F, 11F),
                "Destilar", "Mantén la aguja en la zona verde"));
        t.photo("13_juego_ritmo", 3200, () -> juego(new com.axeliscore.juego.client.Ritmo().bpm(104).golpes(12).ventanas(0.06F, 0.14F),
                "Machacar", "Pulsa Espacio al ritmo"));
        t.photo("13_juego_secuencia", 3000, () -> juego(new com.axeliscore.juego.client.Secuencia()
                .paso(com.axeliscore.juego.client.Minijuego.TECLA_W, 1.0F, "lanzar")
                .paso(com.axeliscore.juego.client.Minijuego.ESPACIO, 1.8F, "atrapar")
                .paso(com.axeliscore.juego.client.Minijuego.TECLA_D, 2.6F, "girar"), "Show", "Pulsa cada tecla cuando llegue al centro"));
        t.add("axelis: cerrar minijuego", 300, Screens::close);
        // el arma de muestra (ballesta de cristal): en la mano con su mira y sus balas del estilo, al disparar y al recargar
        t.add("axelis: arma", 1600, () -> {
            Screens.close();
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("give @p axelis_core:ballesta_cristal");
            t.lookFrom(0.5, G, 0.5, 0.5, G + 1.6, 8.5);
        });
        t.photo("14_arma", 500, () -> t.check(com.axeliscore.arma.client.ArmasCliente.enMano() != null, "la ballesta de cristal está en la mano"));
        // un blanco quieto enfrente: el fragmento le pega y el servidor avisa (marca en la mira, sonido y golpecito de cámara)
        t.add("axelis: arma blanco", 700, () -> {
            t.cmd("summon minecraft:husk 0.5 -60 6.5 {NoAI:1b,Rotation:[180f,0f]}");
            aciertosAntes = com.axeliscore.arma.client.ArmasCliente.aciertos;
        });
        t.photo("14_arma_disparo", 250, com.axeliscore.arma.client.ArmasCliente::pruebaDisparar);
        t.photo("14_arma_recarga", 600, () -> t.check(com.axeliscore.arma.client.ArmasCliente.aciertos > aciertosAntes,
                "el proyectil del arma avisa al tirador que pegó (marca en la mira)"));
        t.photo("14_arma_tarjeta", 1400, () -> {
            tarjetaArma = true;
            t.check(com.axeliscore.ui.client.Tooltips.cardFor(net.minecraft.client.Minecraft.getInstance().player.getMainHandItem(), false) != null,
                    "el arma de un mod con el estilo trae su cuadro");
        });
        t.add("axelis: arma fuera", 100, () -> tarjetaArma = false);
        // los moldes de ataques (combat/Moldes): primero la prueba de los siete (cada uno le pega a un blanco quieto; la embestida y el
        // salto mueven al jefe; invocar trae ayudantes) y luego fotos de tres de ellos contra el jugador
        t.add("axelis: moldes", 33000, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("execute positioned 20.5 -60 0.5 run axeliscore combate moldes");
            t.lookFrom(31.0, G + 2.5, 5.5, 20.5, G + 1.5, 5.5);
        });
        t.add("axelis: moldes resultado", 100, () -> t.check(com.axeliscore.combat.MoldesPrueba.resultado.startsWith("7/7"),
                "los siete moldes de ataques funcionan (" + com.axeliscore.combat.MoldesPrueba.resultado + ")"));
        for (String molde : new String[]{"embestida", "salto", "invocar"}) {
            t.add("axelis: molde " + molde, 2600, () -> {
                // lejos y abajo antes de matarlos: así el jefe anterior no se queda muriendo junto a la cámara
                t.cmd("tp @e[type=!player] 0.5 -400 0.5");
                t.cmd("kill @e[type=!player]");
                t.cmd("execute positioned 0.5 -60 -2.5 rotated 0 0 run axeliscore combate jefe");
                t.lookFrom(3.0, G + 1.0, -3.2, 0.5, G + 3.0, 7.5);
            });
            t.photo("15_molde_" + molde, molde.equals("invocar") ? 1500 : molde.equals("salto") ? 420 : 620,
                    () -> t.cmd("axeliscore combate molde " + molde));
            t.add("axelis: molde " + molde + " termina", 1600, () -> {
            });
        }
        // el enemigo de muestra (combat/Enemigo): pelea como los jefes pero sin barra grande; su mordida avisa con un abanico
        t.add("axelis: enemigo", 2200, () -> {
            t.cmd("tp @e[type=!player] 0.5 -400 0.5");
            t.cmd("kill @e[type=!player]");
            t.cmd("summon axelis_core:acechador 0.5 -60 3.5 {Rotation:[180f,0f]}");
            t.lookFrom(2.2, G + 0.4, -0.6, 0.5, G + 0.9, 3.5);
        });
        t.photo("16_enemigo", 500, () -> t.cmd("execute as @e[type=axelis_core:acechador] run damage @s 6"));
        t.photo("16_enemigo_brinco", 300, () -> t.cmd("axeliscore combate ataque brinco"));
        t.add("axelis: enemigo brinco termina", 1500, () -> {
        });
        t.photo("16_enemigo_mordida", 300, () -> {
            var j = CoreScenario.jefe();
            t.check(j instanceof com.axeliscore.character.Acechador && !j.esJefe() && j.getHealth() < j.getMaxHealth(),
                    "el enemigo de muestra está, no es jefe (sin barra grande) y recibe daño");
            t.cmd("axeliscore combate ataque mordida");
        });
        t.add("axelis: enemigo termina", 1200, () -> {
        });
        // la ventana de ajustes del Core (tecla F8)
        t.photo("17_ajustes", 900, () -> com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID));
        t.add("axelis: ajustes", 300, () -> {
            t.check(Screens.current() instanceof com.axeliscore.ui.AjustesScreen, "se abre la ventana de ajustes");
            Screens.close();
        });
        t.add("axelis: fin", 300, () -> {
            t.cmd("kill @e[type=!player]");
            Screens.close();
            com.axeliscore.npc.CoreNpcs.MARA.tema(com.axeliscore.ui.Theme.MADERA);
            hud = false;
            t.check(!Axelis.activo(), "el estilo Axelis no se queda encendido fuera de sus pantallas");
            t.check(Ui.font().width(Axelis.negra("REY")) > Ui.font().width("REY") + 6, "la letra Negra se cargó (es más ancha que la de Minecraft)");
            t.check(Ui.font().width(Axelis.fina("Illi")) != Ui.font().width("Illi"), "la letra Fina se cargó (mide distinto que la de Minecraft)");
        });
        pantalla(t);
    }

    /** El modo de pantalla, solo (escenario "pantalla"). */
    private static void pantalla(ClientTest.Script t) {
        // el modo de pantalla (al final: cambia el tamaño de la ventana): sin bordes del tamaño del monitor, y de vuelta a ventana
        t.add("pantalla: de fábrica", 200, () -> {
            // de fábrica no se toca nada; lo que un Core viejo escribió solo tampoco cuenta; lo que se escoge en F8, sí
            var c = com.axeliscore.data.Config.of(com.axeliscore.AxelisCore.MODID);
            t.check(com.axeliscore.client.ModoPantalla.modo() == 0 && com.axeliscore.client.EscalaInterfaz.elegida() == 0, "de fábrica el Core no toca la pantalla ni la interfaz");
            t.check(net.minecraft.client.Minecraft.getInstance().options.guiScale().get() != 3, "la interfaz sigue como la tenía el jugador: " + net.minecraft.client.Minecraft.getInstance().options.guiScale().get());
            c.set("modo_pantalla", 1);
            c.set("escala_interfaz", 3);
            t.check(com.axeliscore.client.ModoPantalla.modo() == 0 && com.axeliscore.client.EscalaInterfaz.elegida() == 0, "lo que escribió un Core viejo no cuenta");
            c.set("pantalla_elegida", true);
            c.set("escala_elegida", true);
            t.check(com.axeliscore.client.ModoPantalla.modo() == 1 && com.axeliscore.client.EscalaInterfaz.elegida() == 3, "lo que se escoge en F8 sí cuenta");
            com.axeliscore.client.ModoPantalla.poner(0);
            c.set("escala_interfaz", 0);
            c.set("escala_elegida", false);
            t.check(com.axeliscore.client.ModoPantalla.hayOpcion(), "se encuentra la opción de pantalla completa de Minecraft");
        });
        t.photo("ajustes_general", 900, () -> com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID));
        t.add("cerrar ajustes", 300, () -> Screens.open(null));
        if (com.axeliscore.client.ModoPantalla.aMano()) {
            // hasta 1.21 el Core maneja la ventana: sin bordes del tamaño del monitor, de vuelta a ventana, y se deja como estaba
            int[] ventana = new int[2];
            t.add("pantalla: sin bordes", 900, () -> {
                int[] ahora = com.axeliscore.client.ModoPantalla.tamano();
                ventana[0] = ahora[0];
                ventana[1] = ahora[1];
                t.check(com.axeliscore.client.ModoPantalla.aplicar(com.axeliscore.client.ModoPantalla.SIN_BORDES),
                        "se puede poner la pantalla completa en ventana");
            });
            t.add("pantalla: revisar", 700, () -> t.check(com.axeliscore.client.ModoPantalla.estaSinBordes(),
                    "la ventana queda sin bordes y del tamaño del monitor"));
            // desde pantalla completa: Minecraft sale un cuadro después y le devolvía su tamaño viejo (el error que vio Axelis)
            t.add("pantalla: completa", 1500, () -> com.axeliscore.client.ModoPantalla.aplicar(com.axeliscore.client.ModoPantalla.COMPLETA));
            t.add("pantalla: de completa a sin bordes", 1500, () -> com.axeliscore.client.ModoPantalla.aplicar(com.axeliscore.client.ModoPantalla.SIN_BORDES));
            t.add("pantalla: revisar otra vez", 700, () -> t.check(com.axeliscore.client.ModoPantalla.estaSinBordes(),
                    "de pantalla completa a completa en ventana también queda del tamaño del monitor"));
            t.add("pantalla: ventana", 700, () -> {
                t.check(com.axeliscore.client.ModoPantalla.aplicar(com.axeliscore.client.ModoPantalla.VENTANA), "se puede volver a ventana");
                t.check(!com.axeliscore.client.ModoPantalla.estaSinBordes(), "de vuelta en ventana ya no está sin bordes");
            });
            t.add("pantalla: como estaba", 600, () -> com.axeliscore.client.ModoPantalla.tamano(ventana[0], ventana[1]));
        }
    }

    /**
     * Una pantalla de juego de ejemplo con el estilo Axelis. Todo va encima del mundo, así que el texto suelto lleva contorno y lo
     * demás va sobre cristal. Nada tapa el centro de la pantalla.
     */
    static void muestra(G g, int w, int h) {
        // --- barra del jefe: nombre en Negra, barra con diamantes en las puntas, fase debajo
        Component nombre = Axelis.negra("Rey Cuervo");
        Axelis.contorno(g, nombre, (w - Ui.font().width(nombre)) / 2, 12, Axelis.BLANCO, 1F);
        int bw = Math.min(236, w * 2 / 5), bx = (w - bw) / 2, by = 29;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 6, Ui.alpha(Axelis.NEGRO, 0.85F));
        Axelis.barra(g, bx, by, bw, 5, 0.58F, Axelis.ROJO, 0.05F, 1F);
        g.fill(bx + bw / 3, by, bx + bw / 3 + 1, by + 5, Ui.alpha(Axelis.NEGRO, 0.85F));
        g.fill(bx + bw * 2 / 3, by, bx + bw * 2 / 3 + 1, by + 5, Ui.alpha(Axelis.NEGRO, 0.85F));
        Axelis.diamante(g, bx - 2, by + 2, 4, Axelis.ORO, 1F);
        Axelis.diamante(g, bx + bw + 1, by + 2, 4, Axelis.ORO, 1F);
        String fase = "Fase 2 · Tormenta";
        int fw = Axelis.anchoEtiqueta(fase, 2), fx = (w - fw) / 2 + 10;
        Axelis.diamante(g, fx - 24, 44, 1, Axelis.ORO, 1F);
        Axelis.diamante(g, fx - 17, 44, 1, Axelis.ORO, 1F);
        Axelis.diamanteHueco(g, fx - 10, 44, 1, Axelis.GRIS, 1F);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    Axelis.etiqueta(g, fase, fx + dx, 41 + dy, Ui.alpha(Axelis.NEGRO, 0.70F));
                }
            }
        }
        Axelis.etiqueta(g, fase, fx, 41, Axelis.ORO_CLARO);
        // --- números de daño
        Axelis.contorno(g, Axelis.negra("18"), w / 2 + 36, 92, Axelis.ORO, 1F);
        Axelis.contorno(g, Axelis.fina("7"), w / 2 - 32, 150, Axelis.BLANCO, 1F);

        // --- panel de la granja (a la derecha)
        int pw = 140, ph = 92, px = w - pw - 12, py = 70;
        Axelis.panel(g, px, py, pw, ph, 17, 1F, 1F);
        Axelis.etiqueta(g, "Granja de Axelis", px + 8, py + 6, Axelis.GRIS);
        Axelis.icono(g, px + 8, py + 23, Axelis.Icono.CALAVERA, 1F);
        Axelis.negra(g, "Oleada 5", px + 22, py + 23, Axelis.BLANCO);
        Axelis.etiquetaDer(g, "Jefe", px + pw - 8, py + 25, Axelis.ROJO_CLARO);
        Axelis.texto(g, "Enemigos", px + 8, py + 41, Axelis.GRIS);
        Axelis.textoDer(g, "4/19", px + pw - 8, py + 41, Axelis.BLANCO);
        Axelis.barra(g, px + 8, py + 51, pw - 16, 2, 0.21F, Axelis.ROJO);
        Axelis.icono(g, px + 7, py + 58, Axelis.Icono.BROTE, 1F);
        Axelis.texto(g, "Cultivos", px + 20, py + 60, Axelis.GRIS);
        Axelis.textoDer(g, "180", px + pw - 8, py + 60, Axelis.BLANCO);
        Axelis.barra(g, px + 8, py + 70, pw - 16, 2, 1F, Axelis.VERDE);
        Axelis.icono(g, px + 7, py + 76, Axelis.Icono.ESCUDO, 1F);
        Axelis.texto(g, "Defensores", px + 20, py + 78, Axelis.GRIS);
        Axelis.textoDer(g, "1", px + pw - 8, py + 78, Axelis.BLANCO);
        // monedas
        int my = py + ph + 6;
        Axelis.panel(g, px, my, pw, 19, 0, 1F, 0F);
        Axelis.icono(g, px + 8, my + 5, Axelis.Icono.MONEDA, 1F);
        Axelis.etiqueta(g, "Monedas", px + 22, my + 6, Axelis.TENUE);
        Axelis.negraDer(g, "155", px + pw - 8, my + 4, Axelis.BLANCO);

        // --- un personaje habla (abajo a la izquierda)
        int sube = w < 600 ? 26 : 0;   // en pantallas chicas, arriba de la barra de objetos
        int ow = 206, oh = 30, ox = 12, oy = h - oh - 14 - sube;
        Axelis.panel(g, ox, oy, ow, oh, 0, 1F, 0.67F);
        g.blit(MARA, ox + 7, oy + 7, 16, 16, 8, 8, 8, 8, 64, 64);
        g.blit(MARA, ox + 7, oy + 7, 16, 16, 40, 8, 8, 8, 64, 64);
        Axelis.marco(g, ox + 6, oy + 6, 18, 18, Ui.alpha(Axelis.BLANCO, 0.5F));
        Axelis.etiqueta(g, "Mara", ox + 30, oy + 6, Axelis.ORO);
        Axelis.texto(g, "¡Es el Rey! ¡Tírale a las alas!", ox + 30, oy + 17, Axelis.BLANCO);

        // --- el arma (abajo a la derecha): nombre, balas en Negra y un diamante por bala
        // (lo dibuja el Core solo para las armas de los mods con el estilo: aquí se llama a mano, con la mira al pegar en la cabeza)
        com.axeliscore.arma.client.ArmasCliente.municionAxelis(g, w, h, "Escopeta doble", 1, 2, 0.6F);
        com.axeliscore.arma.client.ArmasCliente.miraAxelis(g, w, h, 2F, 0.3F, 0F, 0.8F, true);
    }

    /** Abre un minijuego con el tema Axelis jugándose solo. */
    private static void juego(com.axeliscore.juego.client.Minijuego m, String nombre, String ayuda) {
        Screens.close();
        m.tema(com.axeliscore.ui.Theme.AXELIS);
        m.nombre(Component.literal(nombre));
        m.ayuda(Component.literal(ayuda));
        m.demo(true);
        com.axeliscore.juego.client.Minijuego.abrir(m);
    }

    /** Pone una emoción a los NPC de la prueba (en el servidor). */
    private static void emocion(String e) {
        CoreScenario.onServer(l -> {
            for (var n : l.getEntitiesOfClass(com.axeliscore.npc.Npc.class, new net.minecraft.world.phys.AABB(-24, -64, -24, 24, -40, 24))) {
                n.emocion(e);
            }
        });
    }
}
