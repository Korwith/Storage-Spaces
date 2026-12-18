package net.minecraft.src;

import net.minecraft.client.Minecraft;

/**
 * A client-only entity that follows the player so the world renderer draws the Storage Spaces outlines every
 * frame (ModLoader has no world render hook). It never collides, saves or reaches the server.
 */
public class EntityStorageMarker extends Entity
{
    public EntityStorageMarker(World world)
    {
        super(world);
//#if MC >= b1.0
        this.ignoreFrustumCheck = true;
//#endif
//#if MC >= a1.2
        this.noClip = true;
//#endif
        this.setSize(0.1F, 0.1F);
    }

    protected void entityInit() {}

    protected void readEntityFromNBT(NBTTagCompound tag) {}

    protected void writeEntityToNBT(NBTTagCompound tag) {}

    public void onUpdate()
    {
        Minecraft mc = ModLoader.getMinecraftInstance();

        if (mc.thePlayer != null && mc.thePlayer.worldObj == this.worldObj)
        {
            this.setPosition(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            this.lastTickPosX = this.prevPosX = this.posX;
            this.lastTickPosY = this.prevPosY = this.posY;
            this.lastTickPosZ = this.prevPosZ = this.posZ;
//#if MC < b1.0
            // Alpha draws an entity only when its box is in view (no ignoreFrustumCheck before Beta): a box around
            // everything in sight keeps the marker drawn wherever the player looks. It never collides, is pushed or
            // targeted (canBeCollidedWith, canBePushed), so the size changes nothing else.
            this.boundingBox.setBounds(this.posX - 512.0D, this.posY - 512.0D, this.posZ - 512.0D, this.posX + 512.0D, this.posY + 512.0D, this.posZ + 512.0D);
//#endif
        }

        // Entities update after runTick's input, before the frame is drawn: the place to undo the wheel.
        StorageSelection.checkWheel(mc);
    }

    public boolean isInRangeToRenderDist(double distance)
    {
        return true;
    }

    public boolean canBeCollidedWith()
    {
        return false;
    }

    public boolean canBePushed()
    {
        return false;
    }

    /* Drawn at full brightness. Each version overrides one of these and ignores the others: getBrightnessForRender
       from 1.2, getEntityBrightnessForRender in 1.0 and 1.1, and getEntityBrightness in Beta 1.7.3 (no lightmap). */

    public int getBrightnessForRender(float partialTicks)
    {
        return 0xF000F0;
    }

    public int getEntityBrightnessForRender(float partialTicks)
    {
        return 0xF000F0;
    }

    public float getEntityBrightness(float partialTicks)
    {
        return 1.0F;
    }
}
