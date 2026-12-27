package net.minecraft.src;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;

/**
 * Counts what grows in the farms:
 * <ul>
 * <li>chunks the client has: its own blocks, on the client thread, a little each frame (so this works on servers
 * too: unlike a chest's contents, crops are sent to every player near them);</li>
 * <li>in singleplayer, the farms' other chunks: from the save, on StorageScanner's region reader thread.</li>
 * </ul>
 */
final class StorageFarmScanner
{
    /** The longest a frame spends counting (at least one chunk of a farm is, though). */
    private static final long BUDGET = 1000000L;

    /** Chunks of farms the client doesn't have, for the region reader: Object[] {farm, area, chunk {x, z}}. */
    static volatile List unloaded = new ArrayList();
    /** From the region reader: Object[] {farm, area, chunk key, counts}. */
    private static final ConcurrentLinkedQueue results = new ConcurrentLinkedQueue();

    /** This pass' chunks still to count, as in unloaded, and those found missing so far. */
    private static final LinkedList queue = new LinkedList();
    private static List missing = new ArrayList();
    private static boolean passing;
    private static long lastPass;

    private StorageFarmScanner() {}

    /** Blocks by world coordinates; anything out of reach is air. */
    abstract static class Blocks
    {
        abstract int id(int x, int y, int z);

        abstract int meta(int x, int y, int z);
    }

    /** {dim, x1, y1, z1, x2, y2, z2}, as StorageScanner's jobs. */
    static int[] area(StorageFarms.Farm f)
    {
        return new int[] {f.dim, f.x1, f.y1, f.z1, f.x2, f.y2, f.z2};
    }

    /** Scans again as soon as possible. */
    static void poke()
    {
        lastPass = 0L;
        passing = false;
        queue.clear();
    }

    /** Forgets everything under way: another world, or farms were turned off. */
    static void clear()
    {
        poke();
        missing = new ArrayList();
        unloaded = new ArrayList();
        results.clear();
    }

    /** Every frame, on the client thread. */
    static void tick(Minecraft mc)
    {
        Object[] r;

        while ((r = (Object[])results.poll()) != null)
        {
            StorageFarms.merge((StorageFarms.Farm)r[0], (int[])r[1], (Long)r[2], (StorageFarms.Counts)r[3]);
        }

        long now = System.currentTimeMillis();

        if (!passing)
        {
            if (StorageFarms.farms.isEmpty())
            {
                unloaded = new ArrayList();
                return;
            }

            if (now - lastPass < StorageData.refresh * 1000L)
            {
                return;
            }

            lastPass = now;
            passing = true;
            missing = new ArrayList();

            for (int i = 0; i < StorageFarms.farms.size(); i++)
            {
                StorageFarms.Farm f = (StorageFarms.Farm)StorageFarms.farms.get(i);
                int[] a = area(f);

                for (int cx = f.x1 >> 4; cx <= f.x2 >> 4; cx++)
                {
                    for (int cz = f.z1 >> 4; cz <= f.z2 >> 4; cz++)
                    {
                        queue.add(new Object[] {f, a, new int[] {cx, cz}});
                    }
                }
            }
        }

        long start = System.nanoTime();
        Blocks world = new WorldBlocks(mc.theWorld);
        int dim = StorageSpacesMod.playerDim(mc);

        while (!queue.isEmpty())
        {
            Object[] job = (Object[])queue.removeFirst();
            int[] a = (int[])job[1];
            int[] c = (int[])job[2];

            if (a[0] != dim || !loaded(mc.theWorld, c[0], c[1]))
            {
                missing.add(job);
                continue;
            }

            StorageFarms.Counts n = count(world, a, c[0], c[1]);
            n.seen = now;
            StorageFarms.merge((StorageFarms.Farm)job[0], a, Long.valueOf(StorageData.chunkKey(c[0], c[1])), n);

            if (System.nanoTime() - start > BUDGET)
            {
                return;
            }
        }

        passing = false;
        unloaded = missing;
        StorageFarms.updateMarks();
    }

    /** Whether the client has a chunk's blocks. Asked of the provider first: before 1.3 getting a chunk would load it. */
    private static boolean loaded(World world, int cx, int cz)
    {
        return StorageCompat.chunkProvider(world).chunkExists(cx, cz) && StorageCompat.hasBlockData(world.getChunkFromChunkCoords(cx, cz));
    }

    /**
     * Counts one chunk of an area. A plant is the farm's when it or the soil under it is in the area, so it doesn't
     * matter whether the corners were picked on the crops or on the farmland.
     */
    static StorageFarms.Counts count(Blocks b, int[] a, int cx, int cz)
    {
        StorageFarms.Counts n = new StorageFarms.Counts();
        int[] max = new int[4096];
        java.util.Arrays.fill(max, -1);

        for (int x = Math.max(a[1], cx << 4); x <= Math.min(a[4], (cx << 4) + 15); x++)
        {
            for (int z = Math.max(a[3], cz << 4); z <= Math.min(a[6], (cz << 4) + 15); z++)
            {
                int soil = b.id(x, a[2] - 1, z);

                for (int y = a[2]; y <= a[5] + 1; y++)
                {
                    int id = b.id(x, y, z);
                    plot(n, b, a, x, y, z, soil, id, max);
                    soil = id;
                }
            }
        }

        return n;
    }

    /** Counts what is on one block of soil. max remembers StorageFarms.maxStage by id (-1: not asked yet). */
    private static void plot(StorageFarms.Counts n, Blocks b, int[] a, int x, int y, int z, int soil, int id, int[] max)
    {
        if (soil == StorageFarms.FARMLAND)
        {
            n.farmland++;

            if (b.meta(x, y - 1, z) == 0)
            {
                n.dry++;
            }

            if (id == 0)
            {
                n.empty++;
            }
        }
        else if (soil == StorageFarms.SOUL_SAND && id == 0)
        {
            n.emptySoul++;
        }

        if (id <= 0 || id >= max.length)
        {
            return;
        }

        if (id == StorageFarms.PUMPKIN)
        {
            n.pumpkins++;
            return;
        }

        if (id == StorageFarms.MELON)
        {
            n.melons++;
            return;
        }

        if (max[id] < 0)
        {
            max[id] = StorageFarms.maxStage(id);
        }

        if (max[id] == 0)
        {
            return;
        }

        if (StorageFarms.isColumn(id))
        {
            // One plant however tall, counted at its lowest block.
            if (soil != id)
            {
                int height = 1;

                while (height < 3 && b.id(x, y + height, z) == id)
                {
                    height++;
                }

                n.add(id, height - 1);
            }
        }
        else if (id != StorageFarms.COCOA || y <= a[5])
        {
            // Cocoa hangs on a log's side: it has no soil below to be in the area for it.
            n.add(id, StorageFarms.stage(id, b.meta(x, y, z)));
        }
    }

    /**
     * What an area being selected holds: {plants, plots, x1, y1, z1, x2, y2, z2} (the box around them, soil and
     * all), or null when it is bigger than limit blocks. From the chunks the client has.
     */
    static int[] survey(World world, int[] box, long limit)
    {
        if ((box[3] - box[0] + 1L) * (box[4] - box[1] + 2L) * (box[5] - box[2] + 1L) > limit)
        {
            return null;
        }

        Blocks b = new WorldBlocks(world);
        int[] out = new int[] {0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

        for (int x = box[0]; x <= box[3]; x++)
        {
            for (int z = box[2]; z <= box[5]; z++)
            {
                if (!loaded(world, x >> 4, z >> 4))
                {
                    continue;
                }

                int soil = b.id(x, box[1] - 1, z);

                for (int y = box[1]; y <= box[4] + 1; y++)
                {
                    int id = b.id(x, y, z);
                    boolean plant = StorageFarms.maxStage(id) > 0 && (id != StorageFarms.COCOA || y <= box[4]);

                    if (plant || soil == StorageFarms.FARMLAND)
                    {
                        // Cane on cane is the same plant.
                        boolean counted = !(StorageFarms.isColumn(id) && soil == id);
                        out[0] += plant && counted ? 1 : 0;
                        out[1] += counted && (plant || id == 0) ? 1 : 0;
                        out[2] = Math.min(out[2], x);
                        out[3] = Math.min(out[3], id == StorageFarms.COCOA ? y : y - 1);
                        out[4] = Math.min(out[4], z);
                        out[5] = Math.max(out[5], x);
                        out[6] = Math.max(out[6], y);
                        out[7] = Math.max(out[7], z);
                    }

                    soil = id;
                }
            }
        }

        return out;
    }

    private static class WorldBlocks extends Blocks
    {
        private final World world;

        WorldBlocks(World world)
        {
            this.world = world;
        }

        int id(int x, int y, int z)
        {
            return KirCompat.blockIdAt(world, x, y, z);
        }

        int meta(int x, int y, int z)
        {
//#if MC < 1.8
            return world.getBlockMetadata(x, y, z);
//#else
            net.minecraft.block.state.IBlockState state = world.getBlockState(new BlockPos(x, y, z));
            return state.getBlock().getMetaFromState(state);
//#endif
        }
    }

    // ---------------------------------------------------------------- the save

    /** Reads the farms' chunks the client doesn't have. On the region reader's thread, which stops it between chunks. */
    static void readSave(StorageScanner.FileReader reader)
    {
        List work = unloaded;

        for (int i = 0; i < work.size() && reader.running; i++)
        {
            Object[] job = (Object[])work.get(i);
            int[] a = (int[])job[1];
            int[] c = (int[])job[2];

            try
            {
                File dir = reader.dimDir(a[0]);
                NBTTagCompound level = StorageScanner.readLevel(dir, c[0], c[1]);

                if (level != null)
                {
                    StorageFarms.Counts n = count(new SavedBlocks(level), a, c[0], c[1]);
                    n.seen = StorageScanner.chunkFile(dir, c[0], c[1]).lastModified();
                    n.fromSave = true;

                    if (reader.running)
                    {
                        results.add(new Object[] {job[0], a, Long.valueOf(StorageData.chunkKey(c[0], c[1])), n});
                    }
                }
            }
            catch (Exception e)
            {
                // A chunk being written or a damaged region; try again next round.
            }

            Thread.yield();
        }
    }

    /** One saved chunk: Anvil's sections of 16 (from 1.2), or the single 128-high arrays before. */
    private static class SavedBlocks extends Blocks
    {
        private final byte[][] blocks = new byte[16][];
        private final byte[][] add = new byte[16][];
        private final byte[][] data = new byte[16][];
        private byte[] flatBlocks;
        private byte[] flatData;

        SavedBlocks(NBTTagCompound level)
        {
            if (!level.hasKey("Sections"))
            {
                flatBlocks = level.getByteArray("Blocks");
                flatData = level.getByteArray("Data");
                return;
            }

            NBTTagList sections = StorageCompat.compoundList(level, "Sections");

            for (int i = 0; i < sections.tagCount(); i++)
            {
                NBTTagCompound s = StorageCompat.compoundAt(sections, i);
                int y = s.getByte("Y") & 15;
                blocks[y] = s.getByteArray("Blocks");
                data[y] = s.getByteArray("Data");
                add[y] = s.hasKey("Add") ? s.getByteArray("Add") : null;
            }
        }

        int id(int x, int y, int z)
        {
            if (y < 0 || y > 255)
            {
                return 0;
            }

            if (flatBlocks != null)
            {
                int i = flat(x, y, z);
                return y < 128 && i < flatBlocks.length ? flatBlocks[i] & 255 : 0;
            }

            byte[] b = blocks[y >> 4];
            int i = index(x, y, z);
            return b == null ? 0 : b[i] & 255 | (add[y >> 4] != null ? nibble(add[y >> 4], i) << 8 : 0);
        }

        int meta(int x, int y, int z)
        {
            if (y < 0 || y > 255)
            {
                return 0;
            }

            if (flatBlocks != null)
            {
                int i = flat(x, y, z);
                return y < 128 && i >> 1 < flatData.length ? nibble(flatData, i) : 0;
            }

            return data[y >> 4] == null ? 0 : nibble(data[y >> 4], index(x, y, z));
        }

        private static int flat(int x, int y, int z)
        {
            return (x & 15) << 11 | (z & 15) << 7 | y;
        }

        private static int index(int x, int y, int z)
        {
            return (y & 15) << 8 | (z & 15) << 4 | x & 15;
        }

        private static int nibble(byte[] a, int i)
        {
            return (i & 1) == 0 ? a[i >> 1] & 15 : a[i >> 1] >> 4 & 15;
        }
    }
}
