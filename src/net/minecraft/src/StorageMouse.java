package net.minecraft.src;

import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/**
 * Selection mode's clicks (StorageSelection): they reach the stand-in controller through the Attack and Use Item
 * binds. Those may be keys (Attack on C, say), so while selecting, a left or right mouse button that no bind uses
 * gets a hidden key binding of its own: Minecraft counts every press of it (KeyBinding.onTick), so even a quick
 * click between two frames isn't missed. A button that is bound is left alone.
 *
 * Copy for 1.0 to 1.6.4, where KeyBinding's table is public (versions/1.7.10 has its own; Beta 1.7.3's has no
 * Attack or Use Item binds, its mouse buttons always click).
 */
final class StorageMouse
{
    /** The hidden bindings on the left and right mouse buttons, while selecting (null: button is bound). */
    private static final KeyBinding[] binds = new KeyBinding[2];

    private StorageMouse()
    {
    }

    /** Puts a hidden binding on each mouse button no bind uses. Every frame: Controls rebuilds the table. */
    static void hook()
    {
        for (int b = 0; b < 2; b++)
        {
            int code = b - 100;
            Object bound = KeyBinding.hash.lookup(code);

            if (bound == null)
            {
                if (binds[b] == null)
                {
                    // The constructor lists it for Controls; take it out of the list, keep it in the table.
                    binds[b] = KirCompat.newKeyBinding("Storage Spaces selection click " + b, code);
                    KeyBinding.keybindArray.remove(binds[b]);
                }
                else
                {
                    KeyBinding.hash.addKey(code, binds[b]);
                }

                binds[b].pressTime = 0;
            }
            else if (bound != binds[b])
            {
                // A real bind took the button: it reaches the controller itself.
                binds[b] = null;
            }
        }
    }

    static void unhook()
    {
        for (int b = 0; b < 2; b++)
        {
            if (binds[b] != null && KeyBinding.hash.lookup(b - 100) == binds[b])
            {
                KeyBinding.hash.removeObject(b - 100);
            }

            binds[b] = null;
        }
    }

    /** Whether mouse button b (0 left, 1 right) was clicked through its hidden binding since the last call. */
    static boolean clicked(int b)
    {
        KeyBinding k = binds[b];
        boolean clicked = false;

        while (k != null && k.isPressed())
        {
            clicked = true;
        }

        return clicked;
    }

    /** "left-click", "left-click or C" when Attack is on a key, or just "C" when the button belongs to another bind. */
    static String clickName(Minecraft mc, int b)
    {
        int code = KirCompat.keyCode(b == 0 ? mc.gameSettings.keyBindAttack : mc.gameSettings.keyBindUseItem);
        String name = b == 0 ? "left-click" : "right-click";

        if (code == b - 100)
        {
            return name;
        }

        String key = code >= 0 ? Keyboard.getKeyName(code) : "mouse " + (code + 101);
        return binds[b] != null ? name + " or " + key : "press " + key + " on";
    }
}
