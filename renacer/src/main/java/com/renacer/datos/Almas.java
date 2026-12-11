package com.renacer.datos;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Las almas de los jugadores muertos y el modo de las misiones, guardados con el mundo. */
public class Almas extends WorldSavedData {
    public static final String ID = "renacer_almas";
    public static final String TODOS = "todos", CERCANIA = "cercania", MANUAL = "manual";

    public final Map<UUID, Alma> almas = new LinkedHashMap<>();
    /** A quién le sale la misión cuando alguien muere: a todos, a quien más tiempo estuvo con él, o a nadie hasta usar /mision. */
    public String modo = TODOS;
    /**
     * Comprar un alma en un altar (sin ir por su reliquia, por si murió muy lejos): si se puede y cuánto cuesta (tótems de la inmortalidad
     * y niveles de experiencia de quien lo compra). Lo cambian los administradores con /renacer precio y /renacer comprar.
     */
    public boolean comprar = true;
    public int precioTotems = 1, precioNiveles = 0;

    public Almas() {
        super(ID);
    }

    public static Almas get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Almas::new, ID);
    }

    public Alma de(UUID id) {
        return almas.get(id);
    }

    public boolean muerto(UUID id) {
        Alma a = almas.get(id);
        return a != null && a.estado != Alma.PENDIENTE;
    }

    public Alma porNombre(String nombre) {
        for (Alma a : almas.values()) {
            if (a.nombre.equalsIgnoreCase(nombre)) {
                return a;
            }
        }
        return null;
    }

    @Override
    public void load(CompoundNBT t) {
        almas.clear();
        modo = t.contains("modo") ? t.getString("modo") : TODOS;
        comprar = !t.contains("comprar") || t.getBoolean("comprar");
        precioTotems = t.contains("precioTotems") ? t.getInt("precioTotems") : 1;
        precioNiveles = t.contains("precioNiveles") ? t.getInt("precioNiveles") : 0;
        ListNBT l = t.getList("almas", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            Alma a = Alma.leer(l.getCompound(i));
            almas.put(a.id, a);
        }
    }

    @Override
    public CompoundNBT save(CompoundNBT t) {
        t.putString("modo", modo);
        t.putBoolean("comprar", comprar);
        t.putInt("precioTotems", precioTotems);
        t.putInt("precioNiveles", precioNiveles);
        ListNBT l = new ListNBT();
        for (Alma a : almas.values()) {
            l.add(a.guardar());
        }
        t.put("almas", l);
        return t;
    }
}
