package me.valkeea.fishyaddons.command;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class ChatConfirmations {
    private static final long TTL = 60_000_000_000L;
    private static final Map<String, Confirmation> PENDING = new HashMap<>();

    private record Confirmation(Long timestamp, Consumer<Boolean> callback) {}

    public static String register(Consumer<Boolean> callback) {
        flush();
        String id = UUID.randomUUID().toString();
        PENDING.put(id, new Confirmation(System.nanoTime(), callback));
        return id;
    }

    public static boolean respond(String id, boolean accepted) {
        flush();
        
        var confirmation = PENDING.remove(id);
        if (confirmation == null) return false;

        confirmation.callback().accept(accepted);
        return true;
    }

    private static void flush() {
        long now = System.nanoTime();
        PENDING.entrySet().removeIf(entry -> now - entry.getValue().timestamp() > TTL);
    }

    private ChatConfirmations() {}
}
