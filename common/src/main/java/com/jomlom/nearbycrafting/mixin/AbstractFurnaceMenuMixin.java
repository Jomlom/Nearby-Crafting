package com.jomlom.nearbycrafting.mixin;

import com.jomlom.nearbycrafting.container.NearbyContainers;
import com.jomlom.nearbycrafting.platform.Services;
import com.jomlom.recipebookaccess.api.RecipeBookInventoryProvider;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(AbstractFurnaceMenu.class)
public abstract class AbstractFurnaceMenuMixin implements RecipeBookInventoryProvider {

    @Shadow @Final private Container container;

    @Shadow @Final protected Level level;

    private static final int PLAYER_INVENTORY_START = 3;

    @Override
    public List<Container> getInventoriesForAutofill() {
        Inventory inventory = (Inventory) ((AbstractContainerMenu) (Object) this).getSlot(PLAYER_INVENTORY_START).container;
        if (!Services.CONFIG.craftingTableCanReach() || !(container instanceof BlockEntity furnace)) {
            return List.of(inventory);
        }
        return NearbyContainers.forCraftingTable(inventory.player, level, furnace.getBlockPos());
    }

    @Override
    public boolean isActive() {
        return Services.CONFIG.craftingTableCanReach();
    }

    @Override
    public boolean persistentInventory() {
        return true;
    }
}
