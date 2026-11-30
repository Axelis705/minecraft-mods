package com.coleccionista.evento;

import com.axeliscore.data.Actions;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.coleccionista.Coleccionista;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.UUID;

/**
 * Lo que piden los botones del panel del organizador. Todo se revisa aquí: solo operadores u organizadores pueden usarlo (si un jugador
 * cualquiera mandara el mensaje, no pasa nada).
 */
public final class Panel {
    public static final String ACCION = Coleccionista.MODID + ":panel";

    private Panel() {
    }

    public static void init() {
        Actions.on(ACCION, Panel::recibir);
    }

    private static void recibir(ServerPlayer p, CompoundTag d) {
        if (!Tomas.puede(p)) {
            return;
        }
        MinecraftServer s = Plat.server(p);
        Evento ev = Evento.get(s);
        String op = Nbt.s(d, "op");
        Pieza x = d.hasUUID("id") ? ev.pieza(d.getUUID("id")) : null;
        Coleccionista.LOGGER.info("COLECCIONISTA_PANEL {} {}", op, x == null ? "-" : x.nombre);
        switch (op) {
            case "eliminar" -> {
                if (x != null) {
                    ev.eliminar(s, x, Nbt.s(d, "motivo"));
                }
            }
            case "revivir" -> {
                if (x != null) {
                    ev.revivir(s, x);
                }
            }
            case "quitar" -> {
                if (x != null) {
                    ev.quitar(s, x);
                }
            }
            case "ir" -> {
                if (x != null) {
                    Entity e = Evento.entidad(s, x);
                    if (e != null && e.level() instanceof ServerLevel l) {
                        p.teleportTo(l, e.getX(), e.getY() + 1.5, e.getZ(), p.getYRot(), p.getXRot());
                        Coleccionista.LOGGER.info("COLECCIONISTA_IR {} -> {}", p.getGameProfile().getName(), x.nombre);
                    } else {
                        Plat.msg(p, Component.translatable(Coleccionista.MODID + ".panel.ir_no", x.nombre), true);
                    }
                }
            }
            // ---- herramientas para probar (29-nov-2026): no son para el evento en vivo, que va solo
            case "revivir_todos" -> {
                int n = 0;
                for (Pieza q : new ArrayList<>(ev.piezas())) {
                    if (!q.vivo()) {
                        ev.revivir(s, q);
                        n++;
                    }
                }
                Plat.msg(p, Component.translatable(Coleccionista.MODID + ".panel.h_revividos", n), true);
            }
            case "curar_todos" -> {
                for (Pieza q : ev.vivos()) {
                    if (Evento.entidad(s, q) instanceof net.minecraft.world.entity.LivingEntity le) {
                        le.setHealth(le.getMaxHealth());
                        if (le instanceof ServerPlayer sp) {
                            sp.getFoodData().setFoodLevel(20);
                            sp.getFoodData().setSaturation(10F);
                        }
                    }
                }
            }
            case "traer_todos" -> {
                int n = 0;
                for (Pieza q : ev.vivos()) {
                    Entity e = Evento.entidad(s, q);
                    if (e == null || e == p) {
                        continue;
                    }
                    double a = n++ * 2.4, r = 1.5 + n * 0.25;
                    double tx = p.getX() + Math.cos(a) * r, tz = p.getZ() + Math.sin(a) * r;
                    e.stopRiding();
                    e.fallDistance = 0;
                    if (e instanceof ServerPlayer sp) {
                        sp.teleportTo(p.serverLevel(), tx, p.getY(), tz, sp.getYRot(), 0F);
                    } else {
                        e.moveTo(tx, p.getY(), tz, e.getYRot(), 0F);
                    }
                }
            }
            case "sin_indicador" -> {
                boolean quitar = Objetivo.SIN.isEmpty();
                Objetivo.SIN.clear();
                if (quitar) {
                    for (ServerPlayer o : s.getPlayerList().getPlayers()) {
                        Objetivo.SIN.add(o.getUUID());
                    }
                }
                Plat.msg(p, Component.translatable(Coleccionista.MODID + (quitar ? ".panel.h_sin_ind" : ".panel.h_con_ind")), true);
            }
            case "eco" -> {
                // (30-nov-2026) la prueba de voz: oírse como lo oyen los demás
                boolean si = com.coleccionista.voz.Voz.eco(s, p.getUUID());
                Plat.msg(p, Component.translatable(Coleccionista.MODID + (si ? ".voz.eco_si" : ".voz.eco_no"), p.getGameProfile().getName()), true);
            }
            case "decidir" -> {
                // (30-nov-2026) la ventana de "¿que caiga otro?" del organizador
                if (!Decision.responder(s, d.getBoolean("otro"), p.getGameProfile().getName())) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".decision.nada"), true);
                }
            }
            case "hotel_salen" -> {
                // (30-nov-2026) todos los que siguen en el hotel salen por el tobogán, vivos: el juego termina solo y se sigue al capítulo
                // de los equipos sin que nadie caiga (antes, al traerlos a mano, el final del hotel los eliminaba)
                int n = com.coleccionista.hotel.JuegoHotel.todosSalen(s);
                Plat.msg(p, Component.translatable(Coleccionista.MODID + ".panel.h_salieron", n), true);
            }
            case "mi_modo" -> {
                int m = Nbt.i(d, "n");
                p.setGameMode(m == 0 ? net.minecraft.world.level.GameType.CREATIVE : m == 1 ? net.minecraft.world.level.GameType.SPECTATOR
                        : net.minecraft.world.level.GameType.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.getFoodData().setFoodLevel(20);
            }
            case "ir_a" -> {
                String marca = Nbt.s(d, "marca");
                if (marca.startsWith("hotel.cab.")) {
                    marca = "hotel.cab." + Math.max(0, Math.min(com.coleccionista.mapa.Hotel.PISOS - 1, Nbt.i(d, "n") - 1)) * 2;
                }
                BlockPos b = Complejo.pos(s, marca);
                if (b == null) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".panel.h_no_zona"), true);
                } else {
                    float yaw = Complejo.yaw(marca);
                    double r0 = Math.toRadians(yaw);
                    // (un paso hacia adelante: de una cabina de llegada, ya afuera en el pasillo)
                    double adelante = marca.startsWith("hotel.cab.") ? 2 : 0;
                    p.stopRiding();
                    p.fallDistance = 0;
                    p.teleportTo(s.overworld(), b.getX() + 0.5 - Math.sin(r0) * adelante, b.getY(), b.getZ() + 0.5 + Math.cos(r0) * adelante, yaw, 0F);
                    Coleccionista.LOGGER.info("COLECCIONISTA_IR_A {} {}", p.getGameProfile().getName(), marca);
                }
            }
            case "inscribir_todos" -> {
                for (ServerPlayer o : s.getPlayerList().getPlayers()) {
                    if (!ev.esOrganizador(o.getUUID()) && ev.pieza(o) == null && o != p) {
                        ev.inscribir(s, o.getUUID(), o.getGameProfile().getName(), false);
                    }
                }
            }
            case "yo_pieza" -> {
                // deja de organizar y entra como pieza (si la sala de espera está abierta, va a su celda como cualquiera)
                ev.organizador(s, p.getUUID(), false);
                Pieza yo = ev.pieza(p);
                if (yo == null) {
                    yo = ev.inscribir(s, p.getUUID(), p.getGameProfile().getName(), false);
                }
                if (yo.vivo() && ev.sala) {
                    Celdas.asignar(s, ev, yo);
                    p.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
                    Celdas.llevar(s, yo, true);
                } else if (yo.vivo() && p.isSpectator()) {
                    p.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
                }
                ev.disfraz(s, p.getUUID(), false);
                ev.cambio(s);
                Coleccionista.LOGGER.info("COLECCIONISTA_YO_PIEZA {}", p.getGameProfile().getName());
            }
            case "yo_organizador" -> {
                Pieza yo = ev.pieza(p);
                if (yo != null) {
                    ev.quitar(s, yo);
                }
                ev.organizador(s, p.getUUID(), true);
            }
            case "parejas" -> {
                if (ev.vivos().size() >= 2) {
                    ev.equiposAlAzar(s, 2);
                }
            }
            case "equipos" -> {
                if (ev.vivos().size() >= 2) {
                    ev.equiposAlAzar(s, Math.max(2, Math.min(10, Nbt.i(d, "n"))));
                }
            }
            case "sin_equipos" -> ev.sinEquipos(s);
            case "reloj" -> ev.reloj(s, Math.max(0, Math.min(36000, Nbt.i(d, "n"))));
            case "reloj_mas" -> ev.reloj(s, Math.max(0, Math.min(36000, Math.max(0, ev.resta(s)) + Nbt.i(d, "n"))));
            case "pausa" -> {
                if (!ev.pausar(s)) {
                    ev.reanudar(s);
                }
            }
            case "prueba" -> ev.prueba(s, Nbt.s(d, "nombre"));
            case "reiniciar" -> ev.reiniciar(s);
            case "disfraz" -> {
                boolean si = !ev.disfraz.contains(p.getUUID());
                ev.disfraz(s, p.getUUID(), si);
                p.setGameMode(si ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SPECTATOR);
            }
            case "altavoz" -> {
                boolean si = !com.coleccionista.voz.Voz.altavoz(p.getUUID());
                com.coleccionista.voz.Voz.altavoz(p.getUUID(), si);
                Plat.msg(p, Component.translatable(Coleccionista.MODID + (!com.coleccionista.voz.VozPuente.disponible ? ".voz.no_instalado"
                        : si ? ".voz.altavoz_si" : ".voz.altavoz_no")), true);
            }
            case "chat" -> Chat.cerrar(s, !Chat.cerrado(s));
            case "sala" -> {
                if (Complejo.construido(s)) {
                    Despertar.esperar(s);
                }
            }
            case "despertar" -> Despertar.despertar(s);
            case "salida" -> {
                if (!Celdas.hablarSalida(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".cmd.salida_espera"), true);
                }
            }
            case "porton" -> {
                Celdas.porton(s, true);
                Capitulo1.alAbrirPorton(s);
            }
            case "hotel_empezar" -> {
                Component no = com.coleccionista.hotel.JuegoHotel.empezar(s);
                Plat.msg(p, no != null ? no : Component.translatable(Coleccionista.MODID + ".hotel.org.salida",
                        com.coleccionista.hotel.JuegoHotel.salida(), com.coleccionista.hotel.JuegoHotel.trampas()), no != null);
            }
            case "hotel_salida" -> Plat.msg(p, com.coleccionista.hotel.JuegoHotel.salida().isEmpty()
                    ? Component.translatable(Coleccionista.MODID + ".hotel.org.nada")
                    : Component.translatable(Coleccionista.MODID + ".hotel.org.salida", com.coleccionista.hotel.JuegoHotel.salida(),
                    com.coleccionista.hotel.JuegoHotel.trampas()), false);
            case "hotel_bajar" -> com.coleccionista.hotel.JuegoHotel.bajar(s);
            case "hotel_ultimo" -> {
                com.coleccionista.hotel.JuegoHotel.ultimoCae = !com.coleccionista.hotel.JuegoHotel.ultimoCae;
                Plat.msg(p, Component.translatable(Coleccionista.MODID + ".hotel.org.ultimo_"
                        + (com.coleccionista.hotel.JuegoHotel.ultimoCae ? "si" : "no")), false);
            }
            case "hotel_terminar" -> {
                if (!com.coleccionista.hotel.JuegoHotel.fin(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".hotel.cmd.no"), true);
                }
            }
            case "hotel_usar" -> {
                com.coleccionista.hotel.JuegoHotel.usar = !com.coleccionista.hotel.JuegoHotel.usar;
                Plat.msg(p, Component.translatable(Coleccionista.MODID + ".hotel.org.usar_"
                        + (com.coleccionista.hotel.JuegoHotel.usar ? "si" : "no")), false);
            }
            case "cap1_equipos" -> {
                Component no = Capitulo1.equipos(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "cap1_bajar" -> {
                if (!Capitulo1.bajar(s, true)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".cap1.no_bajan"), true);
                }
            }
            case "sen_saltar" -> {
                if (!com.coleccionista.prueba.Sentidos.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".sen.no"), true);
                }
            }
            case "sen_terminar" -> {
                if (!com.coleccionista.prueba.Sentidos.terminarYa(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".sen.no"), true);
                }
            }
            case "sen_limpiar" -> {
                com.coleccionista.prueba.Sentidos.reiniciar(s);
                Capitulo1.reiniciar(s);
            }
            case "man_llegar" -> {
                Component no = com.coleccionista.prueba.Mascota.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "man_soy" -> {
                com.coleccionista.prueba.Mascota.elegir(p.getUUID());
                Plat.msg(p, Component.translatable(Coleccionista.MODID + ".cmd.cazador", p.getGameProfile().getName()), true);
            }
            case "man_saltar" -> {
                if (!com.coleccionista.prueba.Mascota.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".man.no"), true);
                }
            }
            case "man_soltar" -> {
                if (!com.coleccionista.prueba.Mascota.soltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".man.no"), true);
                }
            }
            case "man_terminar" -> {
                if (!com.coleccionista.prueba.Mascota.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".man.no"), true);
                }
            }
            case "man_limpiar" -> com.coleccionista.prueba.Mascota.reiniciar(s);
            case "caja_llamar", "caja_llegar" -> {
                Component no = "caja_llamar".equals(op) ? com.coleccionista.prueba.Caja.llamar(s) : com.coleccionista.prueba.Caja.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "caja_saltar" -> {
                if (!com.coleccionista.prueba.Caja.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".caja.cmd.no"), true);
                }
            }
            case "caja_bien", "caja_bala" -> {
                if (!com.coleccionista.prueba.Caja.decidir(s, "caja_bala".equals(op))) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".caja.cmd.nadie"), true);
                }
            }
            case "caja_auto" -> {
                com.coleccionista.prueba.Caja.auto = !com.coleccionista.prueba.Caja.auto;
                Plat.msg(p, Component.literal("auto=" + com.coleccionista.prueba.Caja.auto), true);
            }
            case "caja_terminar" -> {
                if (!com.coleccionista.prueba.Caja.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".caja.cmd.no"), true);
                }
            }
            case "caja_limpiar" -> com.coleccionista.prueba.Caja.reiniciar(s);
            case "sor_llamar", "sor_llegar" -> {
                Component no = "sor_llamar".equals(op) ? com.coleccionista.prueba.Sorpresa.llamar(s) : com.coleccionista.prueba.Sorpresa.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "sor_saltar" -> {
                if (!com.coleccionista.prueba.Sorpresa.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".sor.cmd.no"), true);
                }
            }
            case "sor_terminar" -> {
                if (!com.coleccionista.prueba.Sorpresa.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".sor.cmd.no"), true);
                }
            }
            case "sor_limpiar" -> com.coleccionista.prueba.Sorpresa.reiniciar(s);
            case "te_llamar", "te_llegar" -> {
                Component no = "te_llamar".equals(op) ? com.coleccionista.prueba.Te.llamar(s) : com.coleccionista.prueba.Te.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "te_saltar" -> {
                if (!com.coleccionista.prueba.Te.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".te.cmd.no"), true);
                }
            }
            case "te_terminar" -> {
                if (!com.coleccionista.prueba.Te.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".te.cmd.no"), true);
                }
            }
            case "te_limpiar" -> com.coleccionista.prueba.Te.reiniciar(s);
            case "piano_llamar", "piano_llegar" -> {
                Component no = "piano_llamar".equals(op) ? com.coleccionista.prueba.Piano.llamar(s) : com.coleccionista.prueba.Piano.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "piano_saltar" -> {
                if (!com.coleccionista.prueba.Piano.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".piano.cmd.no"), true);
                }
            }
            case "piano_terminar" -> {
                if (!com.coleccionista.prueba.Piano.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".piano.cmd.no"), true);
                }
            }
            case "piano_limpiar" -> com.coleccionista.prueba.Piano.reiniciar(s);
            case "v21_llamar", "v21_llegar" -> {
                Component no = "v21_llamar".equals(op) ? com.coleccionista.prueba.Veintiuno.llamar(s) : com.coleccionista.prueba.Veintiuno.llegar(s);
                if (no != null) {
                    Plat.msg(p, no, true);
                }
            }
            case "v21_saltar" -> {
                if (!com.coleccionista.prueba.Veintiuno.saltar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".v21.cmd.no"), true);
                }
            }
            case "v21_terminar" -> {
                if (!com.coleccionista.prueba.Veintiuno.terminar(s)) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".v21.cmd.no"), true);
                }
            }
            case "v21_limpiar" -> com.coleccionista.prueba.Veintiuno.reiniciar(s);
            case "pocos" -> {
                ev.pocos = d.getBoolean("si");
                ev.cambio(s);
                Coleccionista.LOGGER.info("COLECCIONISTA_POCOS {}", ev.pocos);
            }
            case "auto_inscripcion" -> {
                ev.autoInscribir = d.getBoolean("si");
                ev.cambio(s);
            }
            case "discurso" -> Despertar.discurso(s);
            case "llevar" -> {
                Component no = Montacargas.viajar(s, Nbt.s(d, "zona"));
                if (no != null) {
                    Plat.msg(p, no, false);
                }
            }
            case "abrir_celdas" -> Celdas.puertas(s, 0, true);
            // ---- Encadenados
            case "enc_preparar" -> {
                Component e = com.coleccionista.prueba.Encadenados.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "enc_empezar" -> com.coleccionista.prueba.Encadenados.empezar(s, true);
            case "enc_ya" -> com.coleccionista.prueba.Encadenados.empezar(s, false);
            case "enc_soltar" -> com.coleccionista.prueba.Encadenados.soltarTodos(s);
            case "enc_cerrar" -> com.coleccionista.prueba.Encadenados.cerrar(s, false);
            case "enc_terminar" -> com.coleccionista.prueba.Encadenados.terminar(s);
            // ---- Compartir o robar
            case "com_preparar" -> {
                Component e = com.coleccionista.prueba.Compartir.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "com_empezar" -> com.coleccionista.prueba.Compartir.empezar(s, true);
            case "com_ya" -> com.coleccionista.prueba.Compartir.empezar(s, false);
            case "com_elegir" -> com.coleccionista.prueba.Compartir.elegirYa(s);
            case "com_revelar" -> com.coleccionista.prueba.Compartir.revelarYa(s);
            case "com_terminar" -> com.coleccionista.prueba.Compartir.terminar(s);
            // ---- Las puertas
            case "pue_preparar" -> {
                Component e = com.coleccionista.prueba.LasPuertas.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "pue_discurso" -> com.coleccionista.prueba.LasPuertas.discurso(s);
            case "pue_ronda" -> com.coleccionista.prueba.LasPuertas.ronda(s);
            case "pue_cerrar" -> com.coleccionista.prueba.LasPuertas.cerrar(s);
            case "pue_terminar" -> com.coleccionista.prueba.LasPuertas.terminar(s);
            // ---- Las copas (la final)
            case "cop_preparar" -> {
                Component e = com.coleccionista.prueba.LasCopas.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "cop_empezar" -> com.coleccionista.prueba.LasCopas.empezar(s, true);
            case "cop_ya" -> com.coleccionista.prueba.LasCopas.empezar(s, false);
            case "cop_beber" -> com.coleccionista.prueba.LasCopas.beberYa(s);
            case "cop_terminar" -> com.coleccionista.prueba.LasCopas.terminar(s);
            // ---- El sacrificio
            case "sac_preparar" -> {
                Component e = com.coleccionista.prueba.Sacrificio.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "sac_empezar" -> com.coleccionista.prueba.Sacrificio.empezar(s, true);
            case "sac_ya" -> com.coleccionista.prueba.Sacrificio.empezar(s, false);
            case "sac_votar" -> com.coleccionista.prueba.Sacrificio.votarYa(s);
            case "sac_terminar" -> com.coleccionista.prueba.Sacrificio.terminar(s);
            // ---- El traidor
            case "tra_preparar" -> {
                Component e = com.coleccionista.prueba.Traidor.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "tra_empezar" -> com.coleccionista.prueba.Traidor.empezar(s, true);
            case "tra_ya" -> com.coleccionista.prueba.Traidor.empezar(s, false);
            case "tra_cortar" -> com.coleccionista.prueba.Traidor.cortar(s);
            case "tra_terminar" -> com.coleccionista.prueba.Traidor.terminar(s);
            // ---- Encadenados de tres (extra)
            case "tres_preparar" -> {
                Component e = com.coleccionista.prueba.TresSentidos.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "tres_empezar" -> com.coleccionista.prueba.TresSentidos.empezar(s, true);
            case "tres_ya" -> com.coleccionista.prueba.TresSentidos.empezar(s, false);
            case "tres_arrancar" -> com.coleccionista.prueba.TresSentidos.alAcabarReloj(s);
            case "tres_terminar" -> com.coleccionista.prueba.TresSentidos.terminar(s);
            // ---- A ciegas
            case "cie_preparar" -> {
                Component e = com.coleccionista.prueba.ACiegas.preparar(s);
                if (e != null) {
                    Plat.msg(p, e, true);
                }
            }
            case "cie_empezar" -> com.coleccionista.prueba.ACiegas.empezar(s, true);
            case "cie_ya" -> com.coleccionista.prueba.ACiegas.empezar(s, false);
            case "cie_cortar" -> com.coleccionista.prueba.ACiegas.fin(s, true);
            case "cie_terminar" -> com.coleccionista.prueba.ACiegas.terminar(s);
            case "toma_guardar" -> {
                if (!Tomas.guardar(p, Nbt.s(d, "nombre"))) {
                    Plat.msg(p, Component.translatable(Coleccionista.MODID + ".panel.tomas_llenas", Tomas.MAX), true);
                }
            }
            case "toma_borrar" -> Tomas.borrar(s, Nbt.i(d, "n"));
            case "toma_mover" -> Tomas.mover(s, Nbt.i(d, "n"), Nbt.i(d, "d"));
            default -> Coleccionista.LOGGER.warn("panel: acción desconocida {}", op);
        }
    }

    /** Para pruebas: arma el mensaje igual que el panel. */
    public static CompoundTag pedido(String op, UUID id) {
        CompoundTag t = new CompoundTag();
        t.putString("op", op);
        if (id != null) {
            t.putUUID("id", id);
        }
        return t;
    }
}
