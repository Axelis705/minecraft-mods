package com.renacer;

import com.mojang.authlib.GameProfile;
import com.renacer.altar.AltarTile;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.UUID;

/**
 * Herramientas de prueba para los administradores (las usa la prueba con fotos): un alma de muestra con su cuerpo y un rescatista de
 * mentira que lleva la reliquia de alguien a un altar.
 */
public final class Herramientas {
    private Herramientas() {
    }

    public static final UUID DEMO = UUID.fromString("00000000-0000-4000-8000-0000000de0de");
    public static final UUID RESCATISTA = UUID.fromString("00000000-0000-4000-8000-00000000cafe");

    /** Un alma de muestra ("Alma_Demo") que muere en {@code pos}: deja su cuerpo con la reliquia y la misión es de todos. */
    public static boolean cuerpo(ServerWorld w, BlockPos pos) {
        return cuerpo(w, pos, "");
    }

    /** Igual, con la piel que se le pase (la propiedad "textures"; vacía = la de siempre). */
    public static boolean cuerpo(ServerWorld w, BlockPos pos, String piel) {
        Almas.get(w.getServer()).almas.remove(DEMO);
        FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(DEMO, "Alma_Demo"));
        fp.getGameProfile().getProperties().removeAll("textures");
        if (piel != null && !piel.isEmpty()) {
            fp.getGameProfile().getProperties().put("textures", new com.mojang.authlib.properties.Property("textures", piel));
        }
        fp.setGameMode(GameType.SURVIVAL);
        fp.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 30F, 0F);
        fp.inventory.clearContent();
        fp.inventory.add(new ItemStack(Items.IRON_SWORD));
        fp.inventory.add(new ItemStack(Items.BREAD, 12));
        return Muerte.morir(fp) != null;
    }

    /** Un rescatista de mentira saca la reliquia del cuerpo de {@code nombre} y la pone en el altar de {@code altar} (lo pone si no hay). */
    public static String rescatar(ServerWorld w, String nombre, BlockPos altar) {
        Almas almas = Almas.get(w.getServer());
        Alma a = almas.porNombre(nombre);
        if (a == null) {
            return "no hay alma de " + nombre;
        }
        FakePlayer r = FakePlayerFactory.get(w, new GameProfile(RESCATISTA, "Rescatista"));
        r.setGameMode(GameType.SURVIVAL);
        r.inventory.clearContent();
        if (a.estado == Alma.CUERPO) {
            ServerWorld cw = Muerte.mundo(w.getServer(), a.dim);
            Entity c = cw == null || a.cuerpo == null ? null : cw.getEntity(a.cuerpo);
            if (!(c instanceof CuerpoEntity)) {
                return "su cuerpo no está cargado";
            }
            Muerte.sacarReliquia(r, (CuerpoEntity) c);
        } else {
            r.inventory.add(ReliquiaItem.crear(a.id, a.nombre));
        }
        if (!(w.getBlockEntity(altar) instanceof AltarTile)) {
            w.setBlockAndUpdate(altar, Registros.ALTAR.get().defaultBlockState());
        }
        TileEntity te = w.getBlockEntity(altar);
        ItemStack st = ItemStack.EMPTY;
        for (int i = 0; i < r.inventory.getContainerSize(); i++) {
            if (ReliquiaItem.esReliquia(r.inventory.getItem(i))) {
                st = r.inventory.getItem(i);
            }
        }
        if (!(te instanceof AltarTile) || st.isEmpty()) {
            return "no se pudo";
        }
        Muerte.usarAltar(r, (AltarTile) te, st);
        return "ok";
    }
}
