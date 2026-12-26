package com.cpscontrol.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("rightClickDelay")
    int cpscontrol$getRightClickDelay();

    @Accessor("rightClickDelay")
    void cpscontrol$setRightClickDelay(int delay);
}
