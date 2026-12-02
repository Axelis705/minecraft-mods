package com.coleccionista.evento;

import com.coleccionista.Coleccionista;
import com.coleccionista.registry.ModRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** Los cuerpos de los eliminados: se dejan donde cayeron y se quitan al reiniciar el evento o con {@code /evento cuerpos limpiar}. */
public final class Cuerpos {
    private Cuerpos() {
    }

    /** Quiénes, al ser eliminados, quedan como estatua de cera sentada (la vitrina) en lugar de tirados en el suelo. */
    public static final java.util.Set<java.util.UUID> ESTATUAS = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, se van de espaldas con su silla (la caja de música: el balazo). */
    public static final java.util.Set<java.util.UUID> EN_SILLA = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, recibieron el balazo en la cabeza (la caja de música): la silla de espaldas y el cuerpo de frente al piso. */
    public static final java.util.Set<java.util.UUID> BALAZO = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, se envenenaron en el salón de té: verdes, y se van de espaldas con su silla. */
    public static final java.util.Set<java.util.UUID> VENENO = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, perdieron la final: se quedan en su silla, desangrados y echados hacia atrás, con medio brazo izquierdo. */
    public static final java.util.Set<java.util.UUID> MANCO = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, se quedaron sin cabeza (la escopeta de las puertas del hotel): caen de espaldas. */
    public static final java.util.Set<java.util.UUID> SIN_CABEZA = new java.util.HashSet<>();
    /** Quiénes, al ser eliminados, no dejan cuerpo (se los comió Cascabel). */
    public static final java.util.Set<java.util.UUID> SIN_CUERPO = new java.util.HashSet<>();

    /** Deja el cuerpo de la pieza donde está su entidad (antes de volverse fantasma). */
    static void dejar(Entity e, Pieza p) {
        if (!(e.level() instanceof ServerLevel l)) {
            return;
        }
        if (SIN_CUERPO.remove(p.id)) {
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO sin_cuerpo {} {}", p.etiqueta(), p.nombre);
            return;
        }
        Cadaver c = ModRegistry.CADAVER.get().create(l);
        if (c == null) {
            return;
        }
        if (VENENO.remove(p.id) && e.getVehicle() instanceof Silla sv) {
            // el veneno: el cuerpo verde se va de espaldas con la silla (la dibuja el cliente); la silla de verdad se quita
            c.moveTo(sv.getX(), sv.getY(), sv.getZ(), sv.getYRot(), 0);
            c.de(p.id, p.nombre, Cadaver.VENENO + Math.abs(p.id.hashCode()) % 3);
            c.setYRot(sv.getYRot());
            c.setNoGravity(true);
            c.caer((int) l.getGameTime());
            sv.soltar();
            sv.discard();
            l.addFreshEntity(c);
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO veneno {} {}", p.etiqueta(), p.nombre);
            return;
        }
        if (MANCO.remove(p.id) && e.getVehicle() instanceof Silla sm) {
            // la final: se queda sentado (la silla la dibuja el cuerpo), desangrado y echado hacia atrás; la otra mitad del brazo se quedó en la máquina
            c.moveTo(sm.getX(), sm.getY(), sm.getZ(), sm.getYRot(), 0);
            c.de(p.id, p.nombre, Cadaver.MANCO + Math.abs(p.id.hashCode()) % 3);
            c.setYRot(sm.getYRot());
            c.setNoGravity(true);
            sm.soltar();
            sm.discard();
            l.addFreshEntity(c);
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO manco {} {}", p.etiqueta(), p.nombre);
            return;
        }
        if (BALAZO.remove(p.id) && e.getVehicle() instanceof Silla sb) {
            // la silla y el cuerpo los dibuja el cliente (la silla de espaldas, el cuerpo sin cabeza de frente al piso); la de verdad se quita
            c.moveTo(sb.getX(), sb.getY(), sb.getZ(), sb.getYRot(), 0);
            c.de(p.id, p.nombre, Cadaver.BALAZO + Math.abs(p.id.hashCode()) % 3);
            c.setYRot(sb.getYRot());
            c.setNoGravity(true);
            c.caer((int) l.getGameTime());
            sb.soltar();
            sb.discard();
            l.addFreshEntity(c);
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO balazo {} {}", p.etiqueta(), p.nombre);
            return;
        }
        if (EN_SILLA.remove(p.id) && e.getVehicle() instanceof Silla si) {
            // la silla se va de espaldas con la pieza (la dibuja el cliente); la silla de verdad se quita
            c.moveTo(si.getX(), si.getY(), si.getZ(), si.getYRot(), 0);
            c.de(p.id, p.nombre, Cadaver.EN_SILLA + Math.abs(p.id.hashCode()) % 3);
            c.setYRot(si.getYRot());
            c.setNoGravity(true);
            c.caer((int) l.getGameTime());
            si.soltar();
            si.discard();
            l.addFreshEntity(c);
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO silla {} {}", p.etiqueta(), p.nombre);
            return;
        }
        if (SIN_CABEZA.remove(p.id)) {
            // la escopeta del hotel: se queda parado un instante, sin cabeza, y se va de espaldas (lo anima el cliente)
            c.moveTo(e.getX(), e.getY(), e.getZ(), e.getYRot(), 0);
            c.de(p.id, p.nombre, Cadaver.SIN_CABEZA + Math.abs(p.id.hashCode()) % 3);
            c.setYRot(e.getYRot());
            c.caer((int) l.getGameTime());
            l.addFreshEntity(c);
            l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.5F, 0.02F, 0.02F), 1.4F), e.getX(),
                    e.getY() + 1.5, e.getZ(), 40, 0.15, 0.4, 0.15, 0.08);
            Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO sin_cabeza {} {}", p.etiqueta(), p.nombre);
            return;
        }
        boolean estatua = ESTATUAS.remove(p.id);
        // la estatua queda de pie en el piso de la vitrina (aunque la pieza iba sentada)
        double y = estatua && e.getVehicle() != null ? e.getVehicle().getY() : e.getY();
        c.moveTo(e.getX(), y, e.getZ(), e.getYRot(), 0);
        c.de(p.id, p.nombre, estatua ? Cadaver.ESTATUA + Math.abs(p.id.hashCode()) % 3 : Math.abs(p.id.hashCode()) % 4);
        if (estatua) {
            c.setYRot(e.getVehicle() != null ? e.getVehicle().getYRot() : e.getYRot());
            c.setNoGravity(true);
        }
        l.addFreshEntity(c);
        l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 0.4, e.getZ(), 14, 0.3, 0.2, 0.3, 0.03);
        Coleccionista.LOGGER.info("COLECCIONISTA_CUERPO {} {}", p.etiqueta(), p.nombre);
    }

    /** Quita todos los cuerpos de todos los mundos. Devuelve cuántos quitó. */
    public static int limpiar(MinecraftServer s) {
        int n = 0;
        for (ServerLevel l : s.getAllLevels()) {
            List<Entity> quitar = new ArrayList<>();
            for (Entity e : l.getAllEntities()) {
                if (e instanceof Cadaver) {
                    quitar.add(e);
                }
            }
            for (Entity e : quitar) {
                e.discard();
                n++;
            }
        }
        return n;
    }
}
