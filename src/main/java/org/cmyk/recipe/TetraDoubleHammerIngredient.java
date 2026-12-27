package org.cmyk.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import se.mickelus.tetra.items.modular.IModularItem;
import se.mickelus.tetra.module.ItemModule;

import javax.annotation.Nullable;

/**
 * 匹配任意材质的 Tetra 双锤头工具（tetra:modular_double）。
 * <p>
 * 匹配逻辑只校验左右两个头部槽位安装的是指定模块（默认 double/basic_hammer），不限制材质、耐久与改进项；
 * display 只用于 JEI/EMI/REI 渲染槽位图标，不参与匹配。
 */
public class TetraDoubleHammerIngredient extends AbstractIngredient {

    public static final String HEAD_LEFT = "double/head_left";
    public static final String HEAD_RIGHT = "double/head_right";
    public static final String DEFAULT_MODULE = "double/basic_hammer";

    private final String module;
    private final ItemStack display;

    public TetraDoubleHammerIngredient(String module, ItemStack display) {
        this.module = module;
        this.display = display;
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IModularItem modularItem)) {
            return false;
        }
        return hasHeadModule(modularItem, stack, HEAD_LEFT) && hasHeadModule(modularItem, stack, HEAD_RIGHT);
    }

    private boolean hasHeadModule(IModularItem modularItem, ItemStack stack, String slot) {
        ItemModule installed = modularItem.getModuleFromSlot(stack, slot);
        if (installed == null) {
            return false;
        }
        // 多槽位模块在 NBT 中的名称带有槽位后缀（double/basic_hammer_left / double/basic_hammer_right）
        String key = installed.getKey();
        return key.equals(module) || key.startsWith(module + "_");
    }

    @Override
    public ItemStack[] getItems() {
        return new ItemStack[]{display.copy()};
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IIngredientSerializer<? extends Ingredient> getSerializer() {
        return ModIngredients.TETRA_DOUBLE_HAMMER;
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ModIngredients.TETRA_DOUBLE_HAMMER_ID.toString());
        json.addProperty("module", module);
        json.add("display", writeDisplay(display));
        return json;
    }

    private static JsonObject writeDisplay(ItemStack stack) {
        JsonObject json = new JsonObject();
        json.addProperty("item", ForgeRegistries.ITEMS.getKey(stack.getItem()).toString());
        if (stack.getTag() != null) {
            json.addProperty("nbt", stack.getTag().toString());
        }
        return json;
    }

    public static class Serializer implements IIngredientSerializer<TetraDoubleHammerIngredient> {

        @Override
        public TetraDoubleHammerIngredient parse(FriendlyByteBuf buffer) {
            return new TetraDoubleHammerIngredient(buffer.readUtf(), buffer.readItem());
        }

        @Override
        public TetraDoubleHammerIngredient parse(JsonObject json) {
            String module = GsonHelper.getAsString(json, "module", DEFAULT_MODULE);
            ItemStack display = readDisplay(GsonHelper.getAsJsonObject(json, "display"));
            return new TetraDoubleHammerIngredient(module, display);
        }

        @Override
        public void write(FriendlyByteBuf buffer, TetraDoubleHammerIngredient ingredient) {
            buffer.writeUtf(ingredient.module);
            buffer.writeItem(ingredient.display);
        }

        private static ItemStack readDisplay(JsonObject json) {
            ResourceLocation id = new ResourceLocation(GsonHelper.getAsString(json, "item"));
            Item item = ForgeRegistries.ITEMS.getValue(id);
            if (item == null) {
                throw new JsonSyntaxException("Unknown display item '" + id + "'");
            }
            ItemStack stack = new ItemStack(item);
            if (json.has("nbt")) {
                try {
                    CompoundTag tag = TagParser.parseTag(GsonHelper.getAsString(json, "nbt"));
                    stack.setTag(tag);
                } catch (Exception e) {
                    throw new JsonSyntaxException("Invalid nbt for display item '" + id + "'", e);
                }
            }
            return stack;
        }
    }
}
