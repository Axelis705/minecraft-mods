package com.axeliscore.character;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Enemigo;
import com.axeliscore.combat.Moldes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * El enemigo de muestra (la receta de los enemigos comunes de un mod nuevo): un lobo de la noche con brasas de cristal. Pelea como
 * los jefes pero en chico: muerde en abanico de cerca y brinca sobre el jugador de lejos; los dos ataques avisan en el suelo y se
 * esquivan. Es el modelo de la {@link Bestia} con otra textura ({@code herramientas/criaturas.py}, {@code acechador()}).
 */
public class Acechador extends Enemigo {
    private static final List<Ataque> ATAQUES = List.of(
            Moldes.cono("mordida", "attack", 14, 7, 2.8F, 110, 4F).distancia(0, 2.6F).peso(3).espera(20).despues(18),
            // el brinco es su ataque fuerte: ese sí se marca (ejemplo de marca(true) en un solo ataque)
            Moldes.salto("brinco", "attack", 22, 2, 12, 2.2F, 5F).distancia(4, 9).peso(2).espera(80).despues(25).marca(true));

    public Acechador(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected List<Ataque> ataques() {
        return ATAQUES;
    }

    @Override
    protected float caminar() {
        return 1.15F;
    }

    @Override
    protected double alcanceCaminar() {
        return 1.8;
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        var act = h.animator().get("action");
        if (deathTime <= 0 && (act == null || !act.playing())) {
            axLook(h, pose, pt, "head", "neck", 0.65F);
        }
    }
}
