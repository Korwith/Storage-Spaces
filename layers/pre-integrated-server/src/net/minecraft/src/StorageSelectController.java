package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * Swaps a stand-in for the player controller while a Storage Space is being selected (see StorageControllers):
 * left-click picks corner 1, right-click corner 2, and nothing is broken, placed, used or attacked. Copy for the
 * versions before 1.3, whose game swaps between several controllers (PlayerControllerSP, PlayerControllerCreative
 * from 1.0, PlayerControllerMP) and casts to the one it expects: the stand-in is a subclass of whichever is in use
 * and takes over its state. The stand-ins are Kirmod controllers to Kirmod (KirInteraction.Controller), so Kirmod
 * doesn't wrap them while they stand in.
 */
public final class StorageSelectController
{
    private static PlayerController original;
    private static PlayerController current;

    private StorageSelectController()
    {
    }

    /** Swaps the stand-in in; false if it can't be (no controller, or another mod's). */
    static boolean begin(Minecraft mc)
    {
        end(mc);
        PlayerController real = mc.playerController;
        Class base = real != null ? StorageControllers.vanillaClass(real) : null;
        PlayerController stand = base != null ? StorageControllers.standIn(mc, base) : null;

        if (stand == null)
        {
            return false;
        }

        try
        {
            StorageReflection.copyFields(base, real, stand);
        }
        catch (Exception e)
        {
            KirUtil.log("Storage Spaces: can't stand in for the player controller", e);
            return false;
        }

        original = real;
        current = stand;
        mc.playerController = stand;
        return true;
    }

    /** Puts the real controller back, unless the game replaced the stand-in itself (a new world, a game mode change). */
    static void end(Minecraft mc)
    {
        if (current != null && mc.playerController == current)
        {
            mc.playerController = original;
        }

        current = null;
        original = null;
    }

    /** Whether the stand-in is still the game's controller. */
    static boolean isActive(Minecraft mc)
    {
        return current != null && mc.playerController == current;
    }

    /* What every stand-in does (StorageControllers). */

    static void leftClick(int x, int y, int z)
    {
        StorageSelection.setCorner(0, x, y, z);
    }

    static boolean rightClick(int x, int y, int z)
    {
        StorageSelection.setCorner(1, x, y, z);
        return true;
    }

    static float reach()
    {
        return (float)StorageData.reach;
    }
}
