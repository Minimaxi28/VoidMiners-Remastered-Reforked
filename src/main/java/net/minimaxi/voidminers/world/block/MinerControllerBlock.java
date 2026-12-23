package net.minimaxi.voidminers.world.block;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.TooltipFlag;
import net.minimaxi.voidminers.config.MinerConfigLoader;
import net.minimaxi.voidminers.init.ModDataComponents;
import net.minimaxi.voidminers.init.ModItems;
import net.minimaxi.voidminers.util.ColorUtil;
import net.minimaxi.voidminers.world.block.entity.MinerControllerBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minimaxi.voidminers.world.item.MaxStorageUpgradeItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class MinerControllerBlock extends ColoredBlock implements EntityBlock {
    final ResourceLocation structure;
    final String name;

    public MinerControllerBlock(Properties pProperties, ResourceLocation structure, String name, ColorUtil color) {
        super(pProperties, color);
        this.structure = structure;
        this.name = name;
    }

    @Override
    protected void onRemove(BlockState pState, Level pLevel, BlockPos pPos, BlockState pNewState, boolean pMoving) {
        if (pState.getBlock() != pNewState.getBlock()) {
            BlockEntity blockEntity = pLevel.getBlockEntity(pPos);
            if (blockEntity instanceof MinerControllerBE controllerBE) {
                controllerBE.drops();
            }
        }

        super.onRemove(pState, pLevel, pPos, pNewState, pMoving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
        MinerControllerBE be = new MinerControllerBE(blockPos, blockState);

        be.setup(structure, name);

        return be;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer, BlockHitResult pHitResult) {
        MinerControllerBE blockEntity = (MinerControllerBE) pLevel.getBlockEntity(pPos);

        if (pLevel.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (pPlayer.isCrouching()) {
            if (blockEntity != null && !blockEntity.foundStructure) {
                blockEntity.updateShowStructure();
            }
            return InteractionResult.CONSUME;
        }

        if (blockEntity != null) {
            for (Component component : blockEntity.getInteractionTooltip()) {
                pPlayer.displayClientMessage(component, false);
            }
        }

        return InteractionResult.CONSUME;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack pStack, BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer, InteractionHand pHand, BlockHitResult pHitResult) {
        MinerControllerBE blockEntity = (MinerControllerBE) pLevel.getBlockEntity(pPos);

        if (pLevel.isClientSide) {
            return ItemInteractionResult.sidedSuccess(pLevel.isClientSide());
        }

        if (pStack.getItem() instanceof MaxStorageUpgradeItem) {
            handleMaxStorageUpgrade(blockEntity, pPlayer, pStack, pHand, pLevel, pState, pPos);
            return ItemInteractionResult.CONSUME;
        }

        if (pStack.getItem() == ModItems.NO_LASER_UPGRADE.get()) {
            handleNoLaserUpgrade(blockEntity, pPlayer, pStack, pHand);
            return ItemInteractionResult.CONSUME;
        }

        pLevel.sendBlockUpdated(pPos, pState, pState, 3);

        return super.useItemOn(pStack, pState, pLevel, pPos, pPlayer, pHand, pHitResult);
    }

    private void handleMaxStorageUpgrade(MinerControllerBE blockEntity, Player pPlayer, ItemStack pStack, InteractionHand pHand, Level pLevel, BlockState pState, BlockPos pPos) {
        Item newUpgradeItem = pStack.getItem();
        if (!(newUpgradeItem instanceof MaxStorageUpgradeItem)) {
            return;
        }

        Item currentUpgradeItem = blockEntity.getUpgradeItem();

        if (currentUpgradeItem == newUpgradeItem) {
            pPlayer.displayClientMessage(Component.translatable("client_message.voidminers.upgrades.upgrade_already_applied"), true);
            return;
        }

        int newAddedSlots = newUpgradeItem.components().get(ModDataComponents.MAX_STORAGE_UPGRADE_SLOTS.get());

        if (currentUpgradeItem != Items.AIR) {
            int currentAddedSlots = currentUpgradeItem.components().get(ModDataComponents.MAX_STORAGE_UPGRADE_SLOTS.get());

            if (currentAddedSlots > newAddedSlots) {
                pPlayer.displayClientMessage(Component.translatable("client_message.voidminers.upgrades.max_storage.upgrade_already_applied_is_higher_tier"), true);
                return;
            }
        } else {
            boolean added = pPlayer.getInventory().add(new ItemStack(currentUpgradeItem));
            if (!added) {
                ItemEntity drop = new ItemEntity(pLevel, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), new ItemStack(currentUpgradeItem));
                pLevel.addFreshEntity(drop);
            }
        }

        blockEntity.setUpgradeItem(newUpgradeItem);

        if (!pPlayer.getAbilities().instabuild) {
            pStack.shrink(1);
            pPlayer.setItemInHand(pHand, pStack);
        }

        pPlayer.displayClientMessage(Component.translatable("client_message.voidminers.upgrades.max_storage.upgrade_applied", newAddedSlots), true);
    }

    private void handleNoLaserUpgrade(MinerControllerBE blockEntity, Player pPlayer, ItemStack pStack, InteractionHand pHand) {
        if (blockEntity.hasNoLaserUpgrade) {
            pPlayer.displayClientMessage(Component.translatable("client_message.voidminers.upgrades.upgrade_already_applied"), true);
        } else {
            blockEntity.hasNoLaserUpgrade = true;
        }

        if (!pPlayer.getAbilities().instabuild) {
            pStack.shrink(1);
            pPlayer.setItemInHand(pHand, pStack);
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level pLevel, BlockState pState, BlockEntityType<T> pBlockEntityType) {
        if (pLevel.isClientSide()) {
            return null;
        }

        return ((level, blockPos, blockState, be) -> {
            if (be instanceof MinerControllerBE controllerBE) {
                controllerBE.tick(pLevel, blockPos, blockState, structure, name);
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        MinerConfigLoader.ControllerConfig config = MinerConfigLoader.getInstance().getControllerConfig(name);

        tooltipComponents.add(Component.literal(String.format("Energy Per Tick: %s", formatEnergy(config.energyConsumptionPerTick()))).withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.literal(String.format("Duration: %s tick", config.duration())).withStyle(ChatFormatting.GREEN));
        tooltipComponents.add(Component.literal(String.format("Energy Capacity: %s", formatEnergy(config.energyStorage()))).withStyle(ChatFormatting.GOLD));

        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static String formatEnergy(int value) {
        if (value < 1000) {
            return value + " FE";
        }

        String[] units = {"FE", "KFE", "MFE", "GFE"};
        double scaled = value;
        int unitIndex = 0;

        while (scaled >= 1000.0 && unitIndex < units.length - 1) {
            scaled /= 1000.0;
            unitIndex++;
        }

        double rounded = Math.round(scaled * 100.0) / 100.0;
        if (rounded >= 1000.0 && unitIndex < units.length - 1) {
            scaled = rounded / 1000.0;
            unitIndex++;
        } else {
            scaled = rounded;
        }

        return String.format("%.2f %s", scaled, units[unitIndex]);
    }
}