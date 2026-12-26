package com.endupdate.faro;

import com.axeliscore.plat.Reg;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** El Faro y su Reflejo: sus registros, y cómo encontrar el más cercano. */
public final class Faros {
    public static final DeferredRegister<StructureType<?>> TIPOS = DeferredRegister.create(Registries.STRUCTURE_TYPE, EndUpdate.MODID);
    public static final DeferredRegister<StructurePieceType> PIEZAS = DeferredRegister.create(Registries.STRUCTURE_PIECE, EndUpdate.MODID);
    public static final RegistryObject<StructureType<FaroEstructura>> TIPO = TIPOS.register("faro", () -> () -> FaroEstructura.CODEC);
    public static final RegistryObject<StructurePieceType> PIEZA = PIEZAS.register("faro", () -> (StructurePieceType) (c, t) -> new FaroPieza(t));
    public static final RegistryObject<EntityType<Luz>> LUZ = EndUpdate.ENTIDADES.register("luz_del_faro", () -> Reg.entity(EndUpdate.MODID, "luz_del_faro", EntityType.Builder
            .<Luz>of(Luz::new, MobCategory.MISC).sized(1F, 1F).fireImmune().clientTrackingRange(32).updateInterval(200)));
    private static final TagKey<Structure> CUAL = TagKey.create(Registries.STRUCTURE, com.axeliscore.plat.Ids.rl(EndUpdate.MODID, "faro"));

    private Faros() {
    }

    /** (Antes de registrar las entidades: aquí se agrega la luz.) */
    //#if MC >= 26.1
    //$$ public static void registrar(net.minecraftforge.eventbus.api.bus.BusGroup bus) {
    //#else
    public static void registrar(net.minecraftforge.eventbus.api.IEventBus bus) {
    //#endif
        TIPOS.register(bus);
        PIEZAS.register(bus);
    }

    /** El centro del más cercano (a la altura del mar de vidrio), o null. */
    public static BlockPos cercano(ServerLevel l, BlockPos desde) {
        return l.findNearestMapStructure(CUAL, desde, 100, false);
    }

    /** El que pasa por ahí (hay que tener cargado ese pedazo), o null. */
    public static FaroPieza en(ServerLevel l, BlockPos q) {
        StructureStart s = l.structureManager().getStructureWithPieceAt(q, CUAL);
        return s.isValid() && !s.getPieces().isEmpty() && s.getPieces().get(0) instanceof FaroPieza p ? p : null;
    }

    /** Lleva a alguien frente a la gran puerta del más cercano. */
    public static BlockPos llevar(ServerPlayer p, ServerLevel fin) {
        BlockPos c = cercano(fin, p.level() == fin ? p.blockPosition() : new BlockPos(1200, Plano.MAR, 0));
        if (c == null) {
            return null;
        }
        fin.getChunk(c);
        FaroPieza f = en(fin, new BlockPos(c.getX(), Plano.MAR, c.getZ()));
        if (f == null) {
            return null;
        }
        int[] q = Plano.girar(0, 70, f.giro());
        BlockPos m = f.centro();
        Ver.llevar(p, fin, m.getX() + q[0] + 0.5, Plano.MAR + 1.1, m.getZ() + q[1] + 0.5, 180 + 90 * f.giro(), -12);
        return m;
    }
}
