package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * Selection mode's clicks (StorageSelection), copy for the versions before 1.0 (layers/pre-1.0): Beta 1.6.6, Beta
 * 1.7.3 and Alpha have no Attack or Use Item binds, the left and right mouse buttons always reach the controller, so
 * nothing has to be hooked.
 */
final class StorageMouse
{
    private StorageMouse()
    {
    }

    static void hook()
    {
    }

    static void unhook()
    {
    }

    static boolean clicked(int b)
    {
        return false;
    }

    static String clickName(Minecraft mc, int b)
    {
        return b == 0 ? "left-click" : "right-click";
    }
}
