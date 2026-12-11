package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * Stands in for the player controller while a Storage Space is being selected: left-click picks
 * corner 1, right-click corner 2, and nothing is broken, placed, used or attacked. Blocks can be
 * picked further away than usual (the Reach setting). Swapped in only for selection mode and put
 * back after; it takes over the real controller's state (connection, game mode) while it stands in.
 *
 * Copy for 1.3.2 to 1.6.4 (versions/1.7.10 and layers/pre-integrated-server have their own): from 1.3 the
 * controller is always a PlayerControllerMP, which talks to the integrated server too.
 */
public class StorageSelectController extends PlayerControllerMP
{
    private static PlayerControllerMP original;
    private static StorageSelectController current;

    private StorageSelectController(Minecraft mc)
    {
        super(mc, (NetClientHandler)null);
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

    public void clickBlock(int x, int y, int z, int side)
    {
        StorageSelection.setCorner(0, x, y, z);
    }

    public void onPlayerDamageBlock(int x, int y, int z, int side) {}

    public boolean onPlayerDestroyBlock(int x, int y, int z, int side)
    {
        return false;
    }

    public boolean onPlayerRightClick(EntityPlayer player, World world, ItemStack stack, int x, int y, int z, int side, Vec3 hit)
    {
        StorageSelection.setCorner(1, x, y, z);
        return true;
    }

    public boolean sendUseItem(EntityPlayer player, World world, ItemStack stack)
    {
        return false;
    }

    public void attackEntity(EntityPlayer player, Entity target) {}

    public boolean func_78768_b(EntityPlayer player, Entity target)
    {
        return false;
    }

    public float getBlockReachDistance()
    {
        return (float)StorageData.reach;
    }
}
