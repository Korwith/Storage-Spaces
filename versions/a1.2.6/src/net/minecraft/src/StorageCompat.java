package net.minecraft.src;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Collection;
import net.minecraft.client.Minecraft;

/**
 * What Storage Spaces needs that differs between Minecraft versions and Kirmod's KirCompat doesn't cover, one copy
 * per version (versions/<minecraft>/src): shared code calls these instead of the vanilla members. Minecraft Alpha 1.2.6
 * copy (no integrated server: saveDir instead of serverTickables). A method added here goes into every version's copy.
 * Written with Beta 1.7.3's MCP names, as Kirmod's Alpha code is: Kirmod's versions/a1.2.6/renames.txt ("members
 * b1.7.3") renames them to this version's for the same searge number.
 */
final class StorageCompat
{
    /** Whether gui/allitems.png has the creative menu's tabs and scroll knob (from 1.3; StorageUI draws them before). */
    static final boolean HAS_CREATIVE_TABS = false;

    /** The region files' extension. Unused: Alpha keeps a file per chunk (StorageScanner reads those before Beta 1.3). */
    static final String REGION_EXTENSION = ".mcr";

    /** World.chunkProvider: private in Alpha, which has no getter for it. */
    private static final Field CHUNK_PROVIDER = StorageReflection.findField(World.class, "chunkProvider");

    private StorageCompat()
    {
    }

    /** The folder of a singleplayer world (the client's own before 1.3), or null. Alpha's world keeps it itself. */
    static File saveDir(World world)
    {
        return world.field_9432_t;
    }

    /**
     * "sp_<save folder>" for singleplayer, "mp_<server address>" for a server, or "mp_unknown". There is no
     * ServerData before 1.3: the address is the last one joined (Multiplayer's text box).
     */
    static String worldKey(Minecraft mc)
    {
        File dir = mc.theWorld != null && !KirCompat.isRemote(mc.theWorld) ? saveDir(mc.theWorld) : null;

        if (dir != null)
        {
            return "sp_" + dir.getName();
        }

        String server = mc.gameSettings.lastServer;
        return server != null && server.length() > 0 ? "mp_" + server : "mp_unknown";
    }

    /** The world's chunk provider (Alpha has no getter, and getChunkProvider is the method that makes a new one). */
    static IChunkProvider chunkProvider(World world)
    {
        return (IChunkProvider)StorageReflection.get(CHUNK_PROVIDER, world);
    }

    /** A chunk's tile entities. */
    static Collection tileEntities(Chunk chunk)
    {
        return chunk.chunkTileEntityMap.values();
    }

    /** A client chunk that came with block data (Alpha has no EmptyChunk: a chunk without blocks has no array). */
    static boolean hasBlockData(Chunk chunk)
    {
        return chunk.blocks != null;
    }

    /** An ender chest: none before 1.3. */
    static boolean isEnderChest(TileEntity te)
    {
        return false;
    }

    /** A brewing stand: none before 1.0. */
    static boolean isBrewingStand(TileEntity te)
    {
        return false;
    }

    /** Makes the default texture unit the active one (the lightmap's may be; there is none before Beta 1.8). */
    static void defaultTextureUnit()
    {
        // Alpha has one texture unit in use: no lightmap.
    }

    /** Adds an entity to a world (World.spawnEntityInWorld; entityJoinedWorld before 1.1). */
    static void spawnEntity(World world, Entity entity)
    {
        world.entityJoinedWorld(entity);
    }

    /** A chunk's NBT from a region file's stream (CompressedStreamTools.read). */
    static NBTTagCompound readNBT(DataInputStream in) throws IOException
    {
        return CompressedStreamTools.func_1141_a(in);
    }

    /** A list of compounds in a tag (from 1.7 getTagList asks for the kind of its elements). */
    static NBTTagList compoundList(NBTTagCompound tag, String name)
    {
        return tag.getTagList(name);
    }

    /** The compound at an index of a list of compounds. */
    static NBTTagCompound compoundAt(NBTTagList list, int index)
    {
        return (NBTTagCompound)list.tagAt(index);
    }
}
