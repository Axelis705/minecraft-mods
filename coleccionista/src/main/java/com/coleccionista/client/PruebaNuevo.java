package com.coleccionista.client;

import com.axeliscore.test.ClientTest;
import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Evento;
import com.coleccionista.evento.Pieza;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * (6-dic) La prueba con fotos de lo nuevo (cliente-core.yml con mod=coleccionista y escenario=coleccionista_nuevo), sin construir el mapa:
 * <ul>
 * <li>Solo caminar: una pieza viva con la tecla de correr apretada (y el guion corriendo) no corre ni va más rápido que caminando; con
 * {@code /evento correr si} sí corre (así se sabe que la prueba de verdad aprieta la tecla).</li>
 * <li>Configurar sin la tecla "Correr".</li>
 * <li>"Jugar" va al servidor del evento si no hay archivo.</li>
 * <li>Fantasma: la tarjeta del HUD dice la tecla J; la lista para ir con alguien (sin mí, vivos primero); un clic en la lista me lleva
 * detrás de ese bot.</li>
 * </ul>
 */
public final class PruebaNuevo {
    private static final double G = -60;

    private PruebaNuevo() {
    }

    private static MinecraftServer srv() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    private static String yo() {
        return Minecraft.getInstance().player.getGameProfile().getName();
    }

    /** Dónde estaba y cuándo, para medir qué tan rápido va. */
    private static final double[] MEDIDA = new double[4];
    private static boolean corrio;

    private static void teclas(boolean adelante, boolean correr) {
        var o = Minecraft.getInstance().options;
        o.keyUp.setDown(adelante);
        o.keySprint.setDown(correr);
    }

    /** Camina hacia +x con las teclas (y la de correr apretada) durante 2.5 s; mide la velocidad del último 1.5 s. */
    private static void tramo(ClientTest.Script t, String nombre, boolean permitido) {
        t.add(nombre + ": lugar", 1200, () -> {
            t.cmd("tp " + yo() + " 0.5 " + G + " 0.5 -90 0");
            corrio = false;
        });
        t.add(nombre + ": arranca", 1000, () -> teclas(true, true));
        t.add(nombre + ": medir", 1500, () -> {
            var p = Minecraft.getInstance().player;
            MEDIDA[0] = p.getX();
            MEDIDA[1] = p.getZ();
            MEDIDA[2] = System.nanoTime() / 1e9;
            corrio = p.isSprinting();
        });
        t.photo(nombre.replace(' ', '_') + "_de_lado", 10, () -> {
        });
        t.add(nombre + ": fin", 100, () -> {
            var p = Minecraft.getInstance().player;
            corrio |= p.isSprinting();
            double dt = System.nanoTime() / 1e9 - MEDIDA[2];
            double v = Math.hypot(p.getX() - MEDIDA[0], p.getZ() - MEDIDA[1]) / Math.max(0.1, dt);
            teclas(false, false);
            Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_NUEVO {} velocidad={} corriendo={}", nombre, String.format("%.2f", v), corrio);
            if (permitido) {
                t.check(corrio && v > 5.0, "con /evento correr si, sí corre (la prueba aprieta de verdad la tecla): " + String.format("%.2f", v)
                        + " b/s, corriendo=" + corrio);
            } else {
                // (9-dic) correr poquito: más que caminar (4.3) y menos que correr normal (5.6)
                t.check(v > 4.55 && v < 5.3, "una pieza viva corre poquito (entre caminar y correr): " + String.format("%.2f", v)
                        + " b/s, corriendo=" + corrio);
            }
        });
    }

    static void escenario(ClientTest.Script t) {
        t.add("nuevo: preparar", 3000, () -> {
            t.hud(false);
            t.cmd("evento reiniciar confirmar");
            t.cmd("kill @e[type=!player]");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("difficulty peaceful");
            t.cmd("fill -10 -60 -12 60 -56 12 minecraft:air");
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:saturation 999999 1 true");
            t.cmd("tp @a 0.5 -60 0.5 -90 0");
        });
        // ------------------------------------------------------------------ "Jugar" y Configurar
        t.add("nuevo: jugar va al servidor del evento", 100, () -> {
            boolean archivo = java.nio.file.Files.exists(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                    .resolve("coleccionista-inicio.properties"));
            t.check(com.coleccionista.client.inicio.Inicio.SERVIDOR_EVENTO.equals("Elcoleccionista.exaroton.me:39266"),
                    "el servidor del evento está puesto de fábrica: " + com.coleccionista.client.inicio.Inicio.SERVIDOR_EVENTO);
            Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_NUEVO jugar servidor={} archivo={}", com.coleccionista.client.inicio.Inicio.servidor,
                    archivo);
        });
        // ------------------------------------------------------------------ inscribirme y 3 bots delante
        t.add("nuevo: inscribir", 2500, () -> {
            t.cmd("evento inscribir @a");
            t.cmd("execute positioned 14 -60 6 run evento bots 3");
        });
        t.waitFor("nuevo: soy pieza viva", 15000, () -> EventoCliente.activo() && EventoCliente.vivo(EventoCliente.yo())
                && EventoCliente.piezas().size() >= 4);
        t.add("nuevo: correr está apagado", 100, () -> {
            t.check(!Evento.get(srv()).correr && !EventoCliente.correr(), "por defecto las piezas no corren");
            t.check(SoloCaminar.aplica(), "a mí (pieza viva) me aplica correr poquito");
        });
        t.photo("n01_configurar_sin_correr", 1500, () -> Minecraft.getInstance().setScreen(new com.coleccionista.client.inicio.ConfigurarScreen(null)));
        t.add("nuevo: cerrar configurar", 600, () -> Minecraft.getInstance().setScreen(null));
        // ------------------------------------------------------------------ solo caminar
        tramo(t, "n02 solo caminar", false);
        t.add("nuevo: permitir correr", 1500, () -> t.cmd("evento correr si"));
        t.add("nuevo: correr permitido", 100, () -> t.check(EventoCliente.correr() && !SoloCaminar.aplica(),
                "con /evento correr si ya no aplica correr poquito"));
        tramo(t, "n03 correr permitido", true);
        t.add("nuevo: quitar correr", 1500, () -> t.cmd("evento correr no"));
        // con el guion del Core (corre con su "tecla" de correr): tampoco
        t.add("n04 guion corre: lugar", 1200, () -> {
            t.cmd("tp " + yo() + " 0.5 " + G + " -4.5 -90 0");
            corrio = false;
        });
        t.add("n04 guion corre: va", 1200, () -> com.axeliscore.video.client.Protagonista.get().correr(new Vec3(30.5, G, -4.5)));
        t.add("n04 guion corre: medir", 1500, () -> {
            var p = Minecraft.getInstance().player;
            MEDIDA[0] = p.getX();
            MEDIDA[1] = p.getZ();
            MEDIDA[2] = System.nanoTime() / 1e9;
            corrio = p.isSprinting();
        });
        t.add("n04 guion corre: fin", 100, () -> {
            var p = Minecraft.getInstance().player;
            corrio |= p.isSprinting();
            double v = Math.hypot(p.getX() - MEDIDA[0], p.getZ() - MEDIDA[1]) / Math.max(0.1, System.nanoTime() / 1e9 - MEDIDA[2]);
            com.axeliscore.video.client.Protagonista.soltar();
            Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_NUEVO guion velocidad={} corriendo={}", String.format("%.2f", v), corrio);
            t.check(v < 5.3, "aunque el guion quiera correr, la pieza corre poquito: " + String.format("%.2f", v) + " b/s");
        });
        // ------------------------------------------------------------------ fantasma: ir con alguien
        t.add("nuevo: eliminarme", 1000, () -> {
            t.cmd("tp " + yo() + " 8.5 " + G + " 0.5 -90 0");
            t.cmd("evento eliminar " + yo() + " prueba");
        });
        t.waitFor("nuevo: soy fantasma", 30000, () -> {
            var p = Minecraft.getInstance().player;
            return p != null && EventoCliente.esFantasma(p.getUUID()) && p.isSpectator();
        });
        t.add("nuevo: cerrar pantallas", 2500, () -> {
            if (Minecraft.getInstance().screen != null) {
                Minecraft.getInstance().setScreen(null);
            }
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        // la escena de "te agregaron a la colección" tapa el HUD unos 7 segundos: la foto va cuando ya se ve la tarjeta de fantasma
        t.waitFor("nuevo: terminó la escena de mi eliminación", 15000, () -> !EscenaAviso.pantallaCompleta());
        t.photo("n05_fantasma_hud", 2000, () -> {
            t.hud(true);
            t.lookFrom(8.5, G, 0.5, 20, G + 1, 6);
        });
        t.add("nuevo: tarjeta del fantasma", 100, () -> t.check(Atajos.teclaIr().equalsIgnoreCase("J"),
                "la tecla para ir con alguien es la J: " + Atajos.teclaIr()));
        t.add("nuevo: sin interfaz", 100, () -> t.hud(false));
        t.photo("n06_lista_ir", 1500, () -> Atajos.irFantasma());
        String[] destino = {null};
        t.add("nuevo: la lista", 100, () -> {
            if (!(Minecraft.getInstance().screen instanceof FantasmaIrScreen s)) {
                t.check(false, "se abrió la lista para ir con alguien: " + Minecraft.getInstance().screen);
                return;
            }
            var me = Minecraft.getInstance().player.getUUID();
            boolean sinMi = s.lista().stream().noneMatch(p -> p.getUUID("id").equals(me));
            t.check(sinMi && s.lista().size() >= 3, "la lista tiene a los bots y no a mí: " + s.lista().size());
            t.check(EventoCliente.vivo(s.lista().get(0)), "primero van los vivos");
            // clic en la segunda casilla
            CompoundTag p = s.lista().get(Math.min(1, s.lista().size() - 1));
            destino[0] = p.getUUID("id").toString();
            int[] r = s.casilla(s.lista().indexOf(p));
            s.mouseClicked(r[0] + r[2] / 2.0, r[1] + r[3] / 2.0, 0);
        });
        t.add("nuevo: llegar", 2500, () -> {
        });
        t.add("nuevo: estoy con el bot", 100, () -> {
            var p = Minecraft.getInstance().player;
            Pieza pz = destino[0] == null ? null : Evento.get(srv()).pieza(java.util.UUID.fromString(destino[0]));
            Entity e = pz == null ? null : Evento.entidad(srv(), pz);
            double d = e == null ? 999 : p.position().distanceTo(e.position());
            Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBA_NUEVO fantasma con {} distancia={}", pz == null ? "?" : pz.nombre,
                    String.format("%.2f", d));
            t.check(Minecraft.getInstance().screen == null, "la lista se cerró al elegir");
            t.check(d < 3.5, "el fantasma quedó junto a la pieza que eligió: " + String.format("%.2f", d));
        });
        t.photo("n07_fantasma_junto_al_bot", 1500, () -> {
        });
        t.add("nuevo: fin", 500, () -> {
            teclas(false, false);
            t.hud(true);
            t.cmd("evento reiniciar confirmar");
        });
    }
}
