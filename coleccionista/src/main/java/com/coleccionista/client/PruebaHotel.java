package com.coleccionista.client;

import com.axeliscore.test.ClientTest;
import com.coleccionista.evento.Complejo;
import com.coleccionista.hotel.Botones;
import com.coleccionista.hotel.JuegoHotel;
import com.coleccionista.hotel.Monitor;
import com.coleccionista.hotel.PuertaHotel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/**
 * La prueba con fotos del hotel (cliente-core.yml con mod=coleccionista y escenario=coleccionista_hotel): el pasillo de los 40 ascensores,
 * el ascensor de una persona por dentro, la bajada, la llegada (con la tubería colgada enfrente), las tres clases de puerta (la de
 * la que dice MUERTE, la salida y una normal), el Botones con su carrito, las ratas, las pistas, la trampa que vuela la cabeza (a un bot,
 * visto de lado; y a mí, con la cinemática en tercera persona), la caída por el tobogán, la sala de espera con los monitores y el despertar
 * en la sala de los equipos. Además, fotos de muchos lugares del hotel (llegadas y cuartos de varios pisos) para revisar que nada esté roto.
 * <p>
 * El mapa se construye con el origen en (0, -60, 30). El cliente y el servidor están en el mismo juego: las posiciones se leen de las marcas.
 */
public final class PruebaHotel {
    private static final double G = -60;

    private PruebaHotel() {
    }

    private static MinecraftServer srv() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    private static BlockPos m(String marca) {
        return Complejo.pos(srv(), marca);
    }

    private static String yo() {
        return Minecraft.getInstance().player.getGameProfile().getName();
    }

    /** Mirar una puerta de servicio desde el pasillo (de frente, un poco de lado y a la altura de los ojos). */
    /** Seis segundos de cuadros por segundo (uno por segundo) y cuántos pedazos y entidades se dibujan; al registro. */
    private static void medir(ClientTest.Script t, String nombre) {
        int[] suma = {0, 0, Integer.MAX_VALUE};
        t.add("rendimiento " + nombre, 2500, () -> {
            suma[0] = 0;
            suma[1] = 0;
            suma[2] = Integer.MAX_VALUE;
        });
        for (int i = 0; i < 6; i++) {
            t.add("rendimiento " + nombre + " " + i, 1000, () -> {
                int f = Minecraft.getInstance().getFps();
                suma[0] += f;
                suma[1]++;
                suma[2] = Math.min(suma[2], f);
            });
        }
        t.add("rendimiento " + nombre + " fin", 100, () -> {
            var lr = Minecraft.getInstance().levelRenderer;
            com.coleccionista.Coleccionista.LOGGER.info("COLECCIONISTA_RENDIMIENTO hotel {} fps={} minimo={} | {} | {}", nombre,
                    suma[0] / Math.max(1, suma[1]), suma[2], lr.getChunkStatistics(), lr.getEntityStatistics());
        });
    }

    private static void mirarPuerta(ClientTest.Script t, int k, double lado, double lejos) {
        BlockPos p = m("hotel.serv." + k);
        if (p == null) {
            return;
        }
        double r = Math.toRadians(Complejo.yaw("hotel.serv." + k));
        double fx = Math.sin(r), fz = -Math.cos(r);           // hacia el pasillo
        double lx = Math.cos(r), lz = Math.sin(r);            // de lado
        double cx = p.getX() + 0.5, cz = p.getZ() + 0.5;
        t.lookFrom(cx + fx * lejos + lx * lado, p.getY() - 0.2, cz + fz * lejos + lz * lado, cx, p.getY() + 0.7, cz);
    }

    /**
     * Un cuarto del piso {@code piso}: el número {@code cual} de los que hay (en orden). {@code adentro}: la cámara entra por la puerta y
     * mira hacia el fondo del cuarto; si no, mira la placa del número desde el pasillo.
     */
    private static void cuarto(ClientTest.Script t, int piso, int cual, boolean adentro) {
        var z = Complejo.zonas().stream().filter(q -> q.id().equals("hotel")).findFirst().orElse(null);
        if (z == null) {
            return;
        }
        java.util.List<String> ks = new java.util.ArrayList<>();
        for (String k : z.plano().marcas.keySet()) {
            if (k.startsWith("hotel.cuarto." + piso + ".")) {
                ks.add(k);
            }
        }
        if (ks.isEmpty()) {
            return;
        }
        java.util.Collections.sort(ks);
        String k = ks.get(Math.floorMod(cual * 7, ks.size()));
        BlockPos p = m(k);
        if (p == null) {
            return;
        }
        double r = Math.toRadians(Complejo.yaw(k));
        // hacia el pasillo (al revés del cuarto)
        double fx = -Math.sin(r), fz = Math.cos(r);
        double cx = p.getX() + 0.5, cz = p.getZ() + 0.5;
        com.coleccionista.Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_HOTEL cuarto {}", k);
        if (adentro) {
            // la puerta está una casilla atrás de la marca; la cámara, dos casillas adentro del cuarto, mirando al fondo
            t.lookFrom(cx - fx * 3, p.getY() + 0.6, cz - fz * 3, cx - fx * 8, p.getY() + 0.2, cz - fz * 8);
        } else {
            t.lookFrom(cx + fx * 2.2, p.getY(), cz + fz * 2.2, cx - fx * 0.5, p.getY() + 2.4, cz - fz * 0.5);
        }
    }

    static void escenario(ClientTest.Script t) {
        t.add("hotel: construir", 3000, () -> {
            t.hud(false);
            t.cmd("evento reiniciar confirmar");
            t.cmd("kill @e[type=!player]");
            t.cmd("time set 18000");
            t.cmd("gamemode creative @a");
            t.cmd("execute positioned 0 -60 30 run evento construir");
            t.lookFrom(85, -40, 20, 85, -60, 47);
        });
        t.waitFor("hotel: construido", 600000, () -> srv() != null && Complejo.construido(srv(), "hotel")
                && Complejo.construido(srv(), "hotel_espera") && !Complejo.construyendo());
        // el patio de las celdas con su segundo piso (40 celdas): la galería del norte con su escalera, y caminando por la galería
        t.photo("h00a_celdas_galeria", 3500, () -> t.lookFrom(44, -57, 55, 40, -55, 37));
        t.photo("h00b_celdas_pasillo", 2500, () -> t.lookFrom(12, -55, 38.5, 30, -54.4, 38.5));
        t.add("celdas: segundo piso", 100, () -> {
            var bp = Complejo.pos(srv(), "celda.21.puerta");
            t.check(com.coleccionista.mapa.AlaCeldas.CELDAS == 40 && bp != null
                    && srv().overworld().getBlockState(bp).getBlock().getDescriptionId().contains("puerta_celda"),
                    "hay 40 celdas y la 21 (arriba de la 1) tiene su puerta: " + bp);
        });
        t.add("hotel: piezas", 2500, () -> {
            t.cmd("forceload add 290 -110 400 -40");
            t.cmd("forceload add 50 20 120 75");
            t.cmd("forceload add 295 -180 365 -125");
            t.cmd("evento inscribir @a");
            t.cmd("execute positioned 100 -60 48 run evento bots 4");
            t.cmd("evento hotel usar true");
            t.cmd("evento hotel tiempos 600 30 200");
            t.cmd("gamemode adventure @a");
        });
        // el pasillo de los 40 ascensores (uno por persona, 20 de cada lado) con la pantalla al fondo
        t.photo("h01_pasillo", 1500, () -> {
            BlockPos e = m("sala.entrada"), f = m("sala.pantalla");
            if (e != null && f != null) {
                t.lookFrom(e.getX() + 0.5, e.getY(), e.getZ() + 0.5, f.getX(), f.getY(), f.getZ() + 0.5);
            }
        });
        t.photo("h02_pasillo_puertas", 1200, () -> {
            BlockPos a = m("cab.hotel_s5.origen");
            if (a != null) {
                t.lookFrom(a.getX() + 3.5, a.getY(), a.getZ() + 6.5, a.getX() + 0.5, a.getY() + 1.6, a.getZ() + 1.5);
            }
        });
        t.add("hotel: pasillo", 100, () -> {
            int n = 0;
            for (int k = 1; k <= com.coleccionista.mapa.SalaGrande.INDIVIDUALES; k++) {
                n += m("cab.hotel_s" + k + ".origen") != null ? 1 : 0;
            }
            t.check(n == 40, "hay 40 ascensores de una persona en el pasillo: " + n);
            t.check(Complejo.construido(srv(), "equipos"), "está la sala de los equipos");
        });
        // empieza: el Coleccionista habla (se salta) y se abren los ascensores; yo me meto al 1
        t.add("hotel: empezar", 1500, () -> {
            t.cmd("evento hotel empezar");
        });
        t.add("hotel: preparado", 100, () -> {
            t.check(JuegoHotel.fase() == JuegoHotel.Fase.HABLANDO, "el Coleccionista presenta el hotel: " + JuegoHotel.fase());
            t.check(!JuegoHotel.salida().isEmpty(), "ya hay salida: " + JuegoHotel.salida());
            t.check(InscripcionesCliente.delHotel() > 10, "llegaron las pistas del hotel: " + InscripcionesCliente.delHotel());
        });
        t.add("hotel: ascensores", 1500, () -> t.cmd("evento hotel ascensores"));
        t.photo("h03_dentro_ascensor", 3500, () -> {
            // el ascensor 1 (lado norte del pasillo): desde adentro, mirando hacia su puerta (al sur)
            BlockPos o = m("cab.hotel_s1.origen");
            if (o != null) {
                t.lookFrom(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 3);
            }
        });
        t.add("hotel: bajar", 1000, () -> t.cmd("evento hotel bajar"));
        // bajando: el letrero del elevador cuenta los pisos (en la barra de abajo; esta foto va con interfaz)
        t.photo("h04_bajando", 4500, () -> t.hud(true));
        t.add("sin interfaz (2)", 100, () -> t.hud(false));
        t.waitFor("hotel: llegamos", 30000, () -> JuegoHotel.fase() == JuegoHotel.Fase.JUEGO);
        t.photo("h05_llegada", 2500, () -> {
        });
        t.add("hotel: juego", 100, () -> {
            t.check(Minecraft.getInstance().player.getY() > -61 && Minecraft.getInstance().player.getX() > 290, "llegué al hotel");
            int puertas = 0;
            for (var e : srv().overworld().getAllEntities()) {
                if (e instanceof PuertaHotel) {
                    puertas++;
                }
            }
            t.check(puertas == 40, "hay 40 puertas de servicio: " + puertas);
        });
        // los sustos (30-nov-2026): uno a la fuerza, y el Botones apagando las luces a su alrededor
        t.add("hotel: un susto", 600, () -> t.cmd("evento hotel susto"));
        t.add("hotel: sustos", 100, () -> t.check(com.coleccionista.hotel.Sustos.hechos > 0, "hubo un susto: " + com.coleccionista.hotel.Sustos.hechos));
        t.waitFor("hotel: el Botones apaga luces", 15000, () -> com.coleccionista.hotel.Sustos.apagadas() > 0);
        // el elevador exprés (30-nov-2026): la cabina del piso 1 por dentro (los botones) y un viaje al 10
        t.photo("h37_expres", 1500, () -> {
            t.cmd("gamemode spectator @a");
            BlockPos c = m("hotel.expres.1");
            if (c != null) {
                t.lookFrom(c.getX() + 0.5, c.getY(), c.getZ() + 2.4, c.getX() + 0.5, c.getY() + 1.2, c.getZ() - 1.5);
            }
        });
        t.add("hotel: exprés al 10", 300, () -> {
            BlockPos c = m("hotel.expres.1");
            if (c != null) {
                t.lookFrom(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, c.getX() + 0.5, c.getY() + 1, c.getZ() + 4);
            }
        });
        t.add("hotel: pedir exprés", 5000, () -> t.cmd("evento hotel expres 1 10"));
        t.add("hotel: llegué al 10", 100, () -> {
            BlockPos d = m("hotel.expres.10");
            double y = Minecraft.getInstance().player.getY();
            t.check(d != null && Math.abs(y - d.getY()) < 1.5 && com.coleccionista.hotel.Expres.hechos > 0,
                    "el exprés me llevó al piso 10: y=" + y + " esperado=" + (d == null ? "?" : d.getY()));
        });
        t.photo("h38_expres_llegada", 1500, () -> {
            BlockPos d = m("hotel.expres.10");
            if (d != null) {
                t.lookFrom(d.getX() + 0.5, d.getY(), d.getZ() + 6.5, d.getX() + 0.5, d.getY() + 1.2, d.getZ() + 2);
            }
        });
        // las trampas nuevas (30-nov-2026): el techo que se viene abajo y la tubería que revienta (se pisa la orilla del tramo y se mira)
        t.photo("h39_techo_grieta", 1500, () -> {
            BlockPos a = m("hotel.techo.0"), b = m("hotel.techo.0.b");
            if (a != null && b != null) {
                double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
                boolean largoX = b.getX() - a.getX() == 3;
                t.lookFrom(largoX ? a.getX() - 2.5 : cx, a.getY(), largoX ? cz : a.getZ() - 2.5, cx, a.getY() + 3.5, cz);
            }
        });
        t.add("hotel: pisar el techo", 2200, () -> {
            t.cmd("gamemode adventure @a");
            BlockPos a = m("hotel.techo.0"), b = m("hotel.techo.0.b");
            if (a != null && b != null) {
                double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
                boolean largoX = b.getX() - a.getX() == 3;
                t.lookFrom(largoX ? a.getX() + 0.5 : cx, a.getY(), largoX ? cz : a.getZ() + 0.5, cx, a.getY() + 0.5, cz);
            }
        });
        t.photo("h40_techo_caido", 300, () -> {
            BlockPos a = m("hotel.techo.0"), b = m("hotel.techo.0.b");
            if (a != null && b != null) {
                double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
                boolean largoX = b.getX() - a.getX() == 3;
                t.cmd("gamemode spectator @a");
                t.lookFrom(largoX ? a.getX() - 2.5 : cx, a.getY() + 0.5, largoX ? cz : a.getZ() - 2.5, cx, a.getY() + 2.5, cz);
            }
        });
        t.add("hotel: vapor", 600, () -> {
            t.cmd("gamemode adventure @a");
            BlockPos a = m("hotel.vapor.0"), b = m("hotel.vapor.0.b");
            if (a != null && b != null) {
                double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
                boolean largoX = b.getX() - a.getX() == 3;
                t.lookFrom(largoX ? a.getX() + 0.5 : cx, a.getY(), largoX ? cz : a.getZ() + 0.5, cx, a.getY() + 1, cz);
            }
        });
        t.photo("h41_vapor", 400, () -> {
            BlockPos a = m("hotel.vapor.0"), b = m("hotel.vapor.0.b");
            if (a != null && b != null) {
                double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
                boolean largoX = b.getX() - a.getX() == 3;
                t.cmd("gamemode spectator @a");
                t.lookFrom(largoX ? a.getX() - 3.5 : cx, a.getY(), largoX ? cz : a.getZ() - 3.5, cx, a.getY() + 1, cz);
            }
        });
        t.add("hotel: trampas nuevas", 3000, () -> t.check(com.coleccionista.hotel.Trampas.hechos >= 1,
                "se disparó el techo (y el vapor va): " + com.coleccionista.hotel.Trampas.hechos));
        t.add("hotel: trampas nuevas 2", 100, () -> t.check(com.coleccionista.hotel.Trampas.hechos >= 2,
                "se dispararon las dos trampas nuevas: " + com.coleccionista.hotel.Trampas.hechos));
        // rendimiento (30-nov-2026, Axelis: bajan los FPS en el hotel): cuadros por segundo en la llegada del piso 1 con el parpadeo normal y
        // sin parpadeo (en la nube se dibuja sin tarjeta de video: los números sirven para comparar, no son los de una computadora de verdad)
        medir(t, "normal");
        t.add("hotel: sin parpadeo", 100, () -> t.cmd("evento hotel malas 0"));
        medir(t, "sin_parpadeo");
        t.add("hotel: parpadeo de vuelta", 100, () -> t.cmd("evento hotel malas 30"));
        // la tubería colgada enfrente de la llegada, con lo pintado arriba
        t.photo("h05b_tuberia", 1500, () -> {
            BlockPos p = m("hotel.tubo.0");
            if (p != null) {
                double r = Math.toRadians(Complejo.yaw("hotel.tubo.0"));
                double fx = -Math.sin(r), fz = Math.cos(r);
                // (la tubería está a la altura del pecho: los pies, un bloque más abajo)
                t.lookFrom(p.getX() + 0.5 + fx * 2.4, p.getY() - 0.9, p.getZ() + 0.5 + fz * 2.4, p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5);
            }
        });
        // las tres clases de puerta
        t.photo("h06_puerta_trampa", 1500, () -> {
            t.cmd("gamemode spectator @a");
            mirarPuerta(t, JuegoHotel.puertaDe(true), 0.6, 1.6);
        });
        // la placa de arriba de la puerta con trampa: "SERVICIO / MUERTE" en blanco, igual que las demás (29-nov-2026)
        t.photo("h06b_placa_muerte", 1500, () -> {
            String k = "hotel.serv." + JuegoHotel.puertaDe(true) + ".placa";
            BlockPos p = m(k);
            if (p != null) {
                double r = Math.toRadians(Complejo.yaw(k)), fx = -Math.sin(r), fz = Math.cos(r);
                t.lookFrom(p.getX() + 0.5 + fx * 1.8, p.getY() - 2, p.getZ() + 0.5 + fz * 1.8, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            }
        });
        t.photo("h07_puerta_salida", 1500, () -> mirarPuerta(t, JuegoHotel.puertaDe(false), -0.5, 1.8));
        t.photo("h08_puerta_normal", 1500, () -> {
            int k = 0;
            while (k == JuegoHotel.puertaDe(false) || JuegoHotel.trampas().contains(com.coleccionista.mapa.Hotel.codigo(k))) {
                k++;
            }
            mirarPuerta(t, k, 0.8, 2.6);
        });
        // la placa con el número de un cuarto (uno del piso 3, de frente)
        t.photo("h08b_placa_cuarto", 1500, () -> cuarto(t, 3, 0, false));
        // el Botones con su carrito (uno de exhibición en el pasillo del oeste del piso 1, quieto) y una rata
        t.photo("h09_botones", 2500, () -> {
            BlockPos o = Complejo.origen(srv(), "hotel");
            if (o != null) {
                double x = o.getX() + 9.5, y = o.getY() + 1, z = o.getZ() + 16.5;
                t.cmd(String.format(java.util.Locale.ROOT, "summon coleccionista:botones %.1f %.1f %.1f {Rotation:[0f,0f]}", x, y, z));
                t.cmd(String.format(java.util.Locale.ROOT, "summon coleccionista:rata %.1f %.1f %.1f {NoAI:1b,Rotation:[200f,0f]}", x - 1, y, z + 3));
                t.lookFrom(x, y, z + 7, x, y + 1.8, z);
            }
        });
        t.photo("h10_botones_cerca", 1500, () -> {
            BlockPos o = Complejo.origen(srv(), "hotel");
            if (o != null) {
                t.lookFrom(o.getX() + 10.5, o.getY() + 1.7, o.getZ() + 19.5, o.getX() + 9.5, o.getY() + 2.4, o.getZ() + 16.5);
            }
        });
        t.add("hotel: botones de verdad", 100, () -> {
            int b = 0;
            for (var e : srv().overworld().getAllEntities()) {
                if (e instanceof Botones x && x.base != null) {
                    b++;
                }
            }
            // (2-dic) más uno que cuida el piso de la salida
            int esperados = JuegoHotel.cuantosBotones + (JuegoHotel.hayGuardia() ? 1 : 0);
            t.check(b == esperados, "hay " + esperados + " Botones rondando: " + b);
        });
        // una pista en la pared
        t.photo("h11_pista", 1500, () -> {
            var l = InscripcionesCliente.hotel();
            if (!l.isEmpty()) {
                var i = l.get(0);
                double r = Math.toRadians(i.ang());
                var p = i.pos();
                var ojo = i.plano() == com.coleccionista.evento.Pistas.PISO ? p.add(0, 1.3, 0.6) : p.add(Math.sin(r) * 1.3, 0, Math.cos(r) * 1.3);
                t.lookFrom(ojo.x, ojo.y - 1.62, ojo.z, p.x, p.y, p.z);
                com.coleccionista.Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_HOTEL pista '{}'", i.texto());
            }
        });
        // el tubo en el piso y en la mano
        t.photo("h12_tubo", 1500, () -> {
            BlockPos p = m("hotel.tubo.5");
            if (p != null) {
                double r = Math.toRadians(Complejo.yaw("hotel.tubo.5"));
                t.lookFrom(p.getX() + 0.5 - Math.sin(r) * 1.6, p.getY() - 0.9, p.getZ() + 0.5 + Math.cos(r) * 1.6, p.getX() + 0.5, p.getY() + 0.4,
                        p.getZ() + 0.5);
            }
        });
        t.photo("h13_tubo_mano", 1500, () -> {
            t.hud(true);
            t.cmd("gamemode adventure @a");
            t.cmd("give @a coleccionista:tubo_suelto");
        });
        t.add("sin interfaz", 200, () -> t.hud(false));
        // la trampa: un bot abre una puerta con trampa y yo lo veo de lado
        t.add("hotel: mirar la trampa", 1200, () -> {
            t.cmd("gamemode spectator @a");
            int k = JuegoHotel.puertaDe(true);
            mirarPuerta(t, k, 2.6, 1.0);
        });
        t.photo("h14_disparo", 900, () -> t.cmd("evento hotel abrir trampa Bot_02"));
        t.photo("h15_sin_cabeza", 1800, () -> {
        });
        t.add("hotel: monitor sin señal", 100, () -> {
            boolean perdida = false;
            for (var e : srv().overworld().getAllEntities()) {
                perdida |= e instanceof Monitor mo && Monitor.PERDIDA.equals(mo.linea());
            }
            t.check(perdida, "el monitor del que cayó dice señal perdida");
        });
        // el charco que sale del cuello (crece unos segundos), visto desde arriba: el cuerpo cae de espaldas, así que el charco queda
        // detrás de hacia donde mira; la cámara va encima del cuerpo, a media altura del pasillo (lejos de paredes y lámparas)
        t.photo("h15b_charco", 4500, () -> {
            t.cmd("tp Bot_02 0 -50 30");
            for (var e : srv().overworld().getAllEntities()) {
                if (e instanceof com.coleccionista.evento.Cadaver c && c.sinCabeza()) {
                    double r = Math.toRadians(c.getYRot()), dx = Math.sin(r), dz = -Math.cos(r);
                    t.lookFrom(c.getX() + dx * 0.3, c.getY() + 0.95, c.getZ() + dz * 0.3, c.getX() + dx * 1.9, c.getY(), c.getZ() + dz * 1.9);
                    break;
                }
            }
        });
        t.add("hotel: eliminado", 100, () -> {
            boolean hay = false;
            for (var e : srv().overworld().getAllEntities()) {
                hay |= e instanceof com.coleccionista.evento.Cadaver c && c.sinCabeza();
            }
            t.check(hay, "quedó el cuerpo sin cabeza");
            t.check(EventoCliente.vivos() == 4, "quedan 4 vivos (yo y 3 bots): " + EventoCliente.vivos());
        });
        t.photo("h16_trampa_adentro", 1200, () -> {
            // el fantasma del bot eliminado se queda en la puerta y taparía la foto
            t.cmd("tp Bot_02 0 -50 30");
            mirarPuerta(t, JuegoHotel.puertaDe(true), 0.3, 2.4);
        });
        // ahora yo abro otra puerta con trampa: la cámara sale de mi cuerpo y lo veo de lado (la puerta, la escopeta que se levanta, el
        // disparo y la caída); luego me revive el organizador para seguir con la prueba
        t.add("hotel: yo abro una trampa", 300, () -> {
            t.cmd("gamemode adventure @a");
            t.cmd("evento hotel abrir trampa " + yo());
        });
        t.photo("h16b_mi_trampa_abre", 350, () -> {
        });
        t.add("hotel: cinemática", 100, () -> t.check(Cine.activo(), "la cámara de la cinemática del disparo está puesta"));
        t.photo("h16c_mi_trampa_pum", 450, () -> {
        });
        t.photo("h16d_mi_trampa_cae", 1400, () -> {
        });
        t.photo("h16e_mi_trampa_final", 1500, () -> {
        });
        t.waitFor("hotel: se acabó la cinemática", 8000, () -> !Cine.activo());
        t.add("hotel: me reviven", 1500, () -> {
            t.cmd("evento revivir " + yo());
            t.cmd("gamemode adventure @a");
        });
        // la salida: abro y caigo por el tobogán
        t.add("hotel: abrir salida", 2200, () -> {
            t.cmd("gamemode adventure @a");
            t.cmd("evento hotel abrir salida " + yo());
        });
        t.photo("h17_salida_abierta", 400, () -> {
        });
        t.photo("h18_tobogan", 1300, () -> t.cmd("evento hotel salir " + yo()));
        t.photo("h19_colchon", 3500, () -> {
        });
        t.add("hotel: salí", 100, () -> t.check(JuegoHotel.salieron() == 1, "salí del hotel: " + JuegoHotel.salieron()));
        // el pizarrón del orden de salida (la cruz del que cayó y yo con mi tiempo)
        t.photo("h20b_pizarron", 1500, () -> {
            BlockPos p = m("hotel.espera.tablero");
            if (p != null) {
                t.lookFrom(p.getX() + 5.5, p.getY() - 2, p.getZ() + 0.5, p.getX(), p.getY() + 1.8, p.getZ() + 0.5);
            }
        });
        t.add("hotel: pizarrón", 100, () -> {
            long n = InscripcionesCliente.hotel().stream().filter(i -> i.texto().startsWith("1. ") || i.texto().startsWith("✗")).count();
            t.check(n >= 2, "el pizarrón tiene la cruz y mi renglón: " + n);
        });
        // la sala de espera y los monitores
        t.photo("h20_sala_espera", 1500, () -> t.lookFrom(386.5, G, -75.5, 386.5, G + 2.5, -87));
        t.photo("h21_monitores", 1500, () -> t.lookFrom(386.5, G, -84, 388, G + 2.2, -87));
        t.add("hotel: monitores", 100, () -> {
            int n = 0;
            for (var e : srv().overworld().getAllEntities()) {
                if (e instanceof Monitor) {
                    n++;
                }
            }
            t.check(n == com.coleccionista.mapa.Hotel.MONITORES, "hay 12 monitores: " + n);
        });
        t.photo("h22_tercera", 1200, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        t.add("primera persona", 300, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        // se acaba: los que siguen adentro se quedan; los demás regresan dormidos a la sala
        // el último minuto: se va la luz alrededor de los que siguen adentro
        t.add("hotel: último minuto", 1800, () -> t.cmd("evento reloj 61"));
        t.add("hotel: apagón", 100, () -> t.check(JuegoHotel.apagadas() > 0, "se apagaron lámparas: " + JuegoHotel.apagadas()));
        t.add("hotel: salen bots", 800, () -> t.cmd("evento hotel salir Bot_03"));
        t.photo("h23_fin", 3000, () -> t.cmd("evento hotel terminar"));
        t.waitFor("hotel: regreso", 60000, () -> JuegoHotel.fase() == JuegoHotel.Fase.NADA);
        // despiertan en la sala de los equipos (no en el pasillo de los ascensores)
        t.photo("h24_sala_equipos", 4000, () -> {
        });
        t.photo("h24b_sala_equipos_vista", 1500, () -> {
            BlockPos e = m("equipos.entrada"), c = m("equipos.pantalla");
            if (e != null && c != null) {
                t.lookFrom(e.getX() + 0.5, e.getY() + 1.5, e.getZ() + 0.5, c.getX(), c.getY() - 2, c.getZ() + 0.5);
            }
        });
        t.add("hotel: en la sala de los equipos", 100, () -> {
            BlockPos o = Complejo.origen(srv(), "equipos");
            var yo = Minecraft.getInstance().player;
            t.check(o != null && yo.getX() > o.getX() && yo.getX() < o.getX() + 58 && yo.getZ() > o.getZ() - 6 && yo.getZ() < o.getZ() + 40,
                    "desperté en la sala de los equipos: " + yo.blockPosition() + " (sala en " + o + ")");
        });
        t.add("hotel: equipos", 100, () -> {
            t.check(com.coleccionista.evento.Capitulo1.fase() == com.coleccionista.evento.Capitulo1.Fase.HABLANDO
                    || com.coleccionista.evento.Capitulo1.fase() == com.coleccionista.evento.Capitulo1.Fase.FORMAR,
                    "después del hotel se forman los equipos: " + com.coleccionista.evento.Capitulo1.fase());
            t.check(EventoCliente.vivos() == 2, "quedamos 2 (yo y Bot_03): " + EventoCliente.vivos());
        });
        // por todo el hotel: llegadas y cuartos de muchos pisos (para ver que nada esté roto: pisos, muebles, puertas, escaleras)
        t.add("hotel: recorrido", 300, () -> t.cmd("gamemode spectator @a"));
        for (int k : new int[] {0, 7, 13, 19, 26, 33, 39}) {
            t.photo("h30_llegada_" + k, 1300, () -> {
                // lo que ve quien sale del ascensor: el pasillo y, enfrente, la tubería con lo pintado
                BlockPos c = m("hotel.cab." + k);
                if (c != null) {
                    double r = Math.toRadians(Complejo.yaw("hotel.cab." + k)), fx = -Math.sin(r), fz = Math.cos(r);
                    t.lookFrom(c.getX() + 0.5 + fx * 1.3, c.getY(), c.getZ() + 0.5 + fz * 1.3, c.getX() + 0.5 + fx * 4, c.getY() + 1.6,
                            c.getZ() + 0.5 + fz * 4);
                }
            });
        }
        int i = 0;
        for (int piso : new int[] {1, 2, 4, 5, 6, 8, 9, 10, 12, 14, 17, 20}) {
            int cual = i++;
            t.photo("h31_cuarto_p" + piso, 1300, () -> cuarto(t, piso, cual, true));
        }
        // el cubo de escalera A: en los pisos nones se entra por el pasillo del norte y sube; en los pares llega y sale a la cruz (al sur)
        for (int piso : new int[] {2, 3, 9, 16}) {
            t.photo("h32_escalera_p" + piso, 1300, () -> {
                BlockPos o = Complejo.origen(srv(), "hotel");
                if (o != null) {
                    int y0 = com.coleccionista.mapa.HotelPisos.y0(piso);
                    // desde el descanso de adentro del cubo: en los nones mirando hacia arriba de la escalera; en los pares, hacia abajo
                    if (piso % 2 == 1) {
                        t.lookFrom(o.getX() + 12.5, o.getY() + y0 + 1, o.getZ() + 12.6, o.getX() + 13, o.getY() + y0 + 4.5, o.getZ() + 19.5);
                    } else {
                        t.lookFrom(o.getX() + 12.5, o.getY() + y0 + 1, o.getZ() + 21.4, o.getX() + 13, o.getY() + y0 - 2, o.getZ() + 14);
                    }
                }
            });
        }
        // las escaleras de esta partida: de cada piso, una abierta y tres con tablas (29-nov-2026)
        t.add("hotel: escaleras clausuradas", 100, () -> {
            int tapadas = 0, abiertas = 0;
            for (int f = 1; f < com.coleccionista.mapa.Hotel.PISOS; f++) {
                for (int c = 0; c < com.coleccionista.mapa.HotelPisos.ESCALERAS.length; c++) {
                    BlockPos a = m(com.coleccionista.mapa.HotelPisos.marcaEscalera(f, c, 'a'));
                    if (a != null && srv().overworld().getBlockState(a).isAir()) {
                        abiertas++;
                    } else if (a != null) {
                        tapadas++;
                    }
                }
            }
            t.check(abiertas == com.coleccionista.mapa.Hotel.PISOS - 1 && tapadas == abiertas * 3,
                    "una escalera abierta por piso y tres tapadas: abiertas=" + abiertas + " tapadas=" + tapadas);
        });
        for (int piso : new int[] {1, 6}) {
            t.photo("h33_clausurada_p" + piso, 1300, () -> {
                // una de las tapadas, desde el pasillo
                int abierta = JuegoHotel.escaleraAbierta(piso);
                int c = (abierta + 1) % com.coleccionista.mapa.HotelPisos.ESCALERAS.length;
                BlockPos a = m(com.coleccionista.mapa.HotelPisos.marcaEscalera(piso, c, 'a'));
                if (a != null) {
                    int s = piso % 2 == 1 ? -1 : 1;
                    t.lookFrom(a.getX() + 1, a.getY(), a.getZ() + s * 3.2, a.getX() + 1, a.getY() + 1.6, a.getZ());
                }
            });
        }
        // los pisos distintos: el nivel 0 (13), el almacén (17), los quemados sin paredes (5 y 18), un derrumbe (7) y un elevador roto (3)
        // (desde un pasillo de siempre hacia el salón de en medio: {x, z, a dónde mira x, z})
        int[][] vistas = {{13, 32, 24, 20, 14}, {17, 32, 9, 22, 18}, {5, 32, 24, 42, 16}, {18, 32, 24, 20, 32}, {13, 9, 9, 20, 20}, {17, 55, 39, 44, 30}};
        for (int[] v : vistas) {
            t.photo("h34_planta_p" + v[0] + "_" + v[1] + "_" + v[2], 1300, () -> {
                BlockPos o = Complejo.origen(srv(), "hotel");
                if (o != null) {
                    int y0 = com.coleccionista.mapa.HotelPisos.y0(v[0]);
                    t.lookFrom(o.getX() + v[1] + 0.5, o.getY() + y0 + 1, o.getZ() + v[2] + 0.5, o.getX() + v[3] + 0.5, o.getY() + y0 + 2,
                            o.getZ() + v[4] + 0.5);
                }
            });
        }
        // la puerta de servicio del almacén con su placa (ahí el salón borraba las placas)
        t.photo("h34b_placa_almacen", 1300, () -> {
            BlockPos p = m("hotel.serv.32.placa");
            if (p != null) {
                double r = Math.toRadians(Complejo.yaw("hotel.serv.32.placa")), fx = -Math.sin(r), fz = Math.cos(r);
                t.lookFrom(p.getX() + 0.5 + fx * 2.5, p.getY() - 2, p.getZ() + 0.5 + fz * 2.5, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5);
            }
        });
        t.photo("h35_derrumbe_p7", 1300, () -> {
            BlockPos o = Complejo.origen(srv(), "hotel");
            if (o != null) {
                int y0 = com.coleccionista.mapa.HotelPisos.y0(7);
                t.lookFrom(o.getX() + 14.5, o.getY() + y0 + 1, o.getZ() + 9.5, o.getX() + 21, o.getY() + y0 + 2, o.getZ() + 9.5);
            }
        });
        t.photo("h36_elevador_roto", 1300, () -> {
            BlockPos e = m("hotel.roto.3");
            if (e != null) {
                double r = Math.toRadians(Complejo.yaw("hotel.roto.3")), fx = -Math.sin(r), fz = Math.cos(r);
                t.lookFrom(e.getX() + 0.5 + fx * 2.5, e.getY(), e.getZ() + 0.5 + fz * 2.5, e.getX() + 0.5 - fx * 2, e.getY() + 1, e.getZ() + 0.5 - fz * 2);
            }
        });
        t.add("hotel: limpiar", 1000, () -> {
            t.cmd("evento capitulo1 parar");
            t.cmd("evento hotel limpiar");
            t.cmd("gamemode creative @a");
        });
    }
}
