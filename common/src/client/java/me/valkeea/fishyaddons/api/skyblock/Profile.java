package me.valkeea.fishyaddons.api.skyblock;

import net.minecraft.client.Minecraft;

public class Profile {
    private static String userName = "";

    /** Return the current username or empty if not initialized */
    public static String getUserName() {
        return userName;
    }

    public static void init() {
        userName = Minecraft.getInstance().getUser().getName();
    }

    private Profile() {}
}
