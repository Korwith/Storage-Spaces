package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * Stands in for the player controller while a Storage Space is being selected: left-click picks
 * corner 1, right-click corner 2, and nothing is broken, placed, used or attacked. Blocks can be
 * picked further away than usual (the Reach setting). Swapped in only for selection mode and put
 * back after; it takes over the real controller's state (connection, game mode) while it stands in.
 *
 * Copy for 1.8.8 and 1.8.9 (layers/1.8): blocks are BlockPos and sides EnumFacing, clickBlock returns whether it
 * was handled, and right-clicking a spot on an entity (armor stands) is func_178894_a.
 */
public class StorageSelectController extends PlayerControllerMP
{
    private static PlayerControllerMP original;
    private static StorageSelectController current;

    private StorageSelectController(Minecraft mc)
    {
        super(mc, (NetHandlerPlayClient)null);
    }

    /** Swaps the stand-in in; false if it can't be (no controller). */
    static boolean begin(Minecraft mc)
    {
        end(mc);
        PlayerControllerMP real = mc.playerController;

        if (real == null)
        {
            return false;
        }

        StorageSelectController stand = new StorageSelectController(mc);

        try
        {
            StorageReflection.copyFields(PlayerControllerMP.class, real, stand);
        }
        catch (Exception e)
        {
            KirUtil.log("Storage Spaces: can't stand in for the player controller", e);
            return false;
        }

        original = real;
        current = stand;
        mc.playerController = stand;
        return true;
    }

    /** Puts the real controller back, unless the game replaced the stand-in itself (a new world). */
    static void end(Minecraft mc)
    {
        if (current != null && mc.playerController == current)
        {
            mc.playerController = original;
        }

        current = null;
        original = null;
    }

    /** Whether the stand-in is still the game's controller. */
    static boolean isActive(Minecraft mc)
    {
        return current != null && mc.playerController == current;
    }

    public boolean clickBlock(BlockPos pos, EnumFacing side)
    {
        StorageSelection.setCorner(0, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    public boolean onPlayerDamageBlock(BlockPos pos, EnumFacing side)
    {
        return true;
    }

    public boolean onPlayerDestroyBlock(BlockPos pos, EnumFacing side)
    {
        return false;
    }

    public boolean onPlayerRightClick(EntityPlayerSP player, WorldClient world, ItemStack stack, BlockPos pos, EnumFacing side, Vec3 hit)
    {
        StorageSelection.setCorner(1, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    public boolean sendUseItem(EntityPlayer player, World world, ItemStack stack)
    {
        return false;
    }

    public void attackEntity(EntityPlayer player, Entity target) {}

    public boolean interactWithEntitySendPacket(EntityPlayer player, Entity target)
    {
        return false;
    }

    /** Right-clicking a spot on an entity (armor stands). */
    public boolean func_178894_a(EntityPlayer player, Entity target, MovingObjectPosition hit)
    {
        return false;
    }

    public float getBlockReachDistance()
    {
        return (float)StorageData.reach;
    }
}
