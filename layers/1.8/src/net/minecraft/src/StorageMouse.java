package net.minecraft.src;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/**
 * Selection mode's clicks (StorageSelection): they reach the stand-in controller through the Attack and Use Item
 * binds. Those may be keys (Attack on C, say), so while selecting, a left or right mouse button that no bind uses
 * gets a hidden key binding of its own: Minecraft counts every press of it (KeyBinding.onTick), so even a quick
 * click between two frames isn't missed. A button that is bound is left alone.
 *
 * Copy for 1.8.8 and 1.8.9 (layers/1.8), as 1.7.10's: KeyBinding's table (hash, keybindArray) and press count
 * (pressTime in 1.8) are private.
 */
final class StorageMouse
{
    private static final Field HASH = StorageReflection.findField(KeyBinding.class, "hash");
    private static final Field LIST = StorageReflection.findField(KeyBinding.class, "keybindArray");
    private static final Field PRESSES = StorageReflection.findField(KeyBinding.class, "pressTime");

    /** The hidden bindings on the left and right mouse buttons, while selecting (null: button is bound). */
    private static final KeyBinding[] binds = new KeyBinding[2];

    private StorageMouse()
    {
    }

    /** Puts a hidden binding on each mouse button no bind uses. Every frame: Controls rebuilds the table. */
    static void hook()
    {
        IntHashMap hash = (IntHashMap)StorageReflection.get(HASH, null);
        List list = (List)StorageReflection.get(LIST, null);

        if (hash == null || list == null)
        {
            return;
        }

        for (int b = 0; b < 2; b++)
        {
            int code = b - 100;
            Object bound = hash.lookup(code);

            if (bound == null)
            {
                if (binds[b] == null)
                {
                    // The constructor lists it for Controls; take it out of the list, keep it in the table.
                    binds[b] = KirCompat.newKeyBinding("Storage Spaces selection click " + b, code);
                    list.remove(binds[b]);
                }
                else
                {
                    hash.addKey(code, binds[b]);
                }

                try
                {
                    PRESSES.setInt(binds[b], 0);
                }
                catch (Exception e)
                {
                    // Left as it is: at worst one click too many.
                }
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
        IntHashMap hash = (IntHashMap)StorageReflection.get(HASH, null);

        for (int b = 0; b < 2; b++)
        {
            if (binds[b] != null && hash != null && hash.lookup(b - 100) == binds[b])
            {
                hash.removeObject(b - 100);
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
