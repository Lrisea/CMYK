package org.cmyk.compat.emi;

import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * 维度对应的 EMI 虚拟物品，不渲染图标，仅用于承载维度挖掘等级 info 页面。
 */
public class DimensionEmiStack extends EmiStack {
    private final ResourceLocation dimensionId;
    private final Component name;
    private final Component description;

    public DimensionEmiStack(ResourceLocation dimensionId, Component name, Component description) {
        this.dimensionId = dimensionId;
        this.name = name;
        this.description = description;
    }

    @Override
    public EmiStack copy() {
        return new DimensionEmiStack(dimensionId, name, description);
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public CompoundTag getNbt() {
        return null;
    }

    @Override
    public Object getKey() {
        return dimensionId;
    }

    @Override
    public ResourceLocation getId() {
        return new ResourceLocation("cmyk", "dimension/" + dimensionId.getNamespace() + "/" + dimensionId.getPath());
    }

    @Override
    public Component getName() {
        return name;
    }

    @Override
    public List<Component> getTooltipText() {
        return List.of(name, description);
    }

    @Override
    public List<ClientTooltipComponent> getTooltip() {
        return List.of(
                ClientTooltipComponent.create(name.getVisualOrderText()),
                ClientTooltipComponent.create(description.getVisualOrderText())
        );
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float delta, int flags) {
        // 虚拟物品不使用图标
    }
}
