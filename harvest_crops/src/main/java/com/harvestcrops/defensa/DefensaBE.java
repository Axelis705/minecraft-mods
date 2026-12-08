package com.harvestcrops.defensa;

import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * Una defensa puesta: de quién es (las monedas de lo que derriba son suyas), cuándo disparó por última vez y hacia dónde (para que en
 * el cliente gire y dé el culatazo). En el cliente guarda también el giro que se ve (se acerca suave al objetivo).
 */
public class DefensaBE extends CoreBlockEntity {
    public UUID dueno;
    /** Tiempo del mundo del último disparo y hacia dónde (grados). */
    public long disparo = -1;
    /** (Espantapájaros) Oleadas que ha aguantado: a las 3 se desbarata. */
    public int usos;
    public float giroDisparo, alturaDisparo;
    /** (Cliente) Lo que se ve. */
    public float giro, giroAntes, altura, alturaAntes;
    public long visto = -1;

    public DefensaBE(BlockPos pos, BlockState state) {
        super(ModRegistry.DEFENSA_BE.get(), pos, state);
    }

    public Defensa tipo() {
        return getBlockState().getBlock() instanceof DefensaBlock b ? b.tipo : Defensa.RESORTERA;
    }

    /** (Servidor) Disparó hacia esos grados. */
    public void disparo(float giro, float altura) {
        if (level != null) {
            disparo = level.getGameTime();
            giroDisparo = giro;
            alturaDisparo = altura;
            changed();
        }
    }

    @Override
    protected void writeData(CompoundTag tag) {
        if (dueno != null) {
            tag.putString("dueno", dueno.toString());
        }
        tag.putLong("disparo", disparo);
        tag.putFloat("giro", giroDisparo);
        tag.putFloat("altura", alturaDisparo);
        tag.putInt("usos", usos);
    }

    @Override
    protected void readData(CompoundTag tag) {
        String d = Nbt.s(tag, "dueno");
        try {
            dueno = d.isEmpty() ? null : UUID.fromString(d);
        } catch (IllegalArgumentException ex) {
            dueno = null;
        }
        disparo = Nbt.has(tag, "disparo") ? Nbt.l(tag, "disparo") : -1;
        usos = Nbt.i(tag, "usos");
        giroDisparo = Nbt.f(tag, "giro");
        alturaDisparo = Nbt.f(tag, "altura");
    }
}
