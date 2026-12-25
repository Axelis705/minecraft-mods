package com.axeliscore.vestir;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Un objeto que, puesto en su espacio de armadura (casco, peto, pantalón o botas), se ve con una prenda del {@link Vestuario} en vez de una
 * armadura de Minecraft: un modelo de Blockbench que sigue al cuerpo, con sus animaciones y lo que le brille. No hay que mandar nada desde
 * el servidor: cada cliente ve lo que lleva puesto cada quien. La prenda se registra igual que las demás
 * ({@link com.axeliscore.vestir.client.VestuarioCliente#registrar}).
 */
public interface SeViste {
    /** Con qué prenda se ve (null = no se ve nada). */
    ResourceLocation prenda(ItemStack st);
}
