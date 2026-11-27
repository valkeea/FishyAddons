package me.valkeea.fishyaddons.feature.skyblock;

import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import me.valkeea.fishyaddons.tool.RunDelayed;
import me.valkeea.fishyaddons.util.text.FromText;
import me.valkeea.fishyaddons.vconfig.annotation.VCListener;
import me.valkeea.fishyaddons.vconfig.annotation.VCModule;
import me.valkeea.fishyaddons.vconfig.api.BooleanKey;
import me.valkeea.fishyaddons.vconfig.api.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;

@VCModule
public final class NpcDialogue {
    private static final String TRAPPER = "\naccept the trapper's task to hunt the animal?";
    private static final String SELECT = "select an option: ";
    private static final String DUAL_START = "[";
    private static final String MULTI_START = "\n  ➜ [";

    private static final long BASE_DELAY = 650;
    private static final int RANDOM_DELAY_RANGE = 151;
    private static final Random RANDOM = new Random();

    private static volatile String pendingCommand;
    private static final AtomicReference<ClickEvent.Custom> pendingCustom = new AtomicReference<>();
    private static final AtomicBoolean CANCELLED = new AtomicBoolean(false);

    private static boolean multi;
    private static boolean dual;

    private NpcDialogue() {}

    @VCListener({BooleanKey.ACCEPT_NPC, BooleanKey.ACCEPT_NPC_MULTI})
    public static void refresh() {
        dual = Config.get(BooleanKey.ACCEPT_NPC);
        multi = Config.get(BooleanKey.ACCEPT_NPC_MULTI);
    }

    public static boolean isEnabled() {
        return dual || multi;
    }

    private static boolean isCandidate(String clean) {
        if (clean.startsWith(TRAPPER)) return dual;
        if (!clean.startsWith(SELECT)) return false;
        var s = clean.replaceFirst(SELECT, "");
        return (dual && s.startsWith(DUAL_START)) || (multi && s.startsWith(MULTI_START));
    }
    
    public static void checkForCommands(Component styled, String clean) {
        if (!isCandidate(clean)) return;

        var option = findAcceptButton(styled);
        if (option != null) {

            var runnable = FromText.findCommand(option);
            var custom = FromText.findCustomClickEvent(option);
            var timeStamp = String.valueOf(TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()));

            if ((runnable != null)) {
                pendingCommand = runnable;
                pendingCustom.set(null);
                CANCELLED.set(false);

                long delay = BASE_DELAY + RANDOM.nextInt(RANDOM_DELAY_RANGE);

                RunDelayed.run(() -> {
                    if (CANCELLED.get()) return;
                    Minecraft.getInstance().player.connection.sendCommand(runnable.replace("/", ""));
                }, delay, runnable + "_" + timeStamp);

            } else if (custom != null) {
                pendingCommand = null;
                pendingCustom.set(custom);
                CANCELLED.set(false);

                long delay = BASE_DELAY + RANDOM.nextInt(RANDOM_DELAY_RANGE);

                RunDelayed.run(() -> {
                    if (CANCELLED.get()) return;
                    Minecraft.getInstance().player.connection.getConnection().send(
                        new ServerboundCustomClickActionPacket(custom.id(), custom.payload()));
                }, delay, custom.id() + "_" + timeStamp);
            }
        }
    }

    public static void onManualClick(ClickEvent event) {
        if ((event instanceof ClickEvent.RunCommand rc && rc.command().equals(pendingCommand))
            || (event instanceof ClickEvent.Custom c && c.equals(pendingCustom.get()))) {
            CANCELLED.set(true);
        }
    }

    private static Component findAcceptButton(Component msg) {
        if (msg.getString().contains("[") &&
            (msg.getContents().toString().contains("§a") ||
            FromText.findNodeWithColor(msg, ChatFormatting.GREEN) != null)) {
            return msg;
        }

        for (var s : msg.getSiblings()) {
            var found = findAcceptButton(s);
            if (found != null) return found;
        }
        return null;
    }
}
