package com.axeliscore.arma;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.function.Predicate;

/**
 * Cómo es un arma (API 16, Core 1.11): cuánto daña, qué tan rápido dispara, el cargador, la recarga, los perdigones, la dispersión, el
 * retroceso, la mira, los sonidos y cómo se ve al disparar. Se arma encadenando:
 * <pre>
 * public static final ArmaDef REVOLVER = Armas.registrar(new ArmaDef("mimod", "revolver")
 *         .dano(7).cadencia(9).cargador(6).recarga(46, ArmaDef.Recarga.TAMBOR).dispersion(1.2F, 0.2F).retroceso(6F, 1.2F)
 *         .sonidos("mimod:revolver_disparo", "mimod:revolver_recarga").casquillos(false).solo(e -> e instanceof Plaga));
 * </pre>
 * Un arma de proyectil (resortera, ballesta, lanzacohetes) usa {@link #proyectil} con un {@link com.axeliscore.combat.ProyectilTipo}.
 */
public final class ArmaDef {
    /** Cómo se recarga (cambia la animación y si se puede cargar de uno en uno). */
    public enum Recarga {
        /** Se saca el cargador y se mete otro. */
        CARGADOR,
        /** Tambor de revólver: abre, tira los casquillos y mete las balas. */
        TAMBOR,
        /** De uno en uno (escopeta de bomba, rifle de palanca): se puede disparar a media recarga. */
        UNO_A_UNO,
        /** Escopeta que se quiebra (dos cañones). */
        QUIEBRE,
        /** Arco, ballesta o resortera: se pone otra piedra/flecha. */
        TENSAR,
        /** Lanzacohetes, lanzagranadas: se mete el cohete por atrás. */
        TUBO
    }

    /** Cómo se sostiene (la pose de los brazos en tercera persona y dónde va en primera). */
    public enum Agarre {
        /** Una mano (pistola, revólver, resortera). */
        UNA_MANO,
        /** Dos manos, como rifle (escopeta, rifle, subfusil). */
        RIFLE,
        /** Al hombro (lanzacohetes). */
        HOMBRO,
        /** Arco y ballesta (como los de Minecraft). */
        ARCO
    }

    public final ResourceLocation id;
    public float dano = 4F;
    /** Ticks entre disparos. */
    public int cadencia = 10;
    public boolean automatica;
    public int cargador = 6;
    public int recarga = 40;
    public Recarga tipoRecarga = Recarga.CARGADOR;
    public Agarre agarre = Agarre.RIFLE;
    public int perdigones = 1;
    /** Dispersión en grados (cadera y apuntando). */
    public float dispersion = 2F, dispersionApuntando = 0.4F;
    public float alcance = 64F;
    /** Retroceso de la cámara en grados (arriba y de lado). */
    public float retroceso = 3F, retrocesoLado = 0.8F;
    /** Al apuntar: cuánto se acerca la vista (1 = nada; 0.25 = mira telescópica) y si tapa la pantalla con la mira. */
    public float zoom = 0.8F;
    public boolean miraTelescopica;
    public float empuje = 0.15F;
    /** Daño extra al darle en la cabeza (multiplica). */
    public float critico = 1.5F;
    /** Cuántas criaturas atraviesa cada bala (1 = la primera). */
    public int atraviesa = 1;
    /** Arma de proyectil: el tipo y su rapidez (bloques/tick). null = disparo instantáneo. */
    public String proyectil;
    public float rapidezProyectil = 2.5F;
    public String sonidoDisparo = "", sonidoRecarga = "", sonidoVacio = "minecraft:block.dispenser.fail", sonidoListo = "", sonidoCartucho = "";
    /** (Core 1.11.1) Lo que oye el que dispara cuando su bala le pega a algo vivo (con la marca en la cruz). Vacío = solo la marca. */
    public String sonidoImpacto = "";
    /** Color del fogonazo (0 = sin fogonazo: arcos y resorteras). */
    public int colorFogonazo = 0xFFD08A;
    public boolean casquillos = true;
    /** Color de la raya de la bala (0 = sin raya). */
    public int colorRastro = 0xFFE7B0;
    /** Quién puede recibir daño de esta arma (además de no ser aliado ni el que dispara). null = cualquier criatura. */
    public Predicate<Entity> blancos;
    /**
     * Dónde va la empuñadura (y = 0 del modelo) en primera persona: {x, y, z} en bloques desde el ojo (normal y apuntando). Para que
     * las miras queden en el centro al apuntar: apuntando y = -(altura de la mira en píxeles × escalaMano / 16).
     */
    public float[] enMano = {0.3F, -0.32F, -0.62F}, apuntando = {0F, -0.2F, -0.5F};
    /**
     * Tamaño en primera persona (el modelo se hace en píxeles de Blockbench; 0.45 = como un objeto en la mano). Igual en todas las
     * versiones: el "display" de primera persona del modelo del objeto va en cero (sin giro, sin mover y escala 1).
     */
    public float escalaMano = 0.45F;
    /** Retroceso del arma en la mano (bloques hacia atrás y grados hacia arriba). */
    public float culatazo = 0.08F, culatazoGiro = 7F;
    /** Partículas en el humo del cañón ("" = ninguno). */
    public boolean humo = true;

    public ArmaDef(String modid, String nombre) {
        this.id = com.axeliscore.plat.Ids.rl(modid, nombre);
    }

    public ArmaDef dano(float d) {
        this.dano = d;
        return this;
    }

    public ArmaDef cadencia(int ticks) {
        this.cadencia = Math.max(1, ticks);
        return this;
    }

    public ArmaDef automatica() {
        this.automatica = true;
        return this;
    }

    public ArmaDef cargador(int balas) {
        this.cargador = Math.max(1, balas);
        return this;
    }

    public ArmaDef recarga(int ticks, Recarga tipo) {
        this.recarga = Math.max(1, ticks);
        this.tipoRecarga = tipo;
        return this;
    }

    public ArmaDef agarre(Agarre a) {
        this.agarre = a;
        return this;
    }

    public ArmaDef perdigones(int n) {
        this.perdigones = Math.max(1, n);
        return this;
    }

    public ArmaDef dispersion(float cadera, float apuntando) {
        this.dispersion = cadera;
        this.dispersionApuntando = apuntando;
        return this;
    }

    public ArmaDef alcance(float bloques) {
        this.alcance = bloques;
        return this;
    }

    public ArmaDef retroceso(float arriba, float lado) {
        this.retroceso = arriba;
        this.retrocesoLado = lado;
        return this;
    }

    public ArmaDef zoom(float z, boolean telescopica) {
        this.zoom = z;
        this.miraTelescopica = telescopica;
        return this;
    }

    public ArmaDef empuje(float e) {
        this.empuje = e;
        return this;
    }

    public ArmaDef critico(float k) {
        this.critico = k;
        return this;
    }

    public ArmaDef atraviesa(int n) {
        this.atraviesa = Math.max(1, n);
        return this;
    }

    /** Dispara un proyectil del Core (registrado con {@code ProyectilTipo.registrar}) en vez de una bala instantánea. */
    public ArmaDef proyectil(String tipoId, float rapidez) {
        this.proyectil = tipoId;
        this.rapidezProyectil = rapidez;
        return this;
    }

    public ArmaDef sonidos(String disparo, String recarga) {
        this.sonidoDisparo = disparo;
        this.sonidoRecarga = recarga;
        return this;
    }

    /** Sonido al terminar de recargar (cerrar el tambor, cerrojo) y al meter cada cartucho (recarga de uno en uno). */
    public ArmaDef sonidosRecarga(String listo, String cartucho) {
        this.sonidoListo = listo;
        this.sonidoCartucho = cartucho;
        return this;
    }

    /** (Core 1.11.1) El "¡tac!" que oye el que dispara al pegarle a algo vivo (en la cabeza suena más agudo). */
    public ArmaDef sonidoImpacto(String s) {
        this.sonidoImpacto = s;
        return this;
    }

    public ArmaDef sonidoVacio(String s) {
        this.sonidoVacio = s;
        return this;
    }

    public ArmaDef fogonazo(int rgb) {
        this.colorFogonazo = rgb;
        return this;
    }

    public ArmaDef casquillos(boolean c) {
        this.casquillos = c;
        return this;
    }

    public ArmaDef rastro(int rgb) {
        this.colorRastro = rgb;
        return this;
    }

    public ArmaDef humo(boolean h) {
        this.humo = h;
        return this;
    }

    /** Solo dañan a estos (por ejemplo, las criaturas de un minijuego): con lo demás las balas pasan de largo. */
    public ArmaDef solo(Predicate<Entity> quien) {
        this.blancos = quien;
        return this;
    }

    public ArmaDef enMano(float x, float y, float z) {
        this.enMano = new float[] {x, y, z};
        return this;
    }

    public ArmaDef apuntando(float x, float y, float z) {
        this.apuntando = new float[] {x, y, z};
        return this;
    }

    public ArmaDef escalaMano(float s) {
        this.escalaMano = s;
        return this;
    }

    public ArmaDef culatazo(float atras, float grados) {
        this.culatazo = atras;
        this.culatazoGiro = grados;
        return this;
    }

    /** ¿Puede esta arma dañar a {@code e}? */
    public boolean puedeDanar(Entity e) {
        return blancos == null || blancos.test(e);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
