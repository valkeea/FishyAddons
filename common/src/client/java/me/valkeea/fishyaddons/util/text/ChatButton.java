package me.valkeea.fishyaddons.util.text;

import org.jetbrains.annotations.Nullable;

import me.valkeea.fishyaddons.command.ChatConfirmations;
import me.valkeea.fishyaddons.tool.FishyMode;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.MutableComponent;

public class ChatButton {
    private ChatButton() {}

    public static MutableComponent create(String command, String buttonStr, @Nullable String hoverStr, int textColor) {
        var base = Component.literal(" [")
            .withStyle(s -> s.withColor(Colors.DISABLED_GREY))
            .append((Component.literal(buttonStr))
            .withStyle(s -> s.withClickEvent(
                new ClickEvent.RunCommand(command)
            ).withColor(textColor)))
            .append(Component.literal("]").withStyle(s -> s.withColor(Colors.DISABLED_GREY)));
        if (hoverStr != null) {
            base = base.setStyle(base.getStyle().withHoverEvent(
                new ShowText(Component.literal(hoverStr))
            ));
        }
        return base;
    }

    public static MutableComponent create(String command, String buttonStr) {
        return create(command, buttonStr, null, FishyMode.getCmdColor());
    }

    public static MutableComponent create(String command, String buttonStr, String hoverStr) {
        return create(command, buttonStr, hoverStr, FishyMode.getCmdColor());
    }

    public static MutableComponent callback(Runnable onAccept, String buttonStr) {
        String id = ChatConfirmations.register(confirmed -> {
            if (confirmed) onAccept.run(); });
        return create(
            "/fa_callback " + id + " yes",
            buttonStr,
            "§8Click to accept", FishyMode.getCmdColor()
        );
    }

    public static MutableComponent cancelCallback(Runnable onDecline, String buttonStr) {
        String id = ChatConfirmations.register(confirmed -> {
            if (!confirmed) onDecline.run(); });
        return create(
            "/fa_callback " + id + " no",
            buttonStr,
            "§8Click to cancel", 0xFFFF8080
        );
    }

    public static MutableComponent styledCallback(Component visible, Runnable onAccept) {
        String id = ChatConfirmations.register(confirmed -> {
            if (confirmed) onAccept.run();});
        return visible.copy().withStyle(s -> s.withClickEvent(
            new ClickEvent.RunCommand("/fa_callback " + id + " yes")
        ));
    }
}
