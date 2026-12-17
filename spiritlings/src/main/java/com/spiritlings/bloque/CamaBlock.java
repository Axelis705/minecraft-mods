package com.spiritlings.bloque;

import com.axeliscore.block.CoreBlock;
import com.axeliscore.plat.Plat;
import com.spiritlings.espiritu.Espiritus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La cama de espíritu: una camita redonda de mimbre con su cojín. Cada espiritín tiene la suya: con tu compañero afuera, le das clic a
 * una cama y desde ese momento es suya (el cojín toma el color de su elemento). Cuando no te acompaña, descansa ahí: de día anda
 * cerca y de noche duerme en ella; si se desmaya en una pelea, ahí se recupera más rápido. Qué cama es de quién lo guarda el jugador
 * ({@link Espiritus#asignarCama}); el bloque solo guarda el color.
 */
public class CamaBlock extends CoreBlock {
    /** El color del cojín: 0 libre, 1..6 el elemento de su dueño (fuego, agua, tierra, aire, luz, sombra). */
    public static final IntegerProperty ELEMENTO = IntegerProperty.create("elemento", 0, 6);
    /**
     * Su tamaño: crece con su espiritín (0 chica, 1 mediana, 2 grande, de casi 3x3, para que un adulto duerma encima). El bloque sigue
     * siendo uno solo: solo el dibujo se agranda.
     */
    public static final IntegerProperty TALLA = IntegerProperty.create("talla", 0, 2);
    private static final VoxelShape FORMA = Block.box(1, 0, 1, 15, 6, 15);

    public CamaBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(ELEMENTO, 0).setValue(TALLA, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ELEMENTO, TALLA);
    }

    /** La altura del cojín (en bloques) según su tamaño: ahí se acuesta a dormir. */
    public static double cojin(int talla) {
        return 3.5 * (talla == 2 ? 1.45 : talla == 1 ? 1.2 : 1.0) / 16.0;
    }

    /** Cuánto mide de radio (en bloques) según su tamaño. */
    public static double radio(int talla) {
        return (6.2 + 1.2) * (talla == 2 ? 2.7 : talla == 1 ? 1.6 : 1.0) / 16.0;
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FORMA;
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player quien, InteractionHand mano, BlockHitResult hit) {
        if (mano != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (quien instanceof ServerPlayer p) {
            Espiritus.asignarCama(p, pos.immutable());
        }
        return Plat.ok(level.isClientSide());
    }
}
