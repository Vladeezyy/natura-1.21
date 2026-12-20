package com.progwml6.natura.mixin;

import java.util.Collection;
import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.progwml6.natura.Natura;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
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
    private <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> byType(RecipeType<T> type) {
        throw new AssertionError();
    }

    @Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;", at = @At("RETURN"), cancellable = true)
    private <I extends RecipeInput, T extends Recipe<I>> void natura$naturaBeforeVanilla(RecipeType<T> type, I grid, Level level, RecipeHolder<T> hint, CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir) {
        if (type != RecipeType.CRAFTING || !cir.getReturnValue().map(r -> r.id().getNamespace().equals("minecraft")).orElse(false)) {
            return;
        }
        // the recipe the player asked for in the recipe book
        if (hint != null && cir.getReturnValue().orElse(null) == hint) {
            return;
        }
        for (int i = 0; i < grid.size(); i++) {
            if (BuiltInRegistries.ITEM.getKey(grid.getItem(i).getItem()).getNamespace().equals(Natura.MODID)) {
                this.byType(type).stream().filter(r -> r.id().getNamespace().equals(Natura.MODID) && r.value().matches(grid, level)).findFirst()
                        .ifPresent(r -> cir.setReturnValue(Optional.of(r)));
                return;
            }
        }
    }
}
