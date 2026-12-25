package com.endupdate.objeto;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import com.axeliscore.item.CoreItem;
import com.endupdate.dragon.Efecto;
import com.endupdate.dragon.Variante;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * El Colmillo del Guardián: un espadón con los poderes del dragón. Un clic derecho rápido lo clava y brota una hilera de cristales hacia
 * adelante; mantenerlo apretado junta una estrella en la hoja y al soltarlo estalla alrededor. Con el corazón de una variante (mesa de
 * herrería) los cristales se vuelven fuego, hielo o rayos.
 */
public class ColmilloItem extends CoreItem {
    /** Ticks para que la estrella esté lista, y cuánto descansa después de cada poder. */
    public static final int CARGA = 24, DESCANSA_CORTO = 50, DESCANSA_LARGO = 240;
    public static final double DANO = 11, RAPIDEZ = 1.3;
    private static final float DANO_ESPINAS = 9, DANO_ESTRELLA = 22, RADIO = 10;
    public final Variante variante;

    public ColmilloItem(Properties p, Variante v) {
        //#if MC >= 26.1
        //$$ super(p.enchantable(15).attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
        //$$         .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DANO - 1, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
        //$$         .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, RAPIDEZ - 4, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
        //$$         .build()));
        //#else
        super(p);
        //#endif
        this.variante = v;
    }

    //#if MC < 26.1
    private static final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> GOLPE = com.google.common.collect.ImmutableMultimap.of(
            Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", DANO - 1, AttributeModifier.Operation.ADDITION),
            Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", RAPIDEZ - 4, AttributeModifier.Operation.ADDITION));

    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot s) {
        return s == net.minecraft.world.entity.EquipmentSlot.MAINHAND ? GOLPE : super.getDefaultAttributeModifiers(s);
    }

    @Override
    public boolean isEnchantable(ItemStack st) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack st, net.minecraft.world.item.enchantment.Enchantment e) {
        return e.category == net.minecraft.world.item.enchantment.EnchantmentCategory.WEAPON;
    }
    //#endif

    // ------------------------------------------------------------------ cómo se mueve en la mano

    /** Un espadón pesa: se echa atrás, cruza la pantalla y vuelve por abajo. (segundos, x, y, z, gx, gy, gz) */
    private static final float[][] TAJO = {{0, 0, 0, 0, 0, 0, 0}, {0.05F, 0.04F, 0.10F, 0.03F, 16, 0, -16}, {0.14F, -0.26F, 0.16F, -0.16F, -34, 14, 42},
            {0.21F, -0.56F, 0.08F, -0.18F, -50, 26, 74}, {0.33F, -0.60F, -0.16F, -0.08F, -52, 24, 78}, {0.42F, -0.30F, -0.34F, 0, -30, 10, 40}, {0.68F, 0, 0, 0, 0, 0, 0}};
    /** Lo levanta por encima del hombro mientras junta la estrella (momento en ticks). */
    private static final float[][] LEVANTA = {{0, 0, 0, 0, 0, 0, 0}, {5, -0.08F, 0.18F, 0, 16, 0, 12}, {14, -0.28F, 0.38F, -0.08F, 34, 0, 32}, {24, -0.33F, 0.43F, -0.07F, 42, 0, 38}};
    /** Lo clava: con todo (estrella) o de un golpe corto (hilera); en segundos desde que se suelta. */
    private static final float[][] CLAVA = {{0, 0, 0, 0, 0, 0, 0}, {0.10F, -0.30F, 0.08F, -0.30F, -52, 6, 20}, {0.18F, -0.30F, -0.10F, -0.28F, -86, 0, 8}, {0.44F, -0.30F, -0.12F, -0.27F, -84, 0, 8}, {0.85F, 0, 0, 0, 0, 0, 0}};
    private static final float[][] PINCHA = {{0, 0, 0, 0, 0, 0, 0}, {0.08F, -0.16F, 0.0F, -0.24F, -54, 4, 14}, {0.22F, -0.16F, -0.03F, -0.23F, -52, 4, 13}, {0.48F, 0, 0, 0, 0, 0, 0}};

    @Override
    public boolean empunar(ItemStack st, com.axeliscore.item.Empunadura e) {
        e.y += (float) Math.sin(e.tiempo * 1.7F) * 0.004F;
        if (e.pegado < 1.2F || e.soltado < 1.2F || e.uso >= 0) {
            e.baja = 0;                     // su golpe ya trae su regreso: no se esconde mientras se recarga
        }
        if (e.uso >= 0) {
            float k = Math.min(1, e.uso / CARGA);
            e.poses(LEVANTA, e.uso, 1).tiembla(k >= 1 ? 0.0045F : k * k * 0.003F);
            return true;
        }
        boolean fuerte = e.cargo >= CARGA;
        if (e.soltado < (fuerte ? 0.85F : 0.48F)) {
            // sale de donde lo tenía levantado
            e.poses(LEVANTA, e.cargo, Math.max(0, 1 - e.soltado / 0.09F)).poses(fuerte ? CLAVA : PINCHA, e.soltado, 1);
            if (fuerte && e.soltado > 0.14F && e.soltado < 0.40F) {
                e.tiembla(0.006F * (0.40F - e.soltado) / 0.26F);
            }
            return true;
        }
        if (e.pegado < 0.68F) {
            e.poses(TAJO, e.pegado, 1);
        }
        return true;
    }

    // ------------------------------------------------------------------ usarlo

    @Override
    protected boolean onUse(Level l, Player p, InteractionHand mano) {
        p.startUsingItem(mano);
        return true;
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ public net.minecraft.world.item.ItemUseAnimation getUseAnimation(ItemStack st) {
    //$$     return net.minecraft.world.item.ItemUseAnimation.TRIDENT;
    //$$ }
    //$$
    //$$ @Override
    //$$ public int getUseDuration(ItemStack st, LivingEntity e) {
    //$$     return 72000;
    //$$ }
    //$$
    //$$ @Override
    //$$ public boolean releaseUsing(ItemStack st, Level l, LivingEntity e, int queda) {
    //$$     soltar(l, e, 72000 - queda);
    //$$     return true;
    //$$ }
    //#else
    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack st) {
        return net.minecraft.world.item.UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(ItemStack st) {
        return 72000;
    }

    @Override
    public void releaseUsing(ItemStack st, Level l, LivingEntity e, int queda) {
        soltar(l, e, 72000 - queda);
    }
    //#endif

    @Override
    public void onUseTick(Level l, LivingEntity e, ItemStack st, int queda) {
        int t = 72000 - queda;
        if (l instanceof ServerLevel s) {
            if (t == 7) {
                Combate.sonido(s, e.position(), "end_update:rayo.carga", 0.9F, 1.35F);
            } else if (t == CARGA) {
                Combate.sonido(s, e.position(), "end_update:cristal.brota", 1F, 1.6F);
                chispas(s, e, new Vec3(e.getX(), e.getY() + 2.3, e.getZ()), 18, new Vec3(0.2, 0.2, 0.2), 0.12);
            }
            if (t > 7 && t % 2 == 0) {
                // lo de alrededor se va hacia la hoja
                double a = e.getRandom().nextDouble() * 6.28, r = 2.2;
                Vec3 q = e.position().add(Math.cos(a) * r, 1.0 + e.getRandom().nextDouble() * 1.8, Math.sin(a) * r), v = e.position().add(0, 2.3, 0).subtract(q).scale(0.12);
                chispas(s, e, q, 0, v, 1);
            }
        }
    }

    /** Las ven los demás: a quien lo carga le taparían la pantalla (él tiene el arco de la mira y su hoja). */
    private static void chispas(ServerLevel l, LivingEntity e, Vec3 p, int n, Vec3 v, double rapidez) {
        for (ServerPlayer o : l.players()) {
            if (o != e) {
                l.sendParticles(o, net.minecraft.core.particles.ParticleTypes.END_ROD, false,
                        //#if MC >= 26.1
                        //$$ false,
                        //#endif
                        p.x, p.y, p.z, n, v.x, v.y, v.z, rapidez);
            }
        }
    }

    private void soltar(Level l, LivingEntity e, int t) {
        if (!(l instanceof ServerLevel s) || !(e instanceof ServerPlayer p)) {
            return;
        }
        boolean fuerte = t >= CARGA;
        int descansa = fuerte ? DESCANSA_LARGO : DESCANSA_CORTO;
        //#if MC >= 26.1
        //$$ p.getCooldowns().addCooldown(new ItemStack(this), descansa);
        //$$ p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        //#else
        p.getCooldowns().addCooldown(this, descansa);
        p.swing(InteractionHand.MAIN_HAND, true);
        //#endif
        if (fuerte) {
            estrella(s, p);
        } else {
            espinas(s, p);
        }
    }

    private void espinas(ServerLevel l, ServerPlayer p) {
        Vec3 d = Combate.adelante(p.getYRot());
        Set<UUID> ya = new HashSet<>();
        Combate.sonido(l, p.position(), "end_update:dragon.pisoton", 1.2F, 1.5F);
        double y = p.getY();
        for (int i = 0; i < 9; i++) {
            Vec3 q = Combate.alSuelo(l, new Vec3(p.getX() + d.x * (2 + i * 1.75), y + 2.2, p.getZ() + d.z * (2 + i * 1.75)));
            if (Math.abs(q.y - y) > 3.2) {
                break;                      // un acantilado o una pared: hasta ahí llega
            }
            y = q.y;
            Efecto.deJugador(p, variante, variante == Variante.NORMAL ? Efecto.ESPINA : Efecto.COLUMNA, q, 2 + i * 2, variante == Variante.TORMENTA ? 14 : variante == Variante.BRASA ? 4.5F : 2.4F + i * 0.12F,
                    1.9F, DANO_ESPINAS, ya);
        }
        Fx.shake(p, 0.35F, 8);
    }

    private void estrella(ServerLevel l, ServerPlayer p) {
        Vec3 c = p.position();
        Set<UUID> ya = new HashSet<>();
        Efecto.deJugador(p, variante, Efecto.ESTALLIDO, c.add(0, 1.1, 0), 0, RADIO, RADIO, DANO_ESTRELLA, ya);
        Combate.sonido(l, c, "end_update:nova.estalla", 1.6F, 1.35F);
        Fx.shakeNear(p, 20, 0.9F, 22);
        int n = variante == Variante.NORMAL ? 0 : 10;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, r = i % 2 == 0 ? 4.2 : 7.6;
            Vec3 q = Combate.alSuelo(l, c.add(Math.cos(a) * r, 2.2, Math.sin(a) * r));
            if (variante == Variante.BRASA && i % 2 == 0) {
                Efecto.deJugador(p, variante, Efecto.FUEGO, q, 90, 2F, 2F, 3, null);
            }
            Efecto.deJugador(p, variante, Efecto.COLUMNA, q, 4 + (i % 3) * 3, variante == Variante.TORMENTA ? 22 : 4, 1.9F, DANO_ESPINAS, new HashSet<>());
        }
    }

    // ------------------------------------------------------------------ su cuadro

    @Override
    public com.axeliscore.ui.InfoCard card(ItemStack st, boolean detalle) {
        String f = variante == Variante.NORMAL ? "" : "." + variante.id;
        return new com.axeliscore.ui.InfoCard(st.getHoverName()).axelis().icon(st).color(0xFF000000 | variante.fuerte).subtitle(Component.translatable("end_update.colmillo.tipo"))
                .bar(Component.translatable("end_update.colmillo.dano"), (float) DANO / 16, com.axeliscore.ui.Axelis.ORO, String.valueOf((int) DANO))
                .bar(Component.translatable("end_update.colmillo.rapidez"), (float) RAPIDEZ / 4, com.axeliscore.ui.Axelis.BLANCO, String.valueOf(RAPIDEZ))
                .pair(Component.translatable("end_update.colmillo.clic"), Component.translatable("end_update.colmillo.espinas" + f))
                .pair(Component.translatable("end_update.colmillo.manten"), Component.translatable("end_update.colmillo.estrella" + f));
    }
}
