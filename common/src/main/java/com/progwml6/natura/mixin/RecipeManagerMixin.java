package com.progwml6.natura.mixin;

import java.util.Map;
import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.progwml6.natura.Natura;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Natura's crafting recipes before vanilla's when Natura items are in the grid. Vanilla's crafting table, sticks, bowl,
 * bookshelf and wooden tools take any planks (#minecraft:planks), Natura's workbenches, nether sticks, bowls and tools the
 * planks of their wood: both match, and the first in the recipe map wins, an order that changes with the mods installed.
 * Only a vanilla result is replaced, so recipes of other mods and modpacks stay in charge of their own. A mixin, as
 * Fabric has no recipe priorities and NeoForge only since 21.4.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    @Shadow
    private <C extends Container, T extends Recipe<C>> Map<ResourceLocation, T> byType(RecipeType<T> type) {
        throw new AssertionError();
    }

    @Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;", at = @At("RETURN"), cancellable = true)
    private <C extends Container, T extends Recipe<C>> void natura$naturaBeforeVanilla(RecipeType<T> type, C grid, Level level, CallbackInfoReturnable<Optional<T>> cir) {
        if (type != RecipeType.CRAFTING || !cir.getReturnValue().map(r -> r.getId().getNamespace().equals("minecraft")).orElse(false)) {
            return;
        }
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (BuiltInRegistries.ITEM.getKey(grid.getItem(i).getItem()).getNamespace().equals(Natura.MODID)) {
                this.byType(type).values().stream().filter(r -> r.getId().getNamespace().equals(Natura.MODID) && r.matches(grid, level)).findFirst()
                        .ifPresent(r -> cir.setReturnValue(Optional.of(r)));
                return;
            }
        }
    }
}
