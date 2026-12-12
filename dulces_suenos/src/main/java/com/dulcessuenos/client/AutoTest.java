package com.dulcessuenos.client;

import com.dulcessuenos.Bostezo;
import com.dulcessuenos.Cama;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static com.dulcessuenos.client.Fotos.check;
import static com.dulcessuenos.client.Fotos.cmd;
import static com.dulcessuenos.client.Fotos.foto;
import static com.dulcessuenos.client.Fotos.fotoSinHud;
import static com.dulcessuenos.client.Fotos.hasta;
import static com.dulcessuenos.client.Fotos.paso;
import static com.dulcessuenos.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static final BlockPos CABEZA = new BlockPos(0, Y, -4), PIE = new BlockPos(0, Y, -3);
    private static int bostezosAntes;

    private static void clic(BlockPos pos, Direction cara) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 v = Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(v, cara, pos, false));
    }

    /** Con {@code false}, dormir no hace de día (101 %): así hay tiempo de ver las ovejas; con {@code true}, amanece. */
    private static void amanecer(boolean si) {
        srv((l, p) -> {
            //#if MC >= 26.3
            //$$ l.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.PLAYERS_SLEEPING_PERCENTAGE, si ? 100 : 101, l.getServer());
            //#else
            l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE).set(si ? 100 : 101, l.getServer());
            //#endif
        });
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2000, () -> {
            Fotos.reglas(true); // el día corre: al dormir amanece
            cmd("weather clear");
            cmd("time set 14000");
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -3 " + (Y - 1) + " -7 3 " + (Y - 1) + " 1 oak_planks");
            cmd("setblock 0 " + Y + " -4 blue_bed[facing=north,part=head]");
            cmd("setblock 0 " + Y + " -3 blue_bed[facing=north,part=foot]");
            cmd("tp @p 1.5 " + Y + " -2.5 160 30");
            amanecer(false);
        });
        paso("acostarse", 1400, () -> clic(PIE, Direction.UP));
        foto("01_ovejas", 1100, () -> {
            Fotos.limpiarChat();
            Fotos.limpiarAviso(); // (con el 101 % Minecraft avisa que la noche no se puede saltar)
        });
        hasta("dos ovejas", 9000, () -> Ovejas.contadas() >= 2);
        foto("02_ovejas_contando", 200, Fotos::limpiarChat);
        paso("revisar ovejas", 200, () -> check(Ovejas.contadas() >= 2, "se contaron ovejas (" + Ovejas.contadas() + ")"));
        // al dormirse se hace de día y el jugador se levanta solo
        paso("amanecer", 200, () -> amanecer(true));
        paso("despertar", 5000, () -> {
        });
        paso("revisar cama", 300, () -> srv((l, p) -> check(Cama.revuelta(l, CABEZA), "la cama quedó revuelta al despertar")));
        fotoSinHud("03_cama_revuelta", 1500, () -> cmd("tp @p 1.6 " + Y + " -1.2 150 40"));
        fotoSinHud("04_cama_revuelta_cerca", 1200, () -> cmd("tp @p 0.5 " + (Y + 1) + " -1.0 180 55"));
        paso("agacharse", 800, () -> mc.options.keyShift.setDown(true));
        paso("tender", 900, () -> clic(PIE, Direction.UP));
        paso("pararse", 400, () -> mc.options.keyShift.setDown(false));
        foto("05_cama_tendida", 800, Fotos::limpiarChat);
        paso("revisar tendida", 300, () -> srv((l, p) -> {
            check(!Cama.revuelta(l, CABEZA), "las sábanas se quitaron");
            check(p != null && !p.getActiveEffects().isEmpty(), "quedó bien descansado (efectos)");
        }));
        // la cama tendida, con volumen: la almohada esponjada y la cobija que cuelga por los lados y se dobla a los pies
        fotoSinHud("05b_cama_bonita", 900, () -> cmd("tp @p 2.0 " + Y + " -1.6 142 24"));
        fotoSinHud("05c_cama_bonita_pies", 900, () -> cmd("tp @p 0.5 " + Y + " -0.4 180 38"));
        // bostezo contagioso: bostezas tú y, al ratito, al aldeano de enfrente se le pega (se le ve el vaho)
        paso("noche", 1500, () -> {
            cmd("time set 15000");
            cmd("tp @p 0.5 " + Y + " 4.5 180 6");
            cmd("setblock -1 " + Y + " 2 lantern");
            cmd("setblock 2 " + Y + " 3 lantern");
            cmd("summon villager 0.5 " + Y + " 2.3 {NoAI:1b,Rotation:[0f,0f]}");
        });
        // (la cámara casi de lado: de frente o de tres cuartos, el vaho del bostezo le tapaba la cara al aldeano)
        paso("bostezar", 300, () -> {
            Bostezo.siempreContagia = true;
            bostezosAntes = Bostezo.cuenta;
            cmd("tp @p 3.3 " + Y + " 3.3 110 3");
            cmd("execute as @p at @p run dulces_suenos bostezar");
        });
        hasta("se le pega al aldeano", 8000, () -> Bostezo.cuenta >= bostezosAntes + 2);
        fotoSinHud("06_bostezo", 0, () -> {
        });
        paso("revisar bostezo", 200, () -> {
            Bostezo.siempreContagia = false;
            check(Bostezo.cuenta >= bostezosAntes + 2, "el bostezo se le pegó al aldeano (" + (Bostezo.cuenta - bostezosAntes) + ")");
        });
        Fotos.fin();
    }
}
