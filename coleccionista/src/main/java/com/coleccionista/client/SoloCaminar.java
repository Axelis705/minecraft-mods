package com.coleccionista.client;

import com.axeliscore.forma.client.FormasCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;

import java.util.UUID;

/**
 * (Cliente) Las piezas vivas corren, pero <b>poquito</b>.
 * <ul>
 *     <li>(6-dic, Axelis: "quiero que quites el que puedan correr, solamente caminar") se quitó correr del todo.</li>
 *     <li>(9-dic, Axelis: "sí déjales el botón de correr, pero nada más poquito; que se sienta que avanzas más, pero no como en Minecraft
 *     normal") la tecla de correr vuelve a servir, pero en vez de +30 % de velocidad da como +15 %, y el brinco corriendo empuja la mitad
 *     de lo normal.</li>
 * </ul>
 * El organizador, quien está transformado (Cascabel) y los fantasmas corren normal. Con {@code /evento correr si} todos corren normal.
 * <p>Se hace en el cliente (el movimiento del jugador lo calcula su propio juego): mientras corre, su velocidad lleva un modificador que
 * le quita una parte de lo que suma correr; al brincar corriendo se le quita parte del empujón.
 */
public final class SoloCaminar {
    private static final UUID FRENO = UUID.fromString("8b8d2f60-3c1f-4c4e-9a52-6a4c2c1b7a31");
    /** (1 + 0.30) * (1 - FRENO) = 1.15: correr da 15 % más que caminar (en Minecraft normal, 30 %). */
    public static final double FRENO_CORRER = 0.115;
    private static final AttributeModifier MOD = new AttributeModifier(FRENO, "coleccionista: correr poquito", -FRENO_CORRER,
            AttributeModifier.Operation.MULTIPLY_TOTAL);

    private SoloCaminar() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(SoloCaminar::movimiento);
        MinecraftForge.EVENT_BUS.addListener(SoloCaminar::brinco);
    }

    /** ¿Soy una pieza viva del evento, sin transformar, y solo se puede correr poquito? */
    public static boolean aplica() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && EventoCliente.activo() && !EventoCliente.correr() && EventoCliente.vivo(EventoCliente.yo())
                && !FormasCliente.transformado(mc.player);
    }

    private static void movimiento(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getEntity() != mc.player) {
            return;
        }
        AttributeInstance at = mc.player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (at == null) {
            return;
        }
        boolean frenar = aplica() && mc.player.isSprinting();
        boolean tiene = at.getModifier(FRENO) != null;
        if (frenar && !tiene) {
            at.addTransientModifier(MOD);
        } else if (!frenar && tiene) {
            at.removeModifier(FRENO);
        }
    }

    /** El brinco corriendo: Minecraft empuja 0.2 hacia adelante; aquí se le quita la mitad. */
    private static void brinco(LivingEvent.LivingJumpEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getEntity() != mc.player || !mc.player.isSprinting() || !aplica()) {
            return;
        }
        float f = mc.player.getYRot() * ((float) Math.PI / 180F);
        Vec3 v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(v.x + Math.sin(f) * 0.1, v.y, v.z - Math.cos(f) * 0.1);
    }
}
