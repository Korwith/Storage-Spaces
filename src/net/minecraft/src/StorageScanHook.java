package net.minecraft.src;

import java.io.File;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/**
 * Where StorageScanner reads loaded chunks: from 1.3 on the integrated server's thread, as one of its tickables, so
 * it runs between world ticks and never races the game (layers/pre-integrated-server has the copy for the versions
 * before 1.3, which read the client's own world). Installed once per server.
 */
public class StorageScanHook extends StorageTickable
{
    private static MinecraftServer installedOn;
    private static StorageScanHook instance;

    private volatile boolean dead;

    /** Hooks into the integrated server (once per server) and starts the region file reader. Client thread. */
    static void install(Minecraft mc)
    {
        MinecraftServer server = mc.getIntegratedServer();

        if (server == installedOn)
        {
            return;
        }

        if (instance != null)
        {
            instance.dead = true;
            instance = null;
        }

        StorageScanner.stop();
        installedOn = server;

        if (server == null)
        {
            return;
        }

        instance = new StorageScanHook();

        try
        {
            Field f = StorageCompat.serverTickables();
            List old = (List)f.get(server);
            // The server iterates this list every tick; a copy-on-write list swapped in whole can't
            // throw a ConcurrentModificationException at it.
            CopyOnWriteArrayList list = new CopyOnWriteArrayList(old);
            list.add(instance);
            f.set(server, list);
            StorageScanner.live = true;
        }
        catch (Throwable t)
        {
            System.out.println("Storage Spaces: can't hook the server tick, loaded chunks will only update when chests are opened (" + t + ")");
        }

        StorageScanner.start(new File(KirCompat.gameDir(), "saves/" + server.getFolderName()), !StorageScanner.live);
    }

    /** Whether this client runs the world it plays (the integrated server). */
    static boolean isLocal(Minecraft mc)
    {
        return mc.getIntegratedServer() != null;
    }

    /** The server's world of a dimension (a dimension it doesn't have gives another one, which the scanner skips). */
    World world(int dim)
    {
        MinecraftServer server = installedOn;
        return server != null ? server.worldServerForDimension(dim) : null;
    }

    protected void tick()
    {
        if (!this.dead)
        {
            StorageScanner.tick(this);
        }
    }
}
