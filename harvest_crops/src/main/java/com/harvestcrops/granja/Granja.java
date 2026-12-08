package com.harvestcrops.granja;

import com.axeliscore.plat.Nbt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Una granja: la zona de unos cultivos (nace sola al sembrar y crece con ellos). Cuenta sus cultivos y a la gente que está adentro,
 * lleva el contador hasta la siguiente oleada y la ronda de la temporada. Se guarda con el mundo ({@link Granjas}).
 */
public final class Granja {
    /** Cómo está la granja. */
    public enum Estado {
        /** Puesta, sin temporada (no llegan cuervos). */
        QUIETA,
        /** Contando hasta la siguiente oleada. */
        CALMA,
        /** Llegaron los enemigos. */
        OLEADA,
        /** Unos segundos para ver cómo salió la oleada. */
        RESUMEN
    }

    public UUID id = UUID.randomUUID();
    public UUID dueno;
    public String duenoNombre = "";
    /** El mundo (texto de su ResourceKey) y dónde está la campana. */
    public String dim = "";
    public BlockPos pos = BlockPos.ZERO;
    public int radio = 16;
    /**
     * Hacia dónde mira la campana (0 sur, 1 oeste, 2 norte, 3 este; -1 = zona alrededor de la campana, las granjas viejas). La zona queda
     * enfrente: la campana va a la orilla del campo.
     */
    public int dir = -1;
    /** Los de esta granja (el dueño y los que han usado la campana): les corre el contador y les llegan los avisos donde estén. */
    public final Set<UUID> miembros = new HashSet<>();
    /** Minutos entre oleadas que eligió la granja (0 = lo de la configuración). Y si la pausaron (entonces no empieza sola). */
    /** (No se guarda) La oleada está en pausa porque los de la granja se desconectaron. */
    public transient boolean espera;
    /** (No se guarda) La primera calma de la historia con Odelín es corta. */
    public transient boolean primeraVez;
    public int calmaMin;
    public boolean pausada;
    /** (No se guarda) Los chunks que la granja tiene cargados para que la oleada pase aunque nadie esté cerca. */
    public final List<Long> forzados = new ArrayList<>();
    public Estado estado = Estado.QUIETA;
    /** (No se guarda) Cuántas cuentas seguidas lleva sin cultivos (para que desaparezca si la abandonan). */
    public transient int vacia;
    /** Dónde se estacionó la camioneta de la tienda (o null) y hacia dónde mira (0 sur, 1 oeste, 2 norte, 3 este). */
    public BlockPos tienda;
    public int tiendaDir;
    /** La camioneta (su entidad) y cuándo llega (tiempo del mundo; no se guarda). */
    public UUID camioneta;
    public transient long llegaTienda;
    /** Si contrataron a Odelín (quién paga) y cuántas oleadas lleva. */
    public UUID contrato;
    /** Ticks que faltan para la siguiente oleada (solo bajan si hay alguien en la granja). */
    public int falta;
    /** La oleada que viene o la que va (1..10) y cuántas temporadas se han terminado. */
    public int oleada = 1, temporadas;
    /** Ticks de la oleada que va y de la pantalla de resumen. */
    public int ticksOleada, ticksResumen;
    /** Enemigos de la oleada (vivos) y cuántos faltan por salir. */
    public final Set<UUID> enemigos = new HashSet<>();
    public int porSalir, totalOleada, derrotados;
    /** Cultivos al empezar la oleada y cuántos se perdieron (comidos del todo o robados). */
    public int cultivosInicio, perdidos;
    /** Los que pelean (en la zona durante la oleada) y cuántos hay ahora. */
    public final Set<UUID> participantes = new HashSet<>();
    public int jugadoresAhora = 1;
    /** Lo que se sabe de los cultivos (se cuenta cada pocos segundos). */
    public final List<BlockPos> cultivos = new ArrayList<>();
    /** Las defensas puestas en la zona (torretas y espantapájaros). */
    public final List<BlockPos> defensas = new ArrayList<>();
    public int maduros;
    /** Resultado de la última oleada: 1 ganada, 2 perdida (se comieron todo), 0 nada. Y lo que ganó cada uno. */
    public int resultado, premio;
    /** Récord: la oleada más alta a la que se ha llegado. */
    public int record;
    /** Para el plan de la oleada: qué falta por salir (tipo, cuántos). */
    public final List<int[]> cola = new ArrayList<>();
    public int siguienteSalida;

    /** El centro de la zona: enfrente de la campana (o la campana misma en las granjas viejas). */
    public BlockPos centro() {
        if (dir < 0) {
            return pos;
        }
        net.minecraft.core.Direction d = net.minecraft.core.Direction.from2DDataValue(dir);
        return pos.relative(d, radio);
    }

    public boolean dentro(BlockPos p) {
        BlockPos c = centro();
        double dx = p.getX() + 0.5 - (c.getX() + 0.5), dz = p.getZ() + 0.5 - (c.getZ() + 0.5);
        return dx * dx + dz * dz <= (radio + 0.5) * (radio + 0.5) && p.getY() >= pos.getY() - 5 && p.getY() <= pos.getY() + 8;
    }

    public boolean dentro(double x, double y, double z, double extra) {
        BlockPos c = centro();
        double dx = x - (c.getX() + 0.5), dz = z - (c.getZ() + 0.5);
        double r = radio + extra;
        return dx * dx + dz * dz <= r * r && y >= pos.getY() - 8 - extra && y <= pos.getY() + 16 + extra;
    }

    public CompoundTag guardar() {
        CompoundTag t = new CompoundTag();
        t.putString("id", id.toString());
        if (dueno != null) {
            t.putString("dueno", dueno.toString());
        }
        t.putString("duenoNombre", duenoNombre);
        t.putString("dim", dim);
        t.putInt("x", pos.getX());
        t.putInt("y", pos.getY());
        t.putInt("z", pos.getZ());
        t.putInt("radio", radio);
        // una oleada a medias se guarda como "calma" con 20 s (al volver a entrar no hay enemigos sueltos)
        Estado e = estado == Estado.OLEADA || estado == Estado.RESUMEN ? Estado.CALMA : estado;
        t.putString("estado", e.name());
        t.putInt("falta", estado == Estado.OLEADA || estado == Estado.RESUMEN ? 400 : falta);
        t.putInt("oleada", oleada);
        t.putInt("temporadas", temporadas);
        t.putInt("record", record);
        ListTag def = new ListTag();
        for (BlockPos p : defensas) {
            CompoundTag d = new CompoundTag();
            d.putInt("x", p.getX());
            d.putInt("y", p.getY());
            d.putInt("z", p.getZ());
            def.add(d);
        }
        t.put("defensas", def);
        t.putInt("dir", dir);
        if (tienda != null) {
            t.putLong("tienda", tienda.asLong());
            t.putInt("tiendaDir", tiendaDir);
        }
        if (contrato != null) {
            t.putString("contrato", contrato.toString());
        }
        if (camioneta != null) {
            t.putString("camioneta", camioneta.toString());
        }
        t.putInt("calmaMin", calmaMin);
        t.putBoolean("pausada", pausada);
        ListTag mi = new ListTag();
        for (UUID u : miembros) {
            CompoundTag m = new CompoundTag();
            m.putString("u", u.toString());
            mi.add(m);
        }
        t.put("miembros", mi);
        return t;
    }

    public static Granja leer(CompoundTag t) {
        Granja g = new Granja();
        try {
            g.id = UUID.fromString(Nbt.s(t, "id"));
        } catch (IllegalArgumentException ex) {
            g.id = UUID.randomUUID();
        }
        String d = Nbt.s(t, "dueno");
        g.dueno = d.isEmpty() ? null : UUID.fromString(d);
        g.duenoNombre = Nbt.s(t, "duenoNombre");
        g.dim = Nbt.s(t, "dim");
        g.pos = new BlockPos(Nbt.i(t, "x"), Nbt.i(t, "y"), Nbt.i(t, "z"));
        g.radio = Math.max(6, Nbt.i(t, "radio"));
        try {
            g.estado = Estado.valueOf(Nbt.s(t, "estado"));
        } catch (IllegalArgumentException ex) {
            g.estado = Estado.QUIETA;
        }
        g.falta = Nbt.i(t, "falta");
        g.oleada = Math.max(1, Nbt.i(t, "oleada"));
        g.temporadas = Nbt.i(t, "temporadas");
        g.record = Nbt.i(t, "record");
        ListTag def = Nbt.list(t, "defensas");
        for (int i = 0; i < def.size(); i++) {
            CompoundTag dt = Nbt.at(def, i);
            g.defensas.add(new BlockPos(Nbt.i(dt, "x"), Nbt.i(dt, "y"), Nbt.i(dt, "z")));
        }
        g.dir = Nbt.has(t, "dir") ? Nbt.i(t, "dir") : -1;
        if (g.dir >= 0) {
            // las granjas de campana (versión anterior): la zona queda donde estaba, ya sin campana
            g.pos = g.centro();
            g.dir = -1;
        }
        if (Nbt.has(t, "tienda")) {
            g.tienda = BlockPos.of(Nbt.l(t, "tienda"));
            g.tiendaDir = Nbt.i(t, "tiendaDir");
        }
        try {
            String c = Nbt.s(t, "contrato");
            g.contrato = c.isEmpty() ? null : UUID.fromString(c);
            String cam = Nbt.s(t, "camioneta");
            g.camioneta = cam.isEmpty() ? null : UUID.fromString(cam);
        } catch (IllegalArgumentException ex) {
            g.contrato = null;
        }
        g.calmaMin = Nbt.i(t, "calmaMin");
        g.pausada = Nbt.b(t, "pausada");
        ListTag mi = Nbt.list(t, "miembros");
        for (int i = 0; i < mi.size(); i++) {
            try {
                g.miembros.add(UUID.fromString(Nbt.s(Nbt.at(mi, i), "u")));
            } catch (IllegalArgumentException ignored) {
                // uno roto: se salta
            }
        }
        if (g.dueno != null) {
            g.miembros.add(g.dueno);
        }
        return g;
    }

    static ListTag lista(List<Granja> l) {
        ListTag out = new ListTag();
        for (Granja g : l) {
            out.add(g.guardar());
        }
        return out;
    }

    static List<Granja> deLista(CompoundTag raiz) {
        List<Granja> l = new ArrayList<>();
        ListTag t = Nbt.list(raiz, "granjas");
        for (int i = 0; i < t.size(); i++) {
            l.add(leer(Nbt.at(t, i)));
        }
        return l;
    }
}
