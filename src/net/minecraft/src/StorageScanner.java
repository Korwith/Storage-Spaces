package net.minecraft.src;

import java.io.DataInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;

/**
 * Reads container contents of a singleplayer world, so nothing has to be opened:
 * <ul>
 * <li>loaded chunks: the live tile entities, read on the world's own thread (StorageScanHook: from 1.3 the
 * integrated server's, as one of its tickables, so it runs between world ticks and never races the game; before
 * 1.3 the client's, whose world is the saved world);</li>
 * <li>unloaded chunks: the chunk NBT in the save's region files, read on a background thread.</li>
 * </ul>
 * Results go to a queue that the client thread merges into StorageData.
 */
public final class StorageScanner
{
    /** What to scan: {dim, x1, y1, z1, x2, y2, z2} per space. */
    public static volatile int[][] jobs = new int[0][];
    public static volatile long interval = 2000L;
    public static final ConcurrentLinkedQueue results = new ConcurrentLinkedQueue();

    private static FileReader reader;
    /** False when loaded chunks can't be read (the world's tick couldn't be hooked); the region files are still read. */
    public static boolean live;

    private static volatile long lastScan;

    private StorageScanner() {}

    /** The outcome of scanning some chunks of one area. */
    public static class Result
    {
        int dim;
        int[] area;
        List chunks = new ArrayList();
        List found = new ArrayList();
        /** Containers known before this time and missing from the scanned chunks are gone. */
        long time;
        boolean fromSave;
    }

    /** Hooks into the singleplayer world being played, if it changed (see StorageScanHook). Client thread, every tick. */
    public static void install(Minecraft mc)
    {
        StorageScanHook.install(mc);
    }

    /** Whether loaded chunks are read from this client's own singleplayer world (no chest has to be opened). */
    public static boolean serverSide(Minecraft mc)
    {
        return live && StorageScanHook.isLocal(mc);
    }

    /** Starts reading the region files of a singleplayer world's folder (readAll: every chunk, loaded or not). */
    static void start(File saveDir, boolean readAll)
    {
        reader = new FileReader(saveDir, readAll);
        reader.start();
    }

    public static void stop()
    {
        if (reader != null)
        {
            reader.running = false;
            reader.interrupt();
            reader = null;
        }

        live = false;
        results.clear();
    }

    /** Asks for a scan as soon as possible (after a space is added or changed). */
    public static void poke()
    {
        lastScan = 0L;

        if (reader != null)
        {
            reader.lastRun = 0L;
            reader.interrupt();
        }
    }

    /**
     * Scans the loaded chunks of every space, at most once per interval. On the world's own thread, between world
     * ticks (StorageScanHook calls it); world(dim) gives the world of a dimension there, or null if it isn't loaded.
     */
    static void tick(StorageScanHook hook)
    {
        long now = System.currentTimeMillis();

        if (now - lastScan < interval)
        {
            return;
        }

        lastScan = now;
        int[][] js = jobs;
        List unloaded = new ArrayList();

        for (int j = 0; j < js.length; j++)
        {
            int[] job = js[j];

            try
            {
                World world = hook.world(job[0]);

                if (world != null && StorageSpacesMod.worldDim(world) == job[0])
                {
                    scanLoaded(world, job, now, unloaded);
                }
                else
                {
                    // The dimension isn't loaded (before 1.3 only the player's is): its region files have it all.
                    List all = new ArrayList();

                    for (int cx = job[1] >> 4; cx <= job[4] >> 4; cx++)
                    {
                        for (int cz = job[3] >> 4; cz <= job[6] >> 4; cz++)
                        {
                            all.add(new int[] {cx, cz});
                        }
                    }

                    unloaded.add(new Object[] {job, all});
                }
            }
            catch (Throwable t)
            {
                // A modded tile entity that throws shouldn't take the game down.
                System.out.println("Storage Spaces: scan failed: " + t);
            }
        }

        if (reader != null)
        {
            reader.unloaded = unloaded;
        }
    }

    private static void scanLoaded(World world, int[] job, long now, List unloaded)
    {
        Result res = new Result();
        res.dim = job[0];
        res.area = new int[] {job[1], job[2], job[3], job[4], job[5], job[6]};
        res.time = now;
        List missing = new ArrayList();
        IChunkProvider provider = StorageCompat.chunkProvider(world);

        for (int cx = job[1] >> 4; cx <= job[4] >> 4; cx++)
        {
            for (int cz = job[3] >> 4; cz <= job[6] >> 4; cz++)
            {
                if (!provider.chunkExists(cx, cz))
                {
                    missing.add(new int[] {cx, cz});
                    continue;
                }

                Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
                res.chunks.add(Long.valueOf(StorageData.chunkKey(cx, cz)));
                Iterator it = StorageCompat.tileEntities(chunk).iterator();

                while (it.hasNext())
                {
                    TileEntity te = (TileEntity)it.next();

                    if (!(te instanceof IInventory) || KirCompat.isInvalid(te) || StorageCompat.isEnderChest(te))
                    {
                        continue;
                    }

                    int x = KirCompat.tileX(te);
                    int y = KirCompat.tileY(te);
                    int z = KirCompat.tileZ(te);

                    if (x < job[1] || y < job[2] || z < job[3] || x > job[4] || y > job[5] || z > job[6])
                    {
                        continue;
                    }

                    IInventory inv = (IInventory)te;
                    int n = inv.getSizeInventory();
                    ItemStack[] stacks = new ItemStack[n];

                    for (int i = 0; i < n; i++)
                    {
                        ItemStack s = inv.getStackInSlot(i);
                        stacks[i] = s != null ? s.copy() : null;
                    }

                    StorageData.Record r = new StorageData.Record();
                    r.dim = job[0];
                    r.x = x;
                    r.y = y;
                    r.z = z;
                    r.kind = kindOf(te);
                    r.slots = n;
                    r.seen = now;
                    r.setStacks(stacks);
                    res.found.add(r);
                }
            }
        }

        results.add(res);

        if (!missing.isEmpty())
        {
            unloaded.add(new Object[] {job, missing});
        }
    }

    public static int kindOf(TileEntity te)
    {
//#if MC < b1.2
        // No dispensers before Beta 1.2.
        return te instanceof TileEntityChest ? 0 : (te instanceof TileEntityFurnace ? 2 : 4);
//#else
        return te instanceof TileEntityChest ? 0 : (te instanceof TileEntityDispenser ? 1 : (te instanceof TileEntityFurnace ? 2 : (StorageCompat.isBrewingStand(te) ? 3 : 4)));
//#endif
    }

    /** The file a chunk is saved in, in a dimension's folder. */
    static File chunkFile(File dir, int cx, int cz)
    {
//#if MC < b1.3
        // Alpha keeps each chunk in a gzipped file of its own (McRegion came with Beta 1.3), named as its
        // ChunkLoader names it.
        return new File(dir, Integer.toString(cx & 63, 36) + "/" + Integer.toString(cz & 63, 36) + "/c." + Integer.toString(cx, 36) + "." + Integer.toString(cz, 36) + ".dat");
//#else
        // McRegion (.mcr) before 1.2, Anvil (.mca) from 1.2.
        return new File(dir, "region/r." + (cx >> 5) + "." + (cz >> 5) + StorageCompat.REGION_EXTENSION);
//#endif
    }

    /** A saved chunk's Level tag, or null if it isn't saved. Fails on one being written or a damaged region. */
    static NBTTagCompound readLevel(File dir, int cx, int cz) throws java.io.IOException
    {
        File file = chunkFile(dir, cx, cz);

        // RegionFileCache would create a missing file.
        if (!file.exists())
        {
            return null;
        }

//#if MC < b1.3
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new java.util.zip.GZIPInputStream(new java.io.FileInputStream(file))));
//#else
        DataInputStream in = RegionFileCache.getChunkInputStream(dir, cx, cz);

        if (in == null)
        {
            return null;
        }
//#endif

        NBTTagCompound root = StorageCompat.readNBT(in);
        in.close();
        return root.getCompoundTag("Level");
    }

    /**
     * Reads containers of unloaded chunks from the save's region files, every 20 seconds (sooner
     * when poked). Only reads files: no world state is touched from this thread.
     */
    static class FileReader extends Thread
    {
        private final File saveDir;
        /** Without the world hook nothing says which chunks are loaded, so every chunk is read. */
        private final boolean readAll;
        volatile boolean running = true;
        volatile long lastRun;
        /** From the world's thread: {job, List of int[]{cx, cz}} for chunks that aren't loaded. */
        volatile List unloaded;

        FileReader(File saveDir, boolean readAll)
        {
            super("Storage Spaces region reader");
            this.saveDir = saveDir;
            this.readAll = readAll;
            setDaemon(true);
            setPriority(Thread.MIN_PRIORITY);
        }

        public void run()
        {
            while (running)
            {
                try
                {
                    Thread.sleep(lastRun == 0L ? 1500L : 1000L);
                }
                catch (InterruptedException e)
                {
                    // Poked or stopped.
                }

                if (!running || System.currentTimeMillis() - lastRun < 20000L)
                {
                    continue;
                }

                lastRun = System.currentTimeMillis();
                List work = readAll ? everyChunk() : unloaded;
                StorageFarmScanner.readSave(this);

                if (work == null)
                {
                    lastRun = 0L;
                    continue;
                }

                for (int i = 0; i < work.size() && running; i++)
                {
                    Object[] w = (Object[])work.get(i);
                    readJob((int[])w[0], (List)w[1]);
                }
            }
        }

        private List everyChunk()
        {
            List work = new ArrayList();
            int[][] js = jobs;

            for (int j = 0; j < js.length; j++)
            {
                List chunks = new ArrayList();

                for (int cx = js[j][1] >> 4; cx <= js[j][4] >> 4; cx++)
                {
                    for (int cz = js[j][3] >> 4; cz <= js[j][6] >> 4; cz++)
                    {
                        chunks.add(new int[] {cx, cz});
                    }
                }

                work.add(new Object[] {js[j], chunks});
            }

            return work;
        }

        /** The save's folder of a dimension's chunks. */
        File dimDir(int dim)
        {
            return dim == 0 ? saveDir : new File(saveDir, "DIM" + dim);
        }

        void readJob(int[] job, List chunks)
        {
            File dir = dimDir(job[0]);
            Result res = new Result();
            res.dim = job[0];
            res.area = new int[] {job[1], job[2], job[3], job[4], job[5], job[6]};
            res.fromSave = true;
            res.time = Long.MAX_VALUE;

            for (int i = 0; i < chunks.size(); i++)
            {
                int[] c = (int[])chunks.get(i);

                try
                {
                    NBTTagCompound level = readLevel(dir, c[0], c[1]);

                    if (level == null)
                    {
                        continue;
                    }

                    long time = chunkFile(dir, c[0], c[1]).lastModified();
                    res.time = Math.min(res.time, time);
                    res.chunks.add(Long.valueOf(StorageData.chunkKey(c[0], c[1])));
                    readChunk(level, job, time, res.found);
                }
                catch (Exception e)
                {
                    // A chunk being written or a damaged region; try again next round.
                }

                Thread.yield();
            }

            if (!res.chunks.isEmpty())
            {
                results.add(res);
            }
        }

        private static void readChunk(NBTTagCompound level, int[] job, long time, List found)
        {
            NBTTagList tes = StorageCompat.compoundList(level, "TileEntities");

            for (int i = 0; i < tes.tagCount(); i++)
            {
                NBTTagCompound te = StorageCompat.compoundAt(tes, i);

                if (!te.hasKey("Items"))
                {
                    continue;
                }

                String id = te.getString("id");

                if (id.equals("EnderChest"))
                {
                    continue;
                }

                int x = te.getInteger("x");
                int y = te.getInteger("y");
                int z = te.getInteger("z");

                if (x < job[1] || y < job[2] || z < job[3] || x > job[4] || y > job[5] || z > job[6])
                {
                    continue;
                }

                int kind = id.equals("Chest") ? 0 : (id.equals("Trap") ? 1 : (id.equals("Furnace") ? 2 : (id.equals("Cauldron") ? 3 : 4)));
                int slots = kind == 0 ? 27 : (kind == 1 ? 9 : (kind == 2 ? 3 : (kind == 3 ? 4 : 0)));
                NBTTagList items = StorageCompat.compoundList(te, "Items");
                List stacks = new ArrayList();

                for (int k = 0; k < items.tagCount(); k++)
                {
                    NBTTagCompound it = StorageCompat.compoundAt(items, k);
                    int slot = it.getByte("Slot") & 255;
                    slots = Math.max(slots, slot + 1);
//#if MC < 1.8
                    int itemId = it.getShort("id");
//#else
                    // 1.8 saves an item by name ("minecraft:torch"); a number in a world from before.
                    int itemId = it.getShort("id");

                    if (it.hasKey("id", 8))
                    {
                        Item named = Item.getByNameOrId(it.getString("id"));
                        itemId = named != null ? Item.getIdFromItem(named) : 0;
                    }
//#endif

                    if (itemId > 0 && KirCompat.item(itemId) != null)
                    {
                        stacks.add(KirCompat.stack(itemId, it.getByte("Count"), it.getShort("Damage")));
                    }
                }

                StorageData.Record r = new StorageData.Record();
                r.dim = job[0];
                r.x = x;
                r.y = y;
                r.z = z;
                r.kind = kind;
                r.slots = slots;
                r.seen = time;
                r.fromSave = true;
                r.setStacks((ItemStack[])stacks.toArray(new ItemStack[stacks.size()]));
                found.add(r);
            }
        }
    }
}
