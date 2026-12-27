package net.minecraft.src;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The farm section's data: the named farms of the current world or server and what was last seen growing in them.
 * Separate from the storage spaces (StorageData), whose files and totals farms never touch: each world's farms are in
 * config/StorageSpaces/farms/. A farm is an area like a space is, so selecting, outlines and renaming are shared.
 *
 * What grows is kept per chunk (Counts), so a chunk that unloads keeps its last known crops. Only used on the client
 * thread. The whole section can be turned off (StorageData.farms); its data stays on disk.
 */
final class StorageFarms
{
    static final int WHEAT = 59;
    static final int FARMLAND = 60;
    static final int CACTUS = 81;
    static final int REED = 83;
    static final int PUMPKIN = 86;
    static final int SOUL_SAND = 88;
    static final int MELON = 103;
    static final int PUMPKIN_STEM = 104;
    static final int MELON_STEM = 105;
    static final int NETHER_WART = 115;
    static final int COCOA = 127;
    static final int CARROTS = 141;
    static final int POTATOES = 142;

    /** The most stages a crop goes through (wheat: 0 to 7). */
    static final int STAGES = 8;

    static final List farms = new ArrayList();
    /** Bumped whenever farms or their crops change, so cached stats know to recompute. */
    static int version;
    private static boolean dirty;
    private static int nextId = 1;
    private static String worldKey;
    private static final Map statsCache = new HashMap();
    private static int statsVersion = -1;

    private StorageFarms() {}

    static class Farm extends StorageData.Space
    {
        /** Chunk key (Long) -> Counts. */
        final Map chunks = new HashMap();
        /** Average growth (0 to 1) growing is measured from: the lowest since markTime. */
        float mark;
        long markTime;

        int chunkCount()
        {
            return ((x2 >> 4) - (x1 >> 4) + 1) * ((z2 >> 4) - (z1 >> 4) + 1);
        }
    }

    /** What grows in one chunk of a farm. */
    static class Counts
    {
        /** Block id (Integer) -> int[STAGES]: plants at each stage. */
        final Map crops = new HashMap();
        int pumpkins;
        int melons;
        int farmland;
        int dry;
        /** Farmland with nothing on it, and the same for soul sand (which only counts where nether wart is grown). */
        int empty;
        int emptySoul;
        long seen;
        boolean fromSave;

        void add(int crop, int stage)
        {
            Integer k = Integer.valueOf(crop);
            int[] n = (int[])crops.get(k);

            if (n == null)
            {
                crops.put(k, n = new int[STAGES]);
            }

            n[stage]++;
        }

        boolean same(Counts o)
        {
            if (o == null || pumpkins != o.pumpkins || melons != o.melons || farmland != o.farmland || dry != o.dry || empty != o.empty || emptySoul != o.emptySoul || crops.size() != o.crops.size())
            {
                return false;
            }

            Iterator it = crops.entrySet().iterator();

            while (it.hasNext())
            {
                Map.Entry e = (Map.Entry)it.next();

                if (!Arrays.equals((int[])e.getValue(), (int[])o.crops.get(e.getKey())))
                {
                    return false;
                }
            }

            return true;
        }
    }

    /** One kind of crop, added up. */
    static class Crop
    {
        final int id;
        final int[] stages = new int[STAGES];
        int plants;
        /** Harvestable: fully grown plants, or for stems the pumpkins or melons lying in the farm. */
        int ready;

        Crop(int id)
        {
            this.id = id;
        }

        float growth()
        {
            return plants > 0 ? grown() / plants : 0.0F;
        }

        /** Growth summed over the plants (each 0 to 1). */
        float grown()
        {
            int max = maxStage(id);
            float sum = 0.0F;

            for (int i = 0; i <= max; i++)
            {
                sum += stages[i] * i / (float)max;
            }

            return sum;
        }

        float readyShare()
        {
            return plants > 0 ? Math.min(1.0F, ready / (float)plants) : 0.0F;
        }
    }

    /** Totals over one farm, or all of them. */
    static class Stats
    {
        /** Crops, the most planted first. */
        final List crops = new ArrayList();
        int plants;
        int ready;
        int farmland;
        int dry;
        int empty;
        float growth;
        float readyShare;
        /** Chunks of the farms, those with known crops, and when the one seen longest ago was. */
        int chunks;
        int known;
        int live;
        long oldest = Long.MAX_VALUE;

        /** Places to plant: every plant's and the empty ones. */
        int plots()
        {
            return plants + empty;
        }

        float planted()
        {
            return plots() > 0 ? plants / (float)plots() : 0.0F;
        }

        int topCrop()
        {
            return crops.isEmpty() ? WHEAT : ((Crop)crops.get(0)).id;
        }
    }

    // ---------------------------------------------------------------- crops

    /** The last stage of a crop (its block id), when it is fully grown; 0 for a block that isn't one. */
    static int maxStage(int id)
    {
        switch (id)
        {
            case WHEAT:
                return 7;

            // Their height is what grows: 1 to 3 blocks.
            case REED:
            case CACTUS:
                return 2;

//#if MC >= 1.0
            case PUMPKIN_STEM:
            case MELON_STEM:
                return 7;

            case NETHER_WART:
                return 3;
//#endif
//#if MC >= 1.3
            case COCOA:
                return 2;
//#endif
//#if MC >= 1.4
            case CARROTS:
            case POTATOES:
                return 7;
//#endif
        }

        // A modded crop made like wheat.
        return id > 0 && KirCompat.block(id) instanceof BlockCrops ? 7 : 0;
    }

    /** The stage a crop's metadata says. Not for sugar cane and cactus, which go by height. */
    static int stage(int id, int meta)
    {
        // Cocoa keeps the side it hangs on in the lower two bits.
        return Math.max(0, Math.min(maxStage(id), id == COCOA ? meta >> 2 : meta));
    }

    static boolean isColumn(int id)
    {
        return id == REED || id == CACTUS;
    }

    static boolean isStem(int id)
    {
        return id == PUMPKIN_STEM || id == MELON_STEM;
    }

    static String cropName(int id)
    {
        switch (id)
        {
            case WHEAT: return "Wheat";
            case REED: return "Sugar Cane";
            case CACTUS: return "Cactus";
            case PUMPKIN_STEM: return "Pumpkins";
            case MELON_STEM: return "Melons";
            case NETHER_WART: return "Nether Wart";
            case COCOA: return "Cocoa";
            case CARROTS: return "Carrots";
            case POTATOES: return "Potatoes";
            default: return "Crop " + id;
        }
    }

    static ItemStack cropIcon(int id)
    {
        int item = 296;
        int damage = 0;

        switch (id)
        {
            case REED: item = 338; break;
            case CACTUS: item = CACTUS; break;
            case PUMPKIN_STEM: item = PUMPKIN; break;
            case MELON_STEM: item = MELON; break;
            case NETHER_WART: item = 372; break;
            case COCOA: item = 351; damage = 3; break;
            case CARROTS: item = 391; break;
            case POTATOES: item = 392; break;
        }

        return KirCompat.stack(item, 1, damage);
    }

    // ---------------------------------------------------------------- farms and stats

    static Farm add(String name, int dim, int[] box)
    {
        Farm f = new Farm();
        f.id = nextId++;
        f.name = name;
        f.dim = dim;
        f.setBounds(box[0], box[1], box[2], box[3], box[4], box[5]);
        // Starts at green, so a world's first farm doesn't look like its first space.
        f.color = StorageData.COLORS[(f.id + 1) % StorageData.COLORS.length];
        f.created = System.currentTimeMillis();
        farms.add(f);
        changed();
        StorageFarmScanner.poke();
        return f;
    }

    static Farm get(int id)
    {
        for (int i = 0; i < farms.size(); i++)
        {
            Farm f = (Farm)farms.get(i);

            if (f.id == id)
            {
                return f;
            }
        }

        return null;
    }

    static void remove(Farm f)
    {
        farms.remove(f);
        changed();
        StorageFarmScanner.poke();
    }

    /** The farm's area was selected again: what was counted in the old one is forgotten. */
    static void moved(Farm f)
    {
        f.chunks.clear();
        restartGrowth(f);
        StorageFarmScanner.poke();
    }

    static void restartGrowth(Farm f)
    {
        f.markTime = 0L;
        changed();
    }

    static String uniqueName(String base)
    {
        String name = base;

        for (int n = 2; taken(name); n++)
        {
            name = base + " " + n;
        }

        return name;
    }

    private static boolean taken(String name)
    {
        for (int i = 0; i < farms.size(); i++)
        {
            if (((Farm)farms.get(i)).name.equalsIgnoreCase(name))
            {
                return true;
            }
        }

        return false;
    }

    static void changed()
    {
        version++;
        dirty = true;
    }

    /** Stats of a farm (null: all of them, where one inside another counts in both), recomputed only after a change. */
    static Stats stats(Farm only)
    {
        if (statsVersion != version)
        {
            statsCache.clear();
            statsVersion = version;
        }

        Integer k = Integer.valueOf(only != null ? only.id : -1);
        Stats st = (Stats)statsCache.get(k);

        if (st == null)
        {
            st = new Stats();
            Map crops = new HashMap();

            for (int i = 0; i < farms.size(); i++)
            {
                if (only == null || farms.get(i) == only)
                {
                    addUp((Farm)farms.get(i), st, crops);
                }
            }

            finish(st, crops);
            statsCache.put(k, st);
        }

        return st;
    }

    private static void addUp(Farm f, Stats st, Map crops)
    {
        int pumpkins = 0;
        int melons = 0;
        int soul = 0;
        boolean wart = false;
        st.chunks += f.chunkCount();
        Iterator it = f.chunks.values().iterator();

        while (it.hasNext())
        {
            Counts c = (Counts)it.next();
            st.known++;
            st.live += isLive(c) ? 1 : 0;
            st.oldest = Math.min(st.oldest, c.seen);
            st.farmland += c.farmland;
            st.dry += c.dry;
            st.empty += c.empty;
            pumpkins += c.pumpkins;
            melons += c.melons;
            soul += c.emptySoul;
            wart |= c.crops.containsKey(Integer.valueOf(NETHER_WART));
            Iterator ci = c.crops.entrySet().iterator();

            while (ci.hasNext())
            {
                Map.Entry e = (Map.Entry)ci.next();
                Crop crop = (Crop)crops.get(e.getKey());

                if (crop == null)
                {
                    crop = new Crop(((Integer)e.getKey()).intValue());
                    crops.put(e.getKey(), crop);
                }

                int[] n = (int[])e.getValue();

                for (int s = 0; s < STAGES; s++)
                {
                    crop.stages[s] += n[s];
                    crop.plants += n[s];
                }

                if (!isStem(crop.id))
                {
                    crop.ready += n[maxStage(crop.id)];
                }
            }
        }

        // Soul sand is only a plot where nether wart is grown, and a pumpkin only a crop where stems are.
        if (wart)
        {
            st.empty += soul;
        }

        if (hasCrop(f, PUMPKIN_STEM))
        {
            ((Crop)crops.get(Integer.valueOf(PUMPKIN_STEM))).ready += pumpkins;
        }

        if (hasCrop(f, MELON_STEM))
        {
            ((Crop)crops.get(Integer.valueOf(MELON_STEM))).ready += melons;
        }
    }

    private static boolean hasCrop(Farm f, int id)
    {
        Iterator it = f.chunks.values().iterator();

        while (it.hasNext())
        {
            if (((Counts)it.next()).crops.containsKey(Integer.valueOf(id)))
            {
                return true;
            }
        }

        return false;
    }

    private static void finish(Stats st, Map crops)
    {
        st.crops.addAll(crops.values());
        Collections.sort(st.crops, new Comparator()
        {
            public int compare(Object a, Object b)
            {
                Crop ca = (Crop)a;
                Crop cb = (Crop)b;
                return ca.plants != cb.plants ? cb.plants - ca.plants : ca.id - cb.id;
            }
        });
        float grown = 0.0F;
        float ready = 0.0F;

        for (int i = 0; i < st.crops.size(); i++)
        {
            Crop c = (Crop)st.crops.get(i);
            st.plants += c.plants;
            st.ready += c.ready;
            grown += c.grown();
            ready += c.readyShare() * c.plants;
        }

        st.growth = st.plants > 0 ? grown / st.plants : 0.0F;
        st.readyShare = st.plants > 0 ? ready / st.plants : 0.0F;
    }

    static boolean isLive(Counts c)
    {
        return !c.fromSave && System.currentTimeMillis() - c.seen < Math.max(5000L, StorageData.refresh * 3000L);
    }

    /**
     * Takes the crops of one chunk of a farm. As with containers, older news never wins, and the save's copy (which
     * lags behind) never replaces a chunk that was just seen loaded.
     */
    static void merge(Farm f, int[] area, Long chunk, Counts c)
    {
        if (!farms.contains(f) || !Arrays.equals(area, StorageFarmScanner.area(f)))
        {
            return;
        }

        Counts old = (Counts)f.chunks.get(chunk);

        if (old != null && (old.seen > c.seen || c.fromSave && isLive(old)))
        {
            return;
        }

        f.chunks.put(chunk, c);

        // Only the seen time moved: the stats show live or not, but no save is due.
        version++;

        if (!c.same(old))
        {
            dirty = true;
        }
    }

    /**
     * Follows how much each farm has grown: the mark goes down with the average (harvesting and replanting), so the
     * change shown is what grew since the farm was last at its lowest.
     */
    static void updateMarks()
    {
        for (int i = 0; i < farms.size(); i++)
        {
            Farm f = (Farm)farms.get(i);
            Stats st = stats(f);

            if (st.known > 0 && (f.markTime == 0L || st.growth < f.mark - 0.0001F))
            {
                f.mark = st.growth;
                f.markTime = System.currentTimeMillis();
                dirty = true;
            }
        }
    }

    // ---------------------------------------------------------------- files

    private static File file(String key)
    {
        return new File(KirCompat.gameDir(), "config/StorageSpaces/farms/" + key + ".txt");
    }

    /** Switches to another world's farms (null: none), saving the current ones first. */
    static void switchWorld(String key)
    {
        save();
        farms.clear();
        StorageFarmScanner.clear();
        nextId = 1;
        worldKey = key;
        dirty = false;
        version++;

        if (key != null && file(key).exists())
        {
            load(file(key));
        }
    }

    private static void load(File file)
    {
        try
        {
            BufferedReader in = new BufferedReader(new FileReader(file));
            String line;

            while ((line = in.readLine()) != null)
            {
                try
                {
                    if (line.startsWith("farm|"))
                    {
                        String[] p = line.split("\\|", 16);
                        Farm f = new Farm();
                        f.id = Integer.parseInt(p[1]);
                        f.dim = Integer.parseInt(p[2]);
                        f.setBounds(Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]), Integer.parseInt(p[7]), Integer.parseInt(p[8]));
                        f.color = Integer.parseInt(p[9]);
                        f.outline = !p[10].equals("0");
                        f.icon = Integer.parseInt(p[11]);
                        f.created = Long.parseLong(p[12]);
                        f.markTime = Long.parseLong(p[13]);
                        f.mark = Float.parseFloat(p[14]);
                        f.name = p[15];
                        farms.add(f);
                        nextId = Math.max(nextId, f.id + 1);
                    }
                    else if (line.startsWith("chunk|"))
                    {
                        loadChunk(line.split("\\|", 12));
                    }
                }
                catch (RuntimeException e)
                {
                    System.out.println("Storage Spaces: skipped a bad line in farms/" + file.getName() + ": " + line);
                }
            }

            in.close();
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private static void loadChunk(String[] p)
    {
        Farm f = get(Integer.parseInt(p[1]));

        if (f == null)
        {
            return;
        }

        Counts c = new Counts();
        c.seen = Long.parseLong(p[4]);
        c.farmland = Integer.parseInt(p[5]);
        c.dry = Integer.parseInt(p[6]);
        c.empty = Integer.parseInt(p[7]);
        c.emptySoul = Integer.parseInt(p[8]);
        c.pumpkins = Integer.parseInt(p[9]);
        c.melons = Integer.parseInt(p[10]);
        String[] crops = p[11].length() > 0 ? p[11].split(";") : new String[0];

        for (int i = 0; i < crops.length; i++)
        {
            String[] kv = crops[i].split(":");
            Integer id = Integer.valueOf(Integer.parseInt(kv[0]));
            String[] n = kv[1].split(",");
            int[] stages = new int[STAGES];

            for (int s = 0; s < STAGES; s++)
            {
                stages[s] = Integer.parseInt(n[s]);
            }

            // A crop of a mod that is gone has no stages to show.
            if (maxStage(id.intValue()) > 0)
            {
                c.crops.put(id, stages);
            }
        }

        f.chunks.put(Long.valueOf(StorageData.chunkKey(Integer.parseInt(p[2]), Integer.parseInt(p[3]))), c);
    }

    static void save()
    {
        if (worldKey == null || !dirty)
        {
            return;
        }

        dirty = false;

        try
        {
            File file = file(worldKey);
            file.getParentFile().mkdirs();
            File tmp = new File(file.getPath() + ".tmp");
            PrintWriter out = new PrintWriter(new FileWriter(tmp));
            out.println("# Storage Spaces: farms and what was last seen growing in them");

            for (int i = 0; i < farms.size(); i++)
            {
                Farm f = (Farm)farms.get(i);
                out.println("farm|" + f.id + "|" + f.dim + "|" + f.x1 + "|" + f.y1 + "|" + f.z1 + "|" + f.x2 + "|" + f.y2 + "|" + f.z2 + "|" + f.color + "|" + (f.outline ? 1 : 0) + "|" + f.icon + "|" + f.created + "|" + f.markTime + "|" + f.mark + "|" + f.name);
                Iterator it = f.chunks.entrySet().iterator();

                while (it.hasNext())
                {
                    Map.Entry e = (Map.Entry)it.next();
                    long k = ((Long)e.getKey()).longValue();
                    Counts c = (Counts)e.getValue();
                    StringBuilder b = new StringBuilder();
                    b.append("chunk|").append(f.id).append('|').append((int)(k >> 32)).append('|').append((int)k).append('|').append(c.seen).append('|').append(c.farmland).append('|').append(c.dry).append('|').append(c.empty).append('|').append(c.emptySoul).append('|').append(c.pumpkins).append('|').append(c.melons).append('|');
                    Iterator ci = c.crops.entrySet().iterator();

                    while (ci.hasNext())
                    {
                        Map.Entry ce = (Map.Entry)ci.next();
                        int[] n = (int[])ce.getValue();
                        b.append(ce.getKey()).append(':');

                        for (int s = 0; s < STAGES; s++)
                        {
                            b.append(n[s]).append(s + 1 < STAGES ? "," : "");
                        }

                        b.append(ci.hasNext() ? ";" : "");
                    }

                    out.println(b);
                }
            }

            out.close();
            file.delete();

            if (!tmp.renameTo(file))
            {
                System.out.println("Storage Spaces: could not write " + file);
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
}
