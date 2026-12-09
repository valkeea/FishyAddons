package me.valkeea.fishyaddons.util.text;

import me.valkeea.fishyaddons.command.ChatConfirmations;
import me.valkeea.fishyaddons.tool.FishyMode;
import me.valkeea.fishyaddons.vconfig.ui.layout.Colors;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class ChatButton {
    private ChatButton() {}

    public static MutableComponent create(String command, String buttonText, int textColor) {
        return Component.literal(" [")
            .withStyle(s -> s.withColor(Colors.DISABLED_GREY))
            .append((Component.literal(buttonText))
            .withStyle(s -> s.withClickEvent(
                new ClickEvent.RunCommand(command)
            ).withColor(textColor)))
            .append(Component.literal("]").withStyle(s -> s.withColor(Colors.DISABLED_GREY)));
    }

    public static MutableComponent create(String command, String buttonText) {
        return create(command, buttonText, FishyMode.getCmdColor());
    }

    public static MutableComponent callback(Runnable onAccept, String buttonText) {
        String id = ChatConfirmations.register(confirmed -> {
            if (confirmed) onAccept.run(); });
        return create("/fa_callback " + id + " yes", buttonText);
    }

    public static MutableComponent cancelCallback(Runnable onDecline, String buttonText) {
        String id = ChatConfirmations.register(confirmed -> {
            if (!confirmed) onDecline.run(); });
        return create("/fa_callback " + id + " no", buttonText, 0xFFFF8080);
    }

    public static MutableComponent styledCallback(Component visible, Runnable onAccept) {
        String id = ChatConfirmations.register(confirmed -> {
            if (confirmed) onAccept.run();});
        return visible.copy().withStyle(s -> s.withClickEvent(
            new ClickEvent.RunCommand("/fa_callback " + id + " yes")
        ));
    }
}
