package com.renacer.datos;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.nbt.StringNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Un jugador muerto: dónde quedó su cuerpo, dónde está su reliquia, su inventario guardado y a quién le toca rescatarlo. */
public class Alma {
    /** La reliquia sigue en su cuerpo. */
    public static final int CUERPO = 0;
    /** Alguien la recogió (la trae en su inventario o quedó tirada en el suelo). */
    public static final int LLEVADA = 1;
    /** Está en un altar: el ritual va en curso. */
    public static final int RITUAL = 2;
    /** Ya renació pero no estaba conectado: aparece en el altar al entrar. */
    public static final int PENDIENTE = 3;

    public final UUID id;
    public String nombre;
    public int estado = CUERPO;
    /** Dónde murió (y dónde está el cuerpo). */
    public String dim = "minecraft:overworld";
    public double x, y, z;
    public UUID cuerpo;
    /** Dónde se vio la reliquia por última vez (sigue al que la lleva). */
    public String rdim;
    public double rx, ry, rz;
    public UUID portador;
    public String portadorNombre = "";
    /** Cuándo se vio la reliquia en el inventario de alguien por última vez (tiempo del mundo): si no se ve, la dejaron en un cofre o algo así. */
    public long visto;
    /** El inventario que tenía al morir (se le regresa al renacer). */
    public ListNBT inventario = new ListNBT();
    /** A quién le toca la misión: a todos o solo a {@link #asignados}. */
    public boolean todos = true;
    public final Set<UUID> asignados = new LinkedHashSet<>();
    public final Set<String> asignadosNombres = new LinkedHashSet<>();
    /** La piel del jugador (propiedad "textures" de su perfil), para dibujar su cuerpo aunque no esté conectado. */
    public String piel = "", firma = "";
    /** Altar donde renació (para {@link #PENDIENTE}). */
    public String altarDim;
    public BlockPos altar;
    public long muerte;

    public Alma(UUID id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    public boolean asignadoA(UUID quien) {
        return todos || asignados.contains(quien);
    }

    public CompoundNBT guardar() {
        CompoundNBT t = new CompoundNBT();
        t.putUUID("id", id);
        t.putString("nombre", nombre);
        t.putInt("estado", estado);
        t.putString("dim", dim);
        t.putDouble("x", x);
        t.putDouble("y", y);
        t.putDouble("z", z);
        if (cuerpo != null) {
            t.putUUID("cuerpo", cuerpo);
        }
        if (rdim != null) {
            t.putString("rdim", rdim);
            t.putDouble("rx", rx);
            t.putDouble("ry", ry);
            t.putDouble("rz", rz);
        }
        if (portador != null) {
            t.putUUID("portador", portador);
        }
        t.putString("portadorNombre", portadorNombre);
        t.putLong("visto", visto);
        t.put("inventario", inventario);
        t.putBoolean("todos", todos);
        ListNBT a = new ListNBT();
        for (UUID u : asignados) {
            CompoundNBT c = new CompoundNBT();
            c.putUUID("u", u);
            a.add(c);
        }
        t.put("asignados", a);
        ListNBT an = new ListNBT();
        for (String s : asignadosNombres) {
            an.add(StringNBT.valueOf(s));
        }
        t.put("asignadosNombres", an);
        t.putString("piel", piel);
        t.putString("firma", firma);
        if (altar != null) {
            t.putString("altarDim", altarDim);
            t.putLong("altar", altar.asLong());
        }
        t.putLong("muerte", muerte);
        return t;
    }

    public static Alma leer(CompoundNBT t) {
        Alma a = new Alma(t.getUUID("id"), t.getString("nombre"));
        a.estado = t.getInt("estado");
        a.dim = t.getString("dim");
        a.x = t.getDouble("x");
        a.y = t.getDouble("y");
        a.z = t.getDouble("z");
        if (t.hasUUID("cuerpo")) {
            a.cuerpo = t.getUUID("cuerpo");
        }
        if (t.contains("rdim")) {
            a.rdim = t.getString("rdim");
            a.rx = t.getDouble("rx");
            a.ry = t.getDouble("ry");
            a.rz = t.getDouble("rz");
        }
        if (t.hasUUID("portador")) {
            a.portador = t.getUUID("portador");
        }
        a.portadorNombre = t.getString("portadorNombre");
        a.visto = t.getLong("visto");
        a.inventario = t.getList("inventario", Constants.NBT.TAG_COMPOUND);
        a.todos = t.getBoolean("todos");
        ListNBT as = t.getList("asignados", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < as.size(); i++) {
            a.asignados.add(as.getCompound(i).getUUID("u"));
        }
        ListNBT an = t.getList("asignadosNombres", Constants.NBT.TAG_STRING);
        for (int i = 0; i < an.size(); i++) {
            a.asignadosNombres.add(an.getString(i));
        }
        a.piel = t.getString("piel");
        a.firma = t.getString("firma");
        if (t.contains("altar")) {
            a.altarDim = t.getString("altarDim");
            a.altar = BlockPos.of(t.getLong("altar"));
        }
        a.muerte = t.getLong("muerte");
        return a;
    }
}
