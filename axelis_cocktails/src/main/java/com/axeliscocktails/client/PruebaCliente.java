package com.axeliscocktails.client;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.anim.client.PosesJugadorCliente;
import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.fx.client.MareoCliente;
import com.axeliscore.juego.client.Aguja;
import com.axeliscore.juego.client.BarraPunto;
import com.axeliscore.juego.client.Minijuego;
import com.axeliscore.juego.client.Ritmo;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.test.ClientTest;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * (Cliente) La prueba con fotos (cliente-core.yml con mod=axelis_cocktails): arma un bar con todo, fotografía cultivos, procesos, la barra,
 * los estantes, todas las bebidas, cada minijuego jugándose solo, el show de flair con la cámara de cine, la borrachera, las poses del
 * jugador, sentarse y el recetario.
 */
public final class PruebaCliente {
    private static final double OY = -60;
    private static boolean[] termino = new boolean[5];

    private PruebaCliente() {
    }

    private static int yo() {
        return Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getId();
    }

    public static void registrar() {
        ClientTest.scenario(Cocktails.MODID, t -> {
            t.add("preparar", 2500, () -> {
                t.cmd("gamemode creative @a");
                t.cmd("difficulty peaceful");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("gamerule doDaylightCycle false");
                t.cmd("gamerule doWeatherCycle false");
                t.cmd("gamerule doMobSpawning false");
                t.cmd("kill @e[type=!player]");
                // en 1.21.1 los comandos de los mods aparecen en el mundo de un jugador hasta recargar los datos
                t.cmd("reload");
            });
            t.add("comandos", 2500, () -> {
                t.cmd(Cocktails.MODID);
                t.cmd(Cocktails.MODID + " bar 0 -60 0");
                t.cmd(Cocktails.MODID + " galeria -6 -60 12");
                t.cmd(Cocktails.MODID + " revisar");
            });
            t.add("hud", 500, () -> t.hud(false));
            // ---------------------------------------------------------------- el mundo
            t.photo("vinedo", 2000, () -> t.lookFrom(-0.5, OY + 0.2, -1.6, -1.5, OY + 0.5, -5));
            t.photo("vinedo_lado", 1500, () -> t.lookFrom(-7.5, OY + 1.5, -1.5, -2, OY + 0.5, -4));
            t.photo("huerto", 1500, () -> t.lookFrom(7.5, OY + 0.6, -1.4, 7.5, OY, -5));
            t.photo("procesos", 1500, () -> t.lookFrom(3.5, OY + 0.4, -1.8, 3.5, OY + 0.4, 0.5));
            t.photo("barra", 1500, () -> t.lookFrom(1.5, OY + 0.5, 10.5, 1.5, OY + 1, 4));
            t.photo("barra_cerca", 1500, () -> t.lookFrom(0.5, OY + 0.2, 6.6, 0.5, OY + 1.1, 4.5));
            t.photo("estacion", 1500, () -> t.lookFrom(0.5, OY + 0.3, 5.9, 0.5, OY + 1.0, 4.5));
            t.photo("estante", 1500, () -> t.lookFrom(-0.5, OY + 0.6, 5.8, -0.5, OY + 1.4, 3.3));
            t.photo("galeria_1", 1800, () -> t.lookFrom(-3.5, OY + 0.4, 14.6, -3.5, OY + 0.9, 12.5));
            t.photo("galeria_2", 1200, () -> t.lookFrom(2.5, OY + 0.4, 14.6, 2.5, OY + 0.9, 12.5));
            t.photo("galeria_3", 1200, () -> t.lookFrom(8.5, OY + 0.4, 14.6, 8.5, OY + 0.9, 12.5));
            t.photo("galeria_4", 1200, () -> t.lookFrom(14.5, OY + 0.4, 14.6, 14.5, OY + 0.9, 12.5));
            t.photo("galeria_5", 1200, () -> t.lookFrom(20.5, OY + 0.4, 14.6, 20.5, OY + 0.9, 12.5));
            // ---------------------------------------------------------------- minijuegos (se juegan solos)
            t.add("lugar", 800, () -> {
                t.lookFrom(0.5, OY, 7.5, 0.5, OY + 1, 4.5);
                t.hud(true);
            });
            t.photo("vendimia", 2600, () -> Minijuego.abrir(new BarraPunto().intentos(3).zonas(0.22F, 0.06F).demo(true)
                    .<BarraPunto>tema(MinijuegosCliente.TEMA).<BarraPunto>icono(ModRegistry.stack("uva_roja"))
                    .<BarraPunto>nombre(Component.translatable("axelis_cocktails.juego.vendimia"))
                    .alTerminar(r -> termino[0] = r.estrellas() >= 4)));
            t.waitFor("vendimia termina", 15000, () -> termino[0]);
            t.photo("pisar", 3200, () -> Minijuego.abrir(new Ritmo().bpm(96).golpes(10).demo(true).<Ritmo>tema(MinijuegosCliente.TEMA)
                    .<Ritmo>icono(ModRegistry.stack("uva_blanca")).<Ritmo>nombre(Component.translatable("axelis_cocktails.juego.pisar"))
                    .alTerminar(r -> termino[1] = r.estrellas() >= 4)));
            t.waitFor("pisar termina", 15000, () -> termino[1]);
            t.photo("destilar", 4200, () -> Minijuego.abrir(new Aguja().duracion(8).cortes(3F, 6F)
                    .etiquetas(Component.translatable("axelis_cocktails.juego.frio").getString(),
                            Component.translatable("axelis_cocktails.juego.hirviendo").getString()).<Aguja>demo(true)
                    .<Aguja>tema(MinijuegosCliente.TEMA).<Aguja>icono(ModRegistry.stack("alambique"))
                    .<Aguja>nombre(Component.translatable("axelis_cocktails.juego.destilar")).alTerminar(r -> termino[2] = r.estrellas() >= 3)));
            t.waitFor("destilar termina", 15000, () -> termino[2]);
            // ---------------------------------------------------------------- el show de flair
            t.add("botella", 800, () -> {
                t.cmd("item replace entity @p weapon.mainhand with " + Cocktails.MODID + ":botella_ron_anejo");
                t.lookFrom(2.5, OY, 8.5, 2.5, OY + 1, 5);
            });
            t.add("flair", 10, () -> {
                FlairCliente.demo = true;
                FlairCliente.empezar();
            });
            t.photo("flair_1", 2300, () -> {
            });
            t.photo("flair_2", 500, () -> {
            });
            t.photo("flair_3", 900, () -> {
            });
            t.photo("flair_4", 1400, () -> {
            });
            t.photo("flair_5", 1800, () -> {
            });
            t.waitFor("flair termina", 20000, () -> !Minijuego.abierto() && !CamaraCine.activa());
            // ---------------------------------------------------------------- poses del jugador (vistas con la cámara de cine)
            t.add("camara", 900, () -> {
                t.cmd("item replace entity @p weapon.mainhand with " + Cocktails.MODID + ":mojito");
                var p = Minecraft.getInstance().player;
                Vec3 frente = p.position().add(p.getLookAngle().multiply(2.6, 0, 2.6)).add(0, 1.3, 0);
                CamaraCine.fija(frente, p.position().add(0, 1.1, 0), 12F);
            });
            t.photo("pose_brindis", 900, () -> PosesJugadorCliente.tocar(yo(), FlairCliente.ANIM, "brindis", 1F));
            t.photo("pose_servir", 1100, () -> PosesJugadorCliente.tocar(yo(), FlairCliente.ANIM, "servir", 1F));
            t.photo("pose_agitar", 250, () -> PosesJugadorCliente.tocar(yo(), FlairCliente.ANIM, "agitar", 1F));
            t.add("soltar", 900, CamaraCine::cortar);
            // ---------------------------------------------------------------- sentarse
            t.add("sentar", 1200, () -> t.cmd("execute as @p at @s run " + Cocktails.MODID + " sentar -2 -60 6"));
            t.add("camara2", 600, () -> CamaraCine.fija(new Vec3(-4.6, OY + 1.4, 6.5), new Vec3(-1.5, OY + 0.8, 6.5), 6F));
            t.photo("sentado", 900, () -> {
            });
            t.add("pararse", 800, () -> {
                CamaraCine.cortar();
                t.cmd("execute as @p run ride @s dismount");
            });
            // ---------------------------------------------------------------- borrachera
            t.add("sin_hud", 300, () -> t.hud(false));
            t.photo("borracho_40", 3500, () -> {
                t.lookFrom(1.5, OY + 0.5, 10.5, 1.5, OY + 1, 4);
                t.cmd(Cocktails.MODID + " borracho 50 @p");
            });
            t.photo("borracho_75", 3500, () -> t.cmd(Cocktails.MODID + " borracho 80 @p"));
            t.add("mareo", 200, () -> t.check(MareoCliente.nivel() > 0.5F, "el mareo llegó al cliente"));
            t.add("sobrio", 1500, () -> {
                t.cmd(Cocktails.MODID + " borracho 0 @p");
                MareoCliente.poner(0);
            });
            // ---------------------------------------------------------------- recetario
            t.add("hud2", 200, () -> t.hud(true));
            t.photo("recetario_cocteles", 1500, () -> {
                RecetarioScreen r = new RecetarioScreen();
                Screens.open(r);
                r.pestana(0, "mojito");
            });
            t.photo("recetario_coctel_2", 800, () -> {
                if (Screens.current() instanceof RecetarioScreen r) {
                    r.pestana(0, "coctel_axelis");
                }
            });
            t.photo("recetario_licores", 1000, () -> {
                if (Screens.current() instanceof RecetarioScreen r) {
                    r.pestana(1, null);
                }
            });
            t.photo("recetario_cultivos", 1000, () -> {
                if (Screens.current() instanceof RecetarioScreen r) {
                    r.pestana(2, null);
                }
            });
            t.photo("recetario_guia", 1000, () -> {
                if (Screens.current() instanceof RecetarioScreen r) {
                    r.pestana(3, null);
                }
            });
            t.add("cerrar", 500, Screens::close);
        });
    }
}
