package com.aldeanosvivos;

import com.aldeanosvivos.plat.Tipos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Globitos de diálogo (como en las historietas): un texto blanco con letras café que flota encima de la cabeza un ratito. Son entidades
 * de texto de Minecraft (text_display), así todos los jugadores los ven sin nada extra; el texto va con claves de idioma, así cada quien
 * lo lee en su idioma.
 */
public final class Globos {
    public static final String TAG = AldeanosVivos.MODID + "_globo";
    private static final int FONDO = 0xF2FFFFFF, BORDE_TEXTO = 0x4A3420;

    /**
     * Un globo vivo; {@code quien} es quien lo dijo (el globo va encima de su cabeza, a {@code alto} de sus pies), o null si es fijo.
     * {@code antes} guarda dónde estuvo quien lo dijo en los últimos ticks (ver {@link #seguir()}).
     */
    private record Globo(ServerLevel level, UUID id, long hasta, UUID quien, double alto, ArrayDeque<Vec3> antes) {
    }

    /**
     * Cuántos ticks atrás va el globo: el juego dibuja a las criaturas unos 3 ticks atrasadas (manda su posición cada 3 ticks y la
     * recorre en 3), y al texto casi al momento; con la posición de hace 3 ticks, globo y cabeza se mueven juntos (si no, al bajar
     * de un saltito la cabeza tapaba el globo).
     */
    private static final int ATRASO = 3;

    private static final List<Globo> VIVOS = new ArrayList<>();
    private static int contador;
    /** Cuántos globos se han mostrado (para las pruebas). */
    public static int mostrados;

    private Globos() {
    }

    /**
     * Un globo encima de la cabeza de una entidad durante {@code ticks}; si camina o salta, el globo va con ella. {@code clave} es una clave
     * de idioma (con sus datos).
     */
    public static void decir(Entity e, int ticks, String clave, Object... datos) {
        if (e.level() instanceof ServerLevel l) {
            decir(l, e, ticks, texto(true, clave, datos));
        }
    }

    /** Un globo con un texto tal cual (números, signos). */
    public static void decirTal(Entity e, int ticks, String literal) {
        if (e.level() instanceof ServerLevel l) {
            decir(l, e, ticks, texto(false, literal));
        }
    }

    /** Lo nuevo que dice alguien reemplaza a su globo anterior. */
    private static void decir(ServerLevel l, Entity e, int ticks, String textoNbt) {
        if (!Config.globos) {
            return;
        }
        callar(e.getUUID());
        double alto = e.getBbHeight() + (e.getBbHeight() < 1.2 ? 0.32 : 0.42);
        poner(l, new Vec3(e.getX(), e.getY() + alto, e.getZ()), ticks, textoNbt, e.getUUID(), alto);
    }

    /** Un globo fijo en un lugar. */
    static void decir(ServerLevel l, Vec3 pos, int ticks, String textoNbt) {
        if (!Config.globos) {
            return;
        }
        quitarCerca(l, pos);
        poner(l, pos, ticks, textoNbt, null, 0);
    }

    private static void poner(ServerLevel l, Vec3 pos, int ticks, String textoNbt, UUID quien, double alto) {
        String marca = "av_g" + (++contador);
        String cmd = String.format(Locale.ROOT, "summon minecraft:text_display %.3f %.3f %.3f {Tags:[\"%s\",\"%s\"],billboard:\"center\","
                        + "text:%s,background:%d,shadow:0b,see_through:0b,alignment:\"center\",line_width:120,brightness:{sky:15,block:15},"
                        + "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[0.65f,0.65f,0.65f]}}",
                pos.x, pos.y, pos.z, TAG, marca, textoNbt, FONDO);
        MinecraftServer srv = l.getServer();
        srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withLevel(l).withSuppressedOutput(), cmd);
        for (Display.TextDisplay d : l.getEntitiesOfClass(Display.TextDisplay.class, new AABB(pos, pos).inflate(0.5),
                x -> Tipos.etiquetas(x).contains(marca))) {
            ArrayDeque<Vec3> antes = new ArrayDeque<>();
            antes.add(new Vec3(pos.x, pos.y - alto, pos.z));
            VIVOS.add(new Globo(l, d.getUUID(), l.getGameTime() + ticks, quien, alto, antes));
            mostrados++;
        }
    }

    /** Quita el globo que tenga alguien (para que no se encimen, por ejemplo al contar). */
    private static void callar(UUID quien) {
        VIVOS.removeIf(g -> {
            if (!quien.equals(g.quien)) {
                return false;
            }
            Entity e = g.level.getEntity(g.id);
            if (e != null) {
                e.discard();
            }
            return true;
        });
    }

    /** Quita el globo que haya en ese mismo lugar. */
    private static void quitarCerca(ServerLevel l, Vec3 pos) {
        for (Display.TextDisplay d : l.getEntitiesOfClass(Display.TextDisplay.class, new AABB(pos, pos).inflate(0.4),
                x -> Tipos.etiquetas(x).contains(TAG))) {
            d.discard();
        }
    }

    /** El texto como lo pide el comando: en 1.20.1 es JSON dentro de comillas; en 26.x es el texto en NBT. */
    static String texto(boolean traducir, String clave, Object... datos) {
        StringBuilder j = new StringBuilder("{\"").append(traducir ? "translate" : "text").append("\":\"").append(escapar(clave)).append('"');
        if (datos.length > 0) {
            j.append(",\"with\":[");
            for (int i = 0; i < datos.length; i++) {
                j.append(i > 0 ? "," : "").append('"').append(escapar(String.valueOf(datos[i]))).append('"');
            }
            j.append(']');
        }
        j.append(",\"color\":\"#").append(String.format(Locale.ROOT, "%06X", BORDE_TEXTO)).append("\"}");
        //#if MC >= 1.21.5
        //$$ return j.toString().replaceAll("\"(translate|text|with|color)\":", "$1:");
        //#else
        return "'" + j.toString().replace("\\", "\\\\").replace("'", "\\'") + "'";
        //#endif
    }

    private static String escapar(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** Cada tick: cada globo sigue encima de la cabeza de quien lo dijo (si camina, salta o lo avientan, el globo va con él). */
    static void seguir() {
        for (Globo g : VIVOS) {
            if (g.quien == null) {
                continue;
            }
            Entity q = g.level.getEntity(g.quien), d = g.level.getEntity(g.id);
            if (q == null || d == null || !q.isAlive() || q.level() != d.level()) {
                continue;
            }
            g.antes.addLast(q.position());
            while (g.antes.size() > ATRASO + 1) {
                g.antes.removeFirst();
            }
            Vec3 p = g.antes.peekFirst();
            double x = p.x, y = p.y + g.alto, z = p.z;
            if (d.distanceToSqr(x, y, z) > 1.0E-6) {
                d.setPos(x, y, z);
            }
        }
    }

    /** Otro mundo: los globos de antes ya no sirven. */
    static void limpiar() {
        VIVOS.clear();
    }

    /** Cada 5 ticks: quita los globos que ya cumplieron su tiempo. */
    static void tick() {
        if (VIVOS.isEmpty()) {
            return;
        }
        VIVOS.removeIf(g -> {
            if (g.level.getGameTime() < g.hasta) {
                return false;
            }
            Entity e = g.level.getEntity(g.id);
            if (e != null) {
                e.discard();
            }
            return true;
        });
    }

    /** Los globos que quedaron de antes (por ejemplo, si se cerró el juego con uno en pantalla) se quitan al cargar. */
    static void cargado(Entity e, boolean deDisco) {
        if (deDisco && e.getType() == Tipos.TEXT_DISPLAY && Tipos.etiquetas(e).contains(TAG)) {
            e.discard();
        }
    }

    public static int vivos() {
        return VIVOS.size();
    }
}
