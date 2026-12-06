package com.caraca.customs.mixin.client;

import net.minecraft.client.gui.components.MultilineTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads where the selection of a {@link MultilineTextField} starts, so the Wiki editor's half scale text fields can
 * draw it. Minecraft only hands it out as a type other classes can't use.
 *
 * @author hadouz01
 * @since 1.7.12
 */
@Mixin(MultilineTextField.class)
public interface MultilineTextFieldAccessor {

    /**
     * Where the selection starts; the other end is the cursor.
     *
     * @return Character index.
     */
    @Accessor("selectCursor")
    int caraca$getSelectCursor();
}
