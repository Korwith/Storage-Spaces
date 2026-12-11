package net.minecraft.src;

import java.io.DataInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/**
 * What Storage Spaces needs that differs between Minecraft versions and Kirmod's KirCompat doesn't cover, one copy
 * per version (versions/<minecraft>/src): shared code calls these instead of the vanilla members. Minecraft 1.6.4
 * copy. A method added here goes into every version's copy (pre-1.3 ones have saveDir instead of serverTickables).
 */
final class StorageCompat
{
    /** Whether gui/allitems.png has the creative menu's tabs and scroll knob (from 1.3; StorageUI draws them before). */
    static final boolean HAS_CREATIVE_TABS = true;

    /** The region files' extension: McRegion's before 1.2, Anvil's from 1.2. */
    static final String REGION_EXTENSION = ".mca";

    private static final Field SERVER_TICKABLES = StorageReflection.findField(MinecraftServer.class, "tickables");

    /** Minecraft.currentServerData: 1.6 has no getter. */
    private static final Field SERVER_DATA = StorageReflection.findField(Minecraft.class, "currentServerData");

    private StorageCompat()
    {
    }

    /** MinecraftServer's list of tickables (IUpdatePlayerListBox), which it runs once per tick (StorageScanHook). */
    static Field serverTickables()
    {
        return SERVER_TICKABLES;
    }

    /** "sp_<save folder>" for singleplayer, "mp_<server address>" for a server, or "mp_unknown". */
    static String worldKey(Minecraft mc)
    {
        if (mc.getIntegratedServer() != null)
        {
            return "sp_" + mc.getIntegratedServer().getFolderName();
        }

        ServerData server = (ServerData)StorageReflection.get(SERVER_DATA, mc);
        return server != null && server.serverIP != null ? "mp_" + server.serverIP : "mp_unknown";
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

    /** An ender chest (from 1.3): its contents are the player's, not the place's, so it is never counted. */
    static boolean isEnderChest(TileEntity te)
    {
        return te instanceof TileEntityEnderChest;
    }

    /** A brewing stand (from 1.0). */
    static boolean isBrewingStand(TileEntity te)
    {
        return te instanceof TileEntityBrewingStand;
    }

    /** Makes the default texture unit the active one (the lightmap's may be; there is none before Beta 1.8). */
    static void defaultTextureUnit()
    {
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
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
