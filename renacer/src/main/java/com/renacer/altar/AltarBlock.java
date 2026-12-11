package com.renacer.altar;

import com.renacer.Muerte;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.common.ToolType;

import java.util.Random;

/**
 * El Altar del Renacer: con clic derecho y la reliquia de alguien muerto empieza el ritual que lo hace renacer. Con un tótem de la
 * inmortalidad en la mano se abre el Registro para comprar un alma (por si murió muy lejos); con la mano vacía, el Registro de almas.
 */
public class AltarBlock extends Block {
    private static final VoxelShape FORMA = VoxelShapes.or(
            box(0, 0, 0, 16, 6, 16),
            box(4.5, 6, 4.5, 11.5, 12, 11.5),
            box(2, 12, 2, 14, 15, 14),
            box(1.5, 6, 1.5, 3.5, 10, 3.5), box(12.5, 6, 1.5, 14.5, 10, 3.5),
            box(1.5, 6, 12.5, 3.5, 10, 14.5), box(12.5, 6, 12.5, 14.5, 10, 14.5));

    public AltarBlock() {
        super(AbstractBlock.Properties.of(Material.STONE, MaterialColor.COLOR_PURPLE).strength(25F, 1200F).requiresCorrectToolForDrops()
                .harvestTool(ToolType.PICKAXE).harvestLevel(2).sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 9));
    }

    @Override
    public VoxelShape getShape(BlockState s, IBlockReader w, BlockPos p, ISelectionContext c) {
        return FORMA;
    }

    @Override
    public BlockRenderType getRenderShape(BlockState s) {
        return BlockRenderType.MODEL;
    }

    @Override
    public boolean hasTileEntity(BlockState s) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(BlockState s, IBlockReader w) {
        return new AltarTile();
    }

    @Override
    public ActionResultType use(BlockState s, World w, BlockPos pos, PlayerEntity p, Hand mano, BlockRayTraceResult hit) {
        ItemStack st = p.getItemInHand(mano);
        if (w.isClientSide) {
            if (ReliquiaItem.esReliquia(st)) {
                return ActionResultType.SUCCESS;
            }
            // con un tótem: el Registro para comprar un alma en este altar
            if (mano == Hand.MAIN_HAND && conTotem(p) && !p.isShiftKeyDown()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.RegistroAlmas.abrirCompra(pos));
                return ActionResultType.SUCCESS;
            }
            // con la mano vacía: abre el Registro de almas
            if (mano == Hand.MAIN_HAND && st.isEmpty() && !p.isShiftKeyDown() && !ReliquiaItem.esReliquia(p.getOffhandItem())) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.RegistroAlmas.abrir());
                return ActionResultType.SUCCESS;
            }
            return ActionResultType.PASS;
        }
        TileEntity te = w.getBlockEntity(pos);
        if (!(te instanceof AltarTile) || !(p instanceof ServerPlayerEntity)) {
            return ActionResultType.PASS;
        }
        AltarTile altar = (AltarTile) te;
        if (altar.enRitual()) {
            p.displayClientMessage(new TranslationTextComponent("renacer.altar.ocupado"), true);
            return ActionResultType.CONSUME;
        }
        if (!ReliquiaItem.esReliquia(st)) {
            if (mano == Hand.MAIN_HAND && conTotem(p) && !p.isShiftKeyDown()) {
                // la compra la pide su juego desde el Registro (MsgAccion.COMPRAR)
                return ActionResultType.CONSUME;
            }
            if (mano == Hand.MAIN_HAND && st.isEmpty() && !p.isShiftKeyDown() && !ReliquiaItem.esReliquia(p.getOffhandItem())) {
                p.displayClientMessage(new TranslationTextComponent("renacer.altar.ayuda"), true);
                return ActionResultType.CONSUME;
            }
            return ActionResultType.PASS;
        }
        Muerte.usarAltar((ServerPlayerEntity) p, altar, st);
        return ActionResultType.CONSUME;
    }

    /** ¿Trae un tótem de la inmortalidad en la mano? (o en la otra mano, con la mano vacía). */
    private static boolean conTotem(PlayerEntity p) {
        ItemStack m = p.getMainHandItem();
        return m.getItem() == Items.TOTEM_OF_UNDYING || m.isEmpty() && p.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING;
    }

    @Override
    public void onRemove(BlockState s, World w, BlockPos pos, BlockState nuevo, boolean mueve) {
        if (!s.is(nuevo.getBlock()) && !w.isClientSide) {
            TileEntity te = w.getBlockEntity(pos);
            if (te instanceof AltarTile) {
                ((AltarTile) te).alRomperse();
            }
        }
        super.onRemove(s, w, pos, nuevo, mueve);
    }

    @Override
    public void animateTick(BlockState s, World w, BlockPos pos, Random r) {
        // llamitas de alma que suben de los cuatro pilares
        if (r.nextInt(3) == 0) {
            double[][] p = {{0.16, 0.16}, {0.84, 0.16}, {0.16, 0.84}, {0.84, 0.84}};
            double[] e = p[r.nextInt(4)];
            w.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + e[0], pos.getY() + 0.8, pos.getZ() + e[1], 0, 0.01, 0);
        }
        if (r.nextInt(5) == 0) {
            w.addParticle(ParticleTypes.SOUL, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.4, pos.getY() + 0.95,
                    pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
        }
    }
}
