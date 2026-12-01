package com.github.noamm9.hatefrance.mixins;

import com.github.noamm9.ui.clickgui.enums.CategoryType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = CategoryType.class, remap = false)
enum MixinCategoryType {
    ADDON
}
