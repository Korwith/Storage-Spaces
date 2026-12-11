package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * The stand-in controllers of selection mode (StorageSelectController) before 1.3: one subclass of each vanilla
 * controller. Minecraft 1.0 copy: its MCP names breaking and placing sendBlockRemoving, sendBlockRemoved and
 * sendPlaceBlock (onPlayerDamageBlock, onPlayerDestroyBlock and onPlayerRightClick from 1.1).
 */
final class StorageControllers
{
    private StorageControllers()
    {
    }

    /** The vanilla controller class a controller is or extends (Kirmod's are subclasses), or null for another mod's. */
    static Class vanillaClass(PlayerController controller)
    {
        for (Class c = controller.getClass(); c != null; c = c.getSuperclass())
        {
            if (c == PlayerControllerSP.class || c == PlayerControllerCreative.class || c == PlayerControllerMP.class)
            {
                return controller instanceof KirInteraction.Controller || c == controller.getClass() ? c : null;
            }
        }

        return null;
    }

    static PlayerController standIn(Minecraft mc, Class base)
    {
        return base == PlayerControllerSP.class ? new SP(mc) : (base == PlayerControllerCreative.class ? (PlayerController)new Creative(mc) : new MP(mc));
    }

    static class SP extends PlayerControllerSP implements KirInteraction.Controller
    {
        SP(Minecraft mc)
        {
            super(mc);
        }

        public void clickBlock(int x, int y, int z, int side)
        {
            StorageSelectController.leftClick(x, y, z);
        }

        public void sendBlockRemoving(int x, int y, int z, int side) {}

        public boolean sendBlockRemoved(int x, int y, int z, int side)
        {
            return false;
        }

        public boolean sendPlaceBlock(EntityPlayer player, World world, ItemStack stack, int x, int y, int z, int side)
        {
            return StorageSelectController.rightClick(x, y, z);
        }

        public boolean sendUseItem(EntityPlayer player, World world, ItemStack stack)
        {
            return false;
        }

        public void attackEntity(EntityPlayer player, Entity target) {}

        public void interactWithEntity(EntityPlayer player, Entity target) {}

        public float getBlockReachDistance()
        {
            return StorageSelectController.reach();
        }
    }

    static class Creative extends PlayerControllerCreative implements KirInteraction.Controller
    {
        Creative(Minecraft mc)
        {
            super(mc);
        }

        public void clickBlock(int x, int y, int z, int side)
        {
            StorageSelectController.leftClick(x, y, z);
        }

        public void sendBlockRemoving(int x, int y, int z, int side) {}

        public boolean sendBlockRemoved(int x, int y, int z, int side)
        {
            return false;
        }

        public boolean sendPlaceBlock(EntityPlayer player, World world, ItemStack stack, int x, int y, int z, int side)
        {
            return StorageSelectController.rightClick(x, y, z);
        }

        public boolean sendUseItem(EntityPlayer player, World world, ItemStack stack)
        {
            return false;
        }

        public void attackEntity(EntityPlayer player, Entity target) {}

        public void interactWithEntity(EntityPlayer player, Entity target) {}

        public float getBlockReachDistance()
        {
            return StorageSelectController.reach();
        }
    }

    static class MP extends PlayerControllerMP implements KirInteraction.Controller
    {
        MP(Minecraft mc)
        {
            super(mc, (NetClientHandler)null);
        }

        public void clickBlock(int x, int y, int z, int side)
        {
            StorageSelectController.leftClick(x, y, z);
        }

        public void sendBlockRemoving(int x, int y, int z, int side) {}

        public boolean sendBlockRemoved(int x, int y, int z, int side)
        {
            return false;
        }

        public boolean sendPlaceBlock(EntityPlayer player, World world, ItemStack stack, int x, int y, int z, int side)
        {
            return StorageSelectController.rightClick(x, y, z);
        }

        public boolean sendUseItem(EntityPlayer player, World world, ItemStack stack)
        {
            return false;
        }

        public void attackEntity(EntityPlayer player, Entity target) {}

        public void interactWithEntity(EntityPlayer player, Entity target) {}

        public float getBlockReachDistance()
        {
            return StorageSelectController.reach();
        }
    }
}
