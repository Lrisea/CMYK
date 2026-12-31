package org.cmyk.compat.auratip;

import cc.sighs.auratip.api.tip.TipBuilder;
import cc.sighs.auratip.api.tip.TipRegistry;
import cc.sighs.auratip.api.tip.TipServer;
import cc.sighs.auratip.data.TipData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * AuraTip 可选集成：注册并触发“需要工具才能砍伐原木”的小贴士。
 * 仅在安装 AuraTip 时加载，未安装时不得引用此类。
 */
public final class AuraTipCompat {
    private static final String OWNER = "cmyk";
    private static final ResourceLocation TIP_ID = new ResourceLocation("cmyk", "log_tool_tip");
    private static final ResourceLocation TRIGGER_ID = new ResourceLocation("cmyk", "log_tool_tip");

    private static boolean registered = false;

    private AuraTipCompat() {
    }

    public static void registerTip() {
        if (registered) return;

        TipData tip = new TipBuilder(TIP_ID)
                .triggerRepeatable(TRIGGER_ID, 200)
                .visual(v -> v
                        .animationStyle(new ResourceLocation("auratip", "fade_and_slide"))
                        .animationSpeed(1.0f)
                        .themeColor("#FF8D6E63")
                        .size(300, 150)
                        .positionPreset("BOTTOM_CENTER")
                        .background(TipData.VisualSettings.BackgroundType.GRADIENT,
                                List.of("#FFFFF3E0", "#FFE8D5B5"), 8)
                        .backgroundRounded(true))
                .behavior(b -> b
                        .duration(140)
                        .pauseOnHover(true)
                        .closeKey("key.keyboard.delete")
                        .allowPaging(false))
                .page(0, pg -> pg
                        .title(styled("cmyk.tip.log_tool.title", 0x4E342E, true), 0.9f, 0)
                        .subtitle(styled("cmyk.tip.log_tool.subtitle", 0x6D4C41, false), 0.75f, 0)
                        .content(styled("cmyk.tip.log_tool.content", 0x3E2723, false), 0.7f, 1))
                .build();

        TipRegistry.setTips(OWNER, List.of(tip));
        registered = true;
    }

    public static void triggerTip(ServerPlayer player) {
        TipServer.trigger(TRIGGER_ID, player);
    }

    private static Component styled(String translationKey, int rgb, boolean bold) {
        Style style = Style.EMPTY.withColor(TextColor.fromRgb(rgb)).withBold(bold);
        return Component.translatable(translationKey).withStyle(style);
    }
}
