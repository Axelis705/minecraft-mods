package com.harvestcrops.arma;

import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.ArmaDef.Agarre;
import com.axeliscore.arma.ArmaDef.Recarga;
import com.axeliscore.arma.Armas;
import com.axeliscore.combat.ProyectilTipo;
import com.harvestcrops.HarvestCrops;

import java.util.List;

/**
 * Las armas de la granja, en el orden en que se desbloquean (cada una pide haber comprado la anterior). Solo dañan a los enemigos de la
 * granja: con lo demás las balas pasan de largo (no rompen el Minecraft normal). Precio, daño, cadencia y demás números aquí.
 */
public final class ArmasGranja {
    private static final String M = HarvestCrops.MODID;

    private ArmasGranja() {
    }

    /** Solo los enemigos de la granja reciben daño de estas armas. */
    private static ArmaDef base(String nombre) {
        // al pegarle a la plaga: la marca en la cruz y el "¡tac!"
        // sin humo en la boca (tapaba a los cuervos)
        return new ArmaDef(M, nombre).solo(e -> e instanceof com.harvestcrops.enemigo.Enemigo).sonidoImpacto(s("impacto")).humo(false);
    }

    private static String s(String n) {
        return M + ":arma." + n;
    }

    /** Los proyectiles en 3D (herramientas/proyectiles.py). */
    public static net.minecraft.resources.ResourceLocation geo(String n) {
        return com.axeliscore.plat.Ids.rl(M, "geo/proyectil/" + n + ".geo.json");
    }

    public static net.minecraft.resources.ResourceLocation tex(String n) {
        return com.axeliscore.plat.Ids.rl(M, "textures/entity/proyectil/" + n + ".png");
    }

    // ------------------------------------------------------------------ proyectiles
    public static final ProyectilTipo PIEDRA = ProyectilTipo.registrar(new ProyectilTipo(M, "piedra").modelo(geo("piedra"), tex("piedra"), 1.3F)
            .gravedad(0.035F).arrastre(0.99F).vida(60).dano(4).empuje(0.25F).impacto(s("piedra_golpe"), "crit").gira(25));
    public static final ProyectilTipo FLECHA = ProyectilTipo.registrar(new ProyectilTipo(M, "flecha").modelo(geo("flecha"), tex("flecha"), 1.0F)
            .gravedad(0.03F).arrastre(0.995F).vida(80).dano(6).empuje(0.3F).impacto("minecraft:entity.arrow.hit", "crit"));
    public static final ProyectilTipo VIROTE = ProyectilTipo.registrar(new ProyectilTipo(M, "virote").modelo(geo("virote"), tex("virote"), 1.1F)
            .gravedad(0.012F).arrastre(0.998F).vida(80).dano(10).empuje(0.45F).impacto("minecraft:entity.arrow.hit", "crit"));
    public static final ProyectilTipo PAPA = ProyectilTipo.registrar(new ProyectilTipo(M, "papa").modelo(geo("papa"), tex("papa"), 1.6F)
            .gravedad(0.04F).arrastre(0.99F).vida(80).dano(9).area(2.2F).empuje(0.6F).temblor(0.15F).impacto(s("papa_golpe"), "cloud").gira(18));
    public static final ProyectilTipo GRANADA = ProyectilTipo.registrar(new ProyectilTipo(M, "granada").modelo(geo("granada"), tex("granada"), 1.4F)
            .gravedad(0.045F).arrastre(0.99F).vida(70).dano(16).area(3.5F).empuje(0.8F).temblor(0.35F).impacto(s("explosion"), "explosion")
            .estela("smoke").gira(20));
    public static final ProyectilTipo COHETE = ProyectilTipo.registrar(new ProyectilTipo(M, "cohete").modelo(geo("cohete"), tex("cohete"), 1.0F)
            .gravedad(0.002F).arrastre(1.02F).vida(80).dano(30).area(4.5F).empuje(1.1F).temblor(0.6F).impacto(s("explosion_grande"), "explosion")
            .estela("flame"));

    // ------------------------------------------------------------------ armas (en orden de desbloqueo)
    public static final ArmaDef TIRACHINAS = Armas.registrar(base("tirachinas").agarre(Agarre.UNA_MANO).dano(4).cadencia(12).cargador(1)
            .recarga(14, Recarga.TENSAR).proyectil(M + ":piedra", 1.9F).dispersion(1.5F, 0.5F).retroceso(1.5F, 0.3F).zoom(0.92F, false)
            .sonidos(s("tirachinas"), s("tirachinas_tensar")).fogonazo(0).casquillos(false).rastro(0).humo(false).enMano(0.5F, -0.48F, -0.62F)
            .apuntando(0F, -0.36F, -0.5F).culatazo(0.04F, 3F));
    public static final ArmaDef ARCO = Armas.registrar(base("arco").agarre(Agarre.ARCO).dano(6).cadencia(16).cargador(1).recarga(16, Recarga.TENSAR)
            .proyectil(M + ":flecha", 2.6F).dispersion(1.2F, 0.3F).retroceso(1F, 0.2F).zoom(0.85F, false).sonidos(s("arco"), s("arco_tensar"))
            .fogonazo(0).casquillos(false).rastro(0).humo(false).culatazo(0.03F, 2F));
    public static final ArmaDef BALLESTA = Armas.registrar(base("ballesta").agarre(Agarre.RIFLE).dano(10).cadencia(10).cargador(1)
            .recarga(30, Recarga.TENSAR).proyectil(M + ":virote", 3.4F).dispersion(0.8F, 0.15F).retroceso(2F, 0.3F).zoom(0.8F, false)
            .sonidos(s("ballesta"), s("ballesta_tensar")).sonidosRecarga(s("ballesta_lista"), "").fogonazo(0).casquillos(false).rastro(0).humo(false)
            .culatazo(0.05F, 3F));
    public static final ArmaDef PISTOLA = Armas.registrar(base("pistola").agarre(Agarre.UNA_MANO).dano(4).cadencia(5).cargador(12)
            .recarga(30, Recarga.CARGADOR).dispersion(2.2F, 0.5F).retroceso(3.2F, 0.9F).zoom(0.85F, false).sonidos(s("pistola"), s("pistola_recarga"))
            .sonidosRecarga(s("pistola_lista"), "").enMano(0.52F, -0.5F, -0.62F).apuntando(0F, -0.31F, -0.45F).culatazo(0.07F, 9F));
    public static final ArmaDef REVOLVER = Armas.registrar(base("revolver").agarre(Agarre.UNA_MANO).dano(8).cadencia(9).cargador(6)
            .recarga(46, Recarga.TAMBOR).dispersion(1.6F, 0.25F).retroceso(6F, 1.4F).zoom(0.82F, false).critico(1.8F).sonidos(s("revolver"),
                    s("revolver_recarga")).sonidosRecarga(s("revolver_lista"), "").casquillos(false).enMano(0.52F, -0.5F, -0.62F)
            .apuntando(0F, -0.31F, -0.45F).culatazo(0.09F, 14F));
    public static final ArmaDef ESCOPETA_DOBLE = Armas.registrar(base("escopeta_doble").agarre(Agarre.RIFLE).dano(2.5F).perdigones(8).cadencia(7)
            .cargador(2).recarga(40, Recarga.QUIEBRE).dispersion(7F, 5F).alcance(26).empuje(0.25F).retroceso(9F, 2F).zoom(0.88F, false)
            .sonidos(s("escopeta"), s("escopeta_quiebre")).sonidosRecarga(s("escopeta_cierra"), "").casquillos(false).culatazo(0.14F, 12F));
    public static final ArmaDef SUBFUSIL = Armas.registrar(base("subfusil").agarre(Agarre.RIFLE).automatica().dano(2.6F).cadencia(2).cargador(30)
            .recarga(36, Recarga.CARGADOR).dispersion(3.4F, 1.2F).retroceso(1.6F, 1F).zoom(0.85F, false).sonidos(s("subfusil"), s("rifle_recarga"))
            .sonidosRecarga(s("rifle_lista"), "").culatazo(0.04F, 3F));
    public static final ArmaDef ESCOPETA_BOMBA = Armas.registrar(base("escopeta_bomba").agarre(Agarre.RIFLE).dano(2.8F).perdigones(9).cadencia(16)
            .cargador(6).recarga(66, Recarga.UNO_A_UNO).dispersion(6F, 4F).alcance(30).empuje(0.3F).retroceso(8F, 1.8F).zoom(0.86F, false)
            .sonidos(s("escopeta_bomba"), "").sonidosRecarga(s("escopeta_bomba_rack"), s("escopeta_cartucho")).culatazo(0.13F, 11F));
    public static final ArmaDef RIFLE_PALANCA = Armas.registrar(base("rifle_palanca").agarre(Agarre.RIFLE).dano(11).cadencia(14).cargador(8)
            .recarga(64, Recarga.UNO_A_UNO).atraviesa(2).dispersion(1.4F, 0.15F).retroceso(5F, 1F).zoom(0.7F, false).critico(1.8F)
            .sonidos(s("rifle"), "").sonidosRecarga(s("rifle_palanca"), s("rifle_cartucho")).culatazo(0.08F, 8F));
    public static final ArmaDef FUSIL = Armas.registrar(base("fusil").agarre(Agarre.RIFLE).automatica().dano(4.5F).cadencia(3).cargador(25)
            .recarga(40, Recarga.CARGADOR).atraviesa(2).dispersion(2.2F, 0.5F).retroceso(2.4F, 1.1F).zoom(0.65F, false).sonidos(s("fusil"),
                    s("rifle_recarga")).sonidosRecarga(s("rifle_lista"), "").culatazo(0.05F, 4F));
    public static final ArmaDef FRANCOTIRADOR = Armas.registrar(base("francotirador").agarre(Agarre.RIFLE).dano(30).cadencia(26).cargador(5)
            .recarga(56, Recarga.CARGADOR).atraviesa(3).dispersion(4F, 0F).alcance(120).retroceso(10F, 1.5F).zoom(0.22F, true).critico(2F)
            .empuje(0.4F).sonidos(s("francotirador"), s("rifle_recarga")).sonidosRecarga(s("francotirador_cerrojo"), "").culatazo(0.12F, 9F));
    public static final ArmaDef LANZAPAPAS = Armas.registrar(base("lanzapapas").agarre(Agarre.HOMBRO).dano(9).cadencia(14).cargador(4)
            .recarga(50, Recarga.TUBO).proyectil(M + ":papa", 1.7F).dispersion(1.5F, 0.6F).retroceso(5F, 1F).zoom(0.85F, false)
            .sonidos(s("lanzapapas"), s("lanzapapas_recarga")).fogonazo(0xFFF0C0).casquillos(false).rastro(0).culatazo(0.12F, 7F));
    public static final ArmaDef LANZAGRANADAS = Armas.registrar(base("lanzagranadas").agarre(Agarre.RIFLE).dano(16).cadencia(18).cargador(6)
            .recarga(70, Recarga.TAMBOR).proyectil(M + ":granada", 1.6F).dispersion(1F, 0.4F).retroceso(7F, 1.2F).zoom(0.8F, false)
            .sonidos(s("lanzagranadas"), s("revolver_recarga")).sonidosRecarga(s("revolver_lista"), "").casquillos(false).rastro(0)
            .culatazo(0.12F, 10F));
    public static final ArmaDef AMETRALLADORA = Armas.registrar(base("ametralladora").agarre(Agarre.HOMBRO).automatica().dano(3.4F).cadencia(1)
            .cargador(80).recarga(80, Recarga.CARGADOR).dispersion(4F, 2.4F).retroceso(1.1F, 1.2F).zoom(0.9F, false).sonidos(s("ametralladora"),
                    s("rifle_recarga")).sonidosRecarga(s("rifle_lista"), "").culatazo(0.03F, 2F).enMano(0.5F, -0.6F, -0.75F)
            .apuntando(0.18F, -0.5F, -0.62F));
    public static final ArmaDef LANZACOHETES = Armas.registrar(base("lanzacohetes").agarre(Agarre.HOMBRO).dano(30).cadencia(30).cargador(1)
            .recarga(60, Recarga.TUBO).proyectil(M + ":cohete", 1.1F).dispersion(0.8F, 0.2F).retroceso(9F, 1.5F).zoom(0.78F, false)
            .sonidos(s("lanzacohetes"), s("lanzacohetes_recarga")).fogonazo(0xFFB060).casquillos(false).rastro(0).culatazo(0.16F, 6F)
            .enMano(0.45F, -0.45F, -0.55F).apuntando(0.12F, -0.32F, -0.45F));

    /**
     * Dónde va cada una en primera persona: la altura de su mira (píxeles del modelo) y su tamaño. Al apuntar, la mira queda justo en el
     * centro de la pantalla; sin apuntar, a la derecha y un poco más abajo.
     */
    private static void enMano(ArmaDef d, float mira, float escala, boolean hombro) {
        enMano(d, mira, escala, hombro, 0F);
    }

    /** {@code lado}: cuánto se corre a la derecha al apuntar (para mirar por una mira que va de lado, como la del lanzacohetes). */
    private static void enMano(ArmaDef d, float mira, float escala, boolean hombro, float lado) {
        escala *= 0.8F;   // más chicas: tapaban mucho la pantalla
        float alto = mira * escala / 16F;
        // sin apuntar: abajo a la derecha, donde Minecraft pone las cosas en la mano (no a media pantalla)
        d.escalaMano(escala).enMano(hombro ? 0.27F : 0.3F, -alto - (hombro ? 0.16F : 0.2F), hombro ? -0.72F : -0.64F).apuntando(lado, -alto,
                hombro ? -0.62F : -0.5F);
    }

    static {
        enMano(TIRACHINAS, 10.0F, 0.55F, false);
        enMano(ARCO, 9.2F, 0.45F, false);
        enMano(BALLESTA, 5.9F, 0.45F, false);
        enMano(PISTOLA, 7.4F, 0.55F, false);
        enMano(REVOLVER, 7.3F, 0.5F, false);
        enMano(ESCOPETA_DOBLE, 6.5F, 0.45F, false);
        enMano(SUBFUSIL, 7.0F, 0.45F, false);
        enMano(ESCOPETA_BOMBA, 6.6F, 0.45F, false);
        enMano(RIFLE_PALANCA, 7.1F, 0.45F, false);
        enMano(FUSIL, 7.2F, 0.45F, false);
        enMano(FRANCOTIRADOR, 9.0F, 0.42F, false);
        enMano(LANZAPAPAS, 7.2F, 0.42F, true);
        enMano(LANZAGRANADAS, 10.6F, 0.45F, false);
        enMano(AMETRALLADORA, 8.2F, 0.42F, true);
        enMano(LANZACOHETES, 8.8F, 0.42F, true);
        LANZACOHETES.apuntando(0F, -8.8F * 0.42F * 0.8F / 16F, -0.95F);   // más adelante: el tubo largo no tapa la vista
        // la resortera: al apuntar se acerca un poco al centro pero se queda abajo (la mano que estira la liga tapaba la vista)
        TIRACHINAS.apuntando(0.16F, -10F * 0.55F * 0.8F / 16F - 0.17F, -0.62F);
    }

    /** Todas, en orden de desbloqueo. */
    public static final List<ArmaDef> TODAS = List.of(TIRACHINAS, ARCO, BALLESTA, PISTOLA, REVOLVER, ESCOPETA_DOBLE, SUBFUSIL, ESCOPETA_BOMBA,
            RIFLE_PALANCA, FUSIL, FRANCOTIRADOR, LANZAPAPAS, LANZAGRANADAS, AMETRALLADORA, LANZACOHETES);
    /** Precio de cada una (monedas), en el mismo orden. La primera es gratis. */
    /** (Caras a propósito: así mejorar el arma que ya tienes es buena opción antes de comprar la siguiente.) */
    public static final int[] PRECIOS = {0, 120, 300, 480, 750, 1050, 1450, 1950, 2550, 3250, 4200, 5200, 6500, 8200, 10500};

    public static int indice(ArmaDef d) {
        return TODAS.indexOf(d);
    }

    public static ArmaDef porNombre(String n) {
        for (ArmaDef d : TODAS) {
            if (d.id.getPath().equals(n)) {
                return d;
            }
        }
        return null;
    }

    /** Para cargar la clase a tiempo (antes de registrar los objetos). */
    public static void init() {
    }
}
