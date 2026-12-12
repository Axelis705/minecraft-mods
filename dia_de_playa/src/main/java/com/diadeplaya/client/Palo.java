package com.diadeplaya.client;

import com.diadeplaya.Config;
import com.diadeplaya.Dibujo;
import com.diadeplaya.Red;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * (Cliente) El palo que dibuja: mientras mantienes clic derecho sobre la arena, cada tick se manda el tramo de donde estaba la punta a
 * donde está ahora (en pixeles de 1/16 de bloque). Solo mientras el botón está apretado de verdad: al soltarlo, la raya termina.
 */
public final class Palo {
    private static boolean activo;
    private static int y, lx, lz;
    /** Para la prueba con fotos: dibujar como si se mantuviera el clic. */
    static boolean forzar;

    private Palo() {
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        boolean apretado = forzar || mc.options.keyUse.isDown();
        if (p == null || mc.level == null || Cliente.pantalla() != null || !apretado || !Config.dibujos || p.isShiftKeyDown()
                || !p.getMainHandItem().is(Items.STICK) || !(mc.hitResult instanceof BlockHitResult bh) || bh.getType() != HitResult.Type.BLOCK
                || bh.getDirection() != Direction.UP || !Dibujo.puede(mc.level, bh.getBlockPos())) {
            activo = false;
            return;
        }
        int by = bh.getBlockPos().getY();
        int px = (int) Math.floor(bh.getLocation().x * 16), pz = (int) Math.floor(bh.getLocation().z * 16);
        if (!activo || by != y || Math.max(Math.abs(px - lx), Math.abs(pz - lz)) > 64) {
            Red.NET.toServer(new Red.Trazo(by, px, pz, px, pz));
        } else if (px != lx || pz != lz) {
            Red.NET.toServer(new Red.Trazo(by, lx, lz, px, pz));
        }
        activo = true;
        y = by;
        lx = px;
        lz = pz;
    }
}
