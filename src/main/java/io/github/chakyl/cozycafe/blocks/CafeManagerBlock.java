package io.github.chakyl.cozycafe.blocks;

import io.github.chakyl.cozycafe.CozyRegistry;
import io.github.chakyl.cozycafe.blockentities.CafeManagerBlockEntity;
import io.github.chakyl.cozycafe.gui.CafeManagerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.DebugPackets;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

import static io.github.chakyl.cozycafe.CozyRegistry.DataComponentsRegistry.CAFE_DATA;

public class CafeManagerBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    private static final VoxelShape SHAPE_WEST = Shapes.or(
            Block.box(2, 0, 0, 16, 5, 16),
            Block.box(4, 5, 3, 14, 6, 13),
            Block.box(5, 6, 1, 14, 17, 15)
    ).optimize();

    private static final VoxelShape SHAPE_EAST = Shapes.or(
            Block.box(0, 0, 0, 14, 5, 16),
            Block.box(2, 5, 3, 12, 6, 13),
            Block.box(2, 6, 1, 11, 17, 15)
    ).optimize();

    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            Block.box(0, 0, 2, 16, 5, 16),
            Block.box(3, 5, 4, 13, 6, 14),
            Block.box(1, 6, 5, 15, 17, 14)
    ).optimize();

    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
            Block.box(0, 0, 0, 16, 5, 14),
            Block.box(3, 5, 2, 13, 6, 12),
            Block.box(1, 6, 2, 15, 17, 11)
    ).optimize();

    public CafeManagerBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Nullable
    protected static <E extends BlockEntity, A extends BlockEntity> BlockEntityTicker<A> createTickerHelper(BlockEntityType<A> serverType, BlockEntityType<E> clientType, BlockEntityTicker<? super E> ticker) {
        return (BlockEntityTicker<A>) ticker;
    }
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext pContext) {
        return this.defaultBlockState().setValue(FACING, pContext.getHorizontalDirection().getOpposite()).setValue(OPEN, false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> pBuilder) {
        pBuilder.add(FACING, OPEN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pPos, BlockState pState) {
        return new CafeManagerBlockEntity(pPos, pState);
    }

    @Override
    public List<ItemStack> getDrops(BlockState pState, LootParams.Builder pBuilder) {
        List<ItemStack> drops = super.getDrops(pState, pBuilder);

        if (pBuilder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CafeManagerBlockEntity cafeManager) {
            for (ItemStack stack : drops) {
                if (stack.getItem() == this.asItem()) {
                    CompoundTag customTag = new CompoundTag();
                    if (cafeManager.getMenu() != null) {
                        customTag.put("menu", cafeManager.serializeMenuNBT(pBuilder.getLevel().registryAccess()));
                    }
                    customTag.putInt("reputation", cafeManager.getReputation());
                    customTag.putString("cafe_name", cafeManager.getCafeName());
                    customTag.putInt("day_last_opened", cafeManager.getDayLastOpened());
                    stack.set(CAFE_DATA.get(), customTag);
                }
            }
        }
        return drops;
    }

    @Override
    public void setPlacedBy(Level pLevel, BlockPos pPos, BlockState pState, @Nullable LivingEntity pPlacer, ItemStack pStack) {
        super.setPlacedBy(pLevel, pPos, pState, pPlacer, pStack);
        if (pLevel.isClientSide) return;
        if (!pStack.has(CAFE_DATA.get())) return;
        CompoundTag blockEntityNbt = pStack.get(CAFE_DATA.get());
        if (blockEntityNbt != null) {
            if (pLevel.getBlockEntity(pPos) instanceof CafeManagerBlockEntity cafeEntity) {
                cafeEntity.loadAdditional(blockEntityNbt, pLevel.registryAccess());
                cafeEntity.setChanged();
            }
        }
    }
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide()) {
            if (level.hasNeighborSignal(pos) && level.getBlockEntity(pos) instanceof CafeManagerBlockEntity cafeManagerBlockEntity) {
                cafeManagerBlockEntity.toggleOpen(null);
            }
        }
    }


    @Override
    public InteractionResult useWithoutItem(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer, BlockHitResult pHit) {
        if (!pLevel.isClientSide) {
            if (pLevel.getBlockEntity(pPos) instanceof CafeManagerBlockEntity cafeManagerBlockEntity) {
                pPlayer.openMenu(new SimpleMenuProvider(
                        (cId, inv, playerEntity) -> new CafeManagerMenu(cId, inv, cafeManagerBlockEntity),
                        Component.translatable("container.cozycafe.cafe_manager")
                ), buffer -> {
                    buffer.writeBlockPos(pPos);
                    List<ItemStack> menuList = cafeManagerBlockEntity.getMenu();
                    if (menuList == null) {
                        buffer.writeInt(0);
                    } else {
                        buffer.writeInt(menuList.size());
                        for (ItemStack stack : menuList) {
                            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
                        }
                    }
                });
            } else {
                throw new IllegalStateException("No Container Provider for Cafe Manager!");
            }
        }
        return InteractionResult.sidedSuccess(pLevel.isClientSide());
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level pLevel, BlockState pState, BlockEntityType<T> pBlockEntityType) {
        return createTickerHelper(pBlockEntityType, CozyRegistry.BlockEntityRegistry.CAFE_MANAGER.get(),
                (pLevel1, pPos, pState1, pBlockEntity) -> pBlockEntity.tick(pLevel1, pPos, pState1));
    }
}