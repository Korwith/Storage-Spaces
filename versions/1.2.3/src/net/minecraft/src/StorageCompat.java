package net.minecraft.src;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Collection;
import net.minecraft.client.Minecraft;

/**
 * What Storage Spaces needs that differs between Minecraft versions and Kirmod's KirCompat doesn't cover, one copy
 * per version (versions/<minecraft>/src): shared code calls these instead of the vanilla members. Minecraft 1.2.3
 * copy (no integrated server: saveDir instead of serverTickables). A method added here goes into every version's copy.
 */
final class StorageCompat
{
    /** Whether gui/allitems.png has the creative menu's tabs and scroll knob (from 1.3; StorageUI draws them before). */
    static final boolean HAS_CREATIVE_TABS = false;

    /** The region files' extension: McRegion's before 1.2, Anvil's from 1.2. */
    static final String REGION_EXTENSION = ".mca";

    /** SaveHandler.saveDirectory: a world's folder under saves/. */
    private static final Field SAVE_DIRECTORY = StorageReflection.findField(SaveHandler.class, "saveDirectory");

    private StorageCompat()
    {
    }

    /** The folder of a singleplayer world (the client's own before 1.3), or null. */
    static File saveDir(World world)
    {
        Object handler = world.saveHandler;
        return handler instanceof SaveHandler ? (File)StorageReflection.get(SAVE_DIRECTORY, handler) : null;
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

    /** The world's chunk provider (World.getChunkProvider; before 1.2 that name makes a new one, see those copies). */
    static IChunkProvider chunkProvider(World world)
    {
        return world.getChunkProvider();
    }

    /** A chunk's tile entities. */
    static Collection tileEntities(Chunk chunk)
    {
        return chunk.chunkTileEntityMap.values();
    }

    /** A client chunk that came with block data (not one only announced by the server yet). */
    static boolean hasBlockData(Chunk chunk)
    {
        if (chunk.isEmpty())
        {
            return false;
        }

        ExtendedBlockStorage[] parts = chunk.getBlockStorageArray();

        for (int i = 0; i < parts.length; i++)
        {
            if (parts[i] != null)
            {
                return true;
            }
        }

        return false;
    }

    /** An ender chest: none before 1.3. */
    static boolean isEnderChest(TileEntity te)
    {
        return false;
    }

    /** A brewing stand (from 1.0). */
    static boolean isBrewingStand(TileEntity te)
    {
        return te instanceof TileEntityBrewingStand;
    }

    /** Makes the default texture unit the active one (the lightmap's may be; there is none before Beta 1.8). */
    static void defaultTextureUnit()
    {
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapDisabled);
    }

    /** Adds an entity to a world (World.spawnEntityInWorld; entityJoinedWorld before 1.1). */
    static void spawnEntity(World world, Entity entity)
    {
        world.spawnEntityInWorld(entity);
    }

    /** A chunk's NBT from a region file's stream (CompressedStreamTools.read). */
    static NBTTagCompound readNBT(DataInputStream in) throws IOException
    {
        return CompressedStreamTools.read(in);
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
