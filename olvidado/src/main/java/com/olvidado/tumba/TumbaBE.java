package com.olvidado.tumba;

import com.olvidado.Registro;
import com.olvidado.plat.BE;
import com.olvidado.plat.Nbt;
import com.olvidado.plat.Ser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que guarda la tumba: de quién es, cuándo murió, su experiencia y sus cosas (cada una con el lugar del inventario donde estaba). */
public class TumbaBE extends BE {
    public record Cosa(int lugar, ItemStack stack) {
    }

    public UUID dueno;
    public String nombre = "";
    public long cuando;
    public int xp;
    public final List<Cosa> cosas = new ArrayList<>();

    public TumbaBE(BlockPos pos, BlockState state) {
        super(Registro.TUMBA_BE.get(), pos, state);
    }

    public boolean esDueno(Player p) {
        return dueno != null && dueno.equals(p.getUUID());
    }

    @Override
    protected void writeData(CompoundTag tag) {
        if (dueno != null) {
            Nbt.putUuid(tag, "dueno", dueno);
        }
        tag.putString("nombre", nombre);
        tag.putLong("cuando", cuando);
        tag.putInt("xp", xp);
        ListTag l = new ListTag();
        for (Cosa c : cosas) {
            CompoundTag t = new CompoundTag();
            t.putInt("lugar", c.lugar);
            t.put("cosa", Ser.item(c.stack));
            l.add(t);
        }
        tag.put("cosas", l);
    }

    @Override
    protected void readData(CompoundTag tag) {
        dueno = Nbt.uuid(tag, "dueno");
        nombre = Nbt.s(tag, "nombre");
        cuando = Nbt.l(tag, "cuando");
        xp = Nbt.i(tag, "xp");
        cosas.clear();
        ListTag l = Nbt.list(tag, "cosas");
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = Nbt.at(l, i);
            ItemStack s = Ser.item(t.get("cosa"));
            if (!s.isEmpty()) {
                cosas.add(new Cosa(Nbt.i(t, "lugar"), s));
            }
        }
    }

    /** A los jugadores solo se les manda de quién es (sus cosas no hacen falta en el cliente). */
    @Override
    protected CompoundTag syncTag(CompoundTag full) {
        CompoundTag t = new CompoundTag();
        t.putString("nombre", nombre);
        t.putLong("cuando", cuando);
        return t;
    }

    /** Si la tumba desaparece sin abrirse (un comando, otro mod...), sus cosas caen al suelo: nunca se pierden. */
    public void soltar(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        for (Cosa c : cosas) {
            Block.popResource(level, pos, c.stack);
        }
        cosas.clear();
        if (xp > 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
            net.minecraft.world.entity.ExperienceOrb.award(sl, net.minecraft.world.phys.Vec3.atCenterOf(pos), xp);
            xp = 0;
        }
    }

    //#if MC >= 1.21.5
    //$$ @Override
    //$$ public void preRemoveSideEffects(BlockPos pos, BlockState state) {
    //$$     soltar(level, pos);
    //$$ }
    //#endif
}
