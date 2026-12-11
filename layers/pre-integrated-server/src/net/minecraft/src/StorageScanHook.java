package net.minecraft.src;

import java.io.File;
import net.minecraft.client.Minecraft;

/**
 * Where StorageScanner reads loaded chunks, before 1.3: there is no integrated server, a singleplayer world is the
 * client's own and is ticked on the client's thread, so loaded chunks are read right there, from the in-game tick
 * (between world ticks, as from 1.3). Only the player's dimension is loaded: the other dimensions' spaces are read
 * from their region files. Installed once per world folder.
 */
public class StorageScanHook
{
    private static final StorageScanHook INSTANCE = new StorageScanHook();

    private static File installedOn;

    private World world;

    /** Follows the singleplayer world being played, starts the region file reader, and scans. Client thread, every tick. */
    static void install(Minecraft mc)
    {
        World local = mc.theWorld != null && !KirCompat.isRemote(mc.theWorld) ? mc.theWorld : null;
        File dir = local != null ? StorageCompat.saveDir(local) : null;

        if (dir == null ? installedOn != null : !dir.equals(installedOn))
        {
            StorageScanner.stop();
            installedOn = dir;

            if (dir != null)
            {
                StorageScanner.live = true;
                StorageScanner.start(dir, false);
            }
        }

        if (installedOn != null)
        {
            INSTANCE.world = local;
            StorageScanner.tick(INSTANCE);
            INSTANCE.world = null;
        }
    }

    /** Whether this client plays a singleplayer world (its own). */
    static boolean isLocal(Minecraft mc)
    {
        return mc.theWorld != null && !KirCompat.isRemote(mc.theWorld);
    }

    /** The client's world if it is that dimension's: the others aren't loaded before 1.3. */
    World world(int dim)
    {
        return this.world;
    }
}
