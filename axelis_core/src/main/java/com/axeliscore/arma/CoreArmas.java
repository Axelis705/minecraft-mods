package com.axeliscore.arma;

import com.axeliscore.AxelisCore;

/**
 * El arma de muestra del Core (solo con los ejemplos prendidos): la ballesta de cristal. Es la receta de un arma para un mod nuevo:
 * el modelo sale de {@code herramientas/armas.py} (cuerpo, cuerda, munición y manos), aquí van sus números, y el objeto se registra
 * en {@code registry/CoreItems}. Como el mod tiene el estilo Axelis, la mira, las balas y la recarga salen solas con ese estilo.
 */
public final class CoreArmas {
    public static final ArmaDef BALLESTA_CRISTAL = Armas.registrar(new ArmaDef(AxelisCore.MODID, "ballesta_cristal")
            .agarre(ArmaDef.Agarre.RIFLE).dano(9).cadencia(10).cargador(1).recarga(26, ArmaDef.Recarga.TENSAR)
            .proyectil(AxelisCore.MODID + ":fragmento", 2.8F).dispersion(0.8F, 0.15F).retroceso(2.2F, 0.35F).zoom(0.8F, false)
            .sonidos("minecraft:item.crossbow.shoot", "minecraft:item.crossbow.loading_middle")
            .sonidosRecarga("minecraft:item.crossbow.loading_end", "").fogonazo(0).casquillos(false).rastro(0).humo(false)
            .culatazo(0.06F, 3.5F).sonidoImpacto("minecraft:entity.arrow.hit_player"));

    private CoreArmas() {
    }
}
