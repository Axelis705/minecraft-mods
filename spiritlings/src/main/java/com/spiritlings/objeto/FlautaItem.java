package com.spiritlings.objeto;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Efectos;
import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Plat;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.espiritu.Espiritus;
import com.spiritlings.espiritu.Habilidades;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La flauta de espíritu: así le das órdenes a tu compañero.
 * <ul>
 * <li>Clic derecho: cambia lo que hace (seguirte → quedarse quieto aquí → pasear por aquí → seguirte).</li>
 * <li>Agachado + clic derecho: cambia su actitud (pacífico → defensivo → agresivo).</li>
 * <li>Apuntando a una criatura (hasta 24 bloques) + clic derecho: ¡a ese! (aunque sea pacífico).</li>
 * <li>Si está guardado, la flauta lo llama.</li>
 * </ul>
 */
public class FlautaItem extends CoreItem {
    /** (Pruebas) Cuántas órdenes se han dado con la flauta. */
    public static int ordenes;

    public FlautaItem(Properties props) {
        super(props);
    }

    @Override
    protected boolean onUse(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) {
            return true;
        }
        ServerLevel l = (ServerLevel) level;
        Espiritin ent = Espiritus.afuera(p);
        if (ent == null) {
            // guardado: la flauta lo llama
            String id = Espiritus.activoId(p);
            if (id != null && Espiritus.desmayado(p, id)) {
                Plat.msg(p, Component.translatable("spiritlings.desmayado.espera", Espiritus.nombre(p, id), Espiritus.desmayoFalta(p, id)), true);
                return true;
            }
            tocar(l, p, 1.0F);
            Espiritus.alternar(p);
            return true;
        }
        if (ent.evolucionando() || ent.desmayado()) {
            return true;
        }
        LivingEntity blanco = apuntado(p, ent);
        if (blanco != null) {
            ent.atacar(blanco);
            tocar(l, p, 1.6F);
            Efectos.lanzar(l, Spiritlings.MODID + ":golpe_" + ent.elemento().id, blanco.position().add(0, blanco.getBbHeight() + 0.3, 0));
            Plat.efecto(blanco, "minecraft:glowing", 60, 0);
            Plat.msg(p, Component.translatable("spiritlings.orden.ataca", ent.getName(), blanco.getName()).withStyle(ChatFormatting.RED), true);
        } else if (p.isShiftKeyDown()) {
            int a = (ent.actitud() + 1) % 3;
            ent.ordenes(ent.orden(), a, ent.position());
            tocar(l, p, a == Espiritin.PACIFICO ? 0.7F : a == Espiritin.DEFENSIVO ? 1.0F : 1.3F);
            Plat.msg(p, Component.translatable("spiritlings.actitud", ent.getName(), Component.translatable("spiritlings.actitud." + a)
                    .withStyle(a == Espiritin.AGRESIVO ? ChatFormatting.RED : a == Espiritin.PACIFICO ? ChatFormatting.AQUA : ChatFormatting.GOLD)), true);
            ent.playAction(a == Espiritin.AGRESIVO ? "lanzar" : a == Espiritin.PACIFICO ? "sentado" : "curioso");
            Espiritus.ordenGuardada(p, ent);
        } else {
            int o = (ent.orden() + 1) % 3;
            ent.ordenes(o, ent.actitud(), ent.position());
            tocar(l, p, o == Espiritin.SIGUE ? 1.2F : o == Espiritin.QUIETO ? 0.8F : 1.0F);
            Plat.msg(p, Component.translatable("spiritlings.orden", ent.getName(), Component.translatable("spiritlings.orden." + o)
                    .withStyle(ChatFormatting.GOLD)), true);
            ent.playAction(o == Espiritin.QUIETO ? "curioso" : "happy");
            Espiritus.voz(ent, 1.1F);
            Espiritus.ordenGuardada(p, ent);
        }
        Espiritus.logro(p, "flauta");
        ordenes++;
        return true;
    }

    /** La notita de la flauta y unas notas musicales. */
    private static void tocar(ServerLevel l, ServerPlayer p, float tono) {
        Combate.sonido(l, p.position(), "minecraft:block.note_block.flute", 1F, tono);
        Combate.particulas(l, "note", p.getEyePosition().add(p.getLookAngle().scale(0.6)), 3, 0.2, 0.2, 0.2, 0.5);
    }

    /** La criatura a la que apunta (hasta 24 bloques, que se vea), o null. */
    private static LivingEntity apuntado(ServerPlayer p, Espiritin ent) {
        Vec3 ojo = p.getEyePosition(), hasta = ojo.add(p.getLookAngle().scale(24));
        LivingEntity mejor = null;
        double mejorD = Double.MAX_VALUE;
        for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(ojo, hasta).inflate(1.5),
                x -> x != p && x != ent && x.isAlive() && Habilidades.puedeDanar(ent, x, x))) {
            var golpe = x.getBoundingBox().inflate(0.4).clip(ojo, hasta);
            if (golpe.isPresent() && p.hasLineOfSight(x)) {
                double d = golpe.get().distanceToSqr(ojo);
                if (d < mejorD) {
                    mejorD = d;
                    mejor = x;
                }
            }
        }
        return mejor;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.spiritlings.flauta.ayuda1").withStyle(ChatFormatting.GRAY));
        add.accept(Component.translatable("item.spiritlings.flauta.ayuda2").withStyle(ChatFormatting.GRAY));
        add.accept(Component.translatable("item.spiritlings.flauta.ayuda3").withStyle(ChatFormatting.GRAY));
    }
}
