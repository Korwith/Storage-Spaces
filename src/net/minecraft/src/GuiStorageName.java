package net.minecraft.src;

import java.util.Iterator;
import org.lwjgl.input.Keyboard;

/**
 * Names a newly selected Storage Space, or farm. Shows its size and how many containers (plots) are in it, and can
 * shrink the box to just those inside.
 */
public class GuiStorageName extends GuiScreen
{
    /** When the screen was closed, so the select key's press doesn't start a new selection. */
    static long closedAt;

    /** The Enter press that confirmed the selection may still be queued for this screen. */
    private final long openedAt = System.currentTimeMillis();
    private final int dim;
    private final boolean farm;
    private int[] box;
    private GuiTextField name;
    private int px;
    private int py;
    private int pw = 236;
    private int ph = 132;
    /** Containers in the box, or a farm's plots, and how many of those are planted. */
    private int containers;
    private int planted;
    /** A farm's box around its crops, or null when there are none or the box is too big to look through. */
    private int[] crops;

    public GuiStorageName(int dim, int[] box, boolean farm)
    {
        this.dim = dim;
        this.farm = farm;
        this.box = box;
    }

    public void initGui()
    {
        Keyboard.enableRepeatEvents(true);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        String old = name != null ? name.getText() : defaultName();
        name = StorageUI.textField(mc.fontRenderer, px + 10, py + 30, pw - 20, 16);
        KirCompat.setMaxLength(name, 40);
        name.setText(old);
        name.setFocused(true);
        KirCompat.buttons(this).clear();
        int bw = (pw - 20 - 8) / 3;
        KirCompat.buttons(this).add(new StorageUI.ThemedButton(0, px + 10, py + ph - 52, pw - 20, 20, farm ? "Shrink to Crops" : "Shrink to Containers"));
        KirCompat.buttons(this).add(new StorageUI.ThemedButton(1, px + 10, py + ph - 28, bw, 20, "Create"));
        KirCompat.buttons(this).add(new StorageUI.ThemedButton(2, px + 10 + bw + 4, py + ph - 28, bw, 20, "Reselect"));
        KirCompat.buttons(this).add(new StorageUI.ThemedButton(3, px + 10 + (bw + 4) * 2, py + ph - 28, bw, 20, "Cancel"));
        if (farm)
        {
            int[] s = StorageFarmScanner.survey(mc.theWorld, box, 2000000L);
            containers = s != null ? s[1] : -1;
            planted = s != null ? s[0] : 0;
            crops = s != null && s[1] > 0 ? new int[] {s[2], Math.max(0, s[3]), s[4], s[5], Math.min(255, s[6]), s[7]} : null;
        }
        else
        {
            containers = StorageSelection.countContainers(mc.theWorld, box);
        }

        ((GuiButton)KirCompat.buttons(this).get(0)).enabled = containers > 0;
    }

    private String defaultName()
    {
        return farm ? StorageFarms.uniqueName("Farm") : StorageData.uniqueName("Storage");
    }

    public void onGuiClosed()
    {
        Keyboard.enableRepeatEvents(false);
        closedAt = System.currentTimeMillis();
    }

    public boolean doesGuiPauseGame()
    {
        return false;
    }

    protected void actionPerformed(GuiButton b)
    {
        if (b.id == 0)
        {
            shrink();
        }
        else if (b.id == 1)
        {
            create();
        }
        else if (b.id == 2)
        {
            StorageSelection.start(mc, null, farm);
            StorageSelection.corners[0] = new int[] {box[0], box[1], box[2]};
            StorageSelection.corners[1] = new int[] {box[3], box[4], box[5]};
            mc.displayGuiScreen(null);
        }
        else
        {
            mc.displayGuiScreen(null);
        }
    }

    /** Fits the box around the containers in it. */
    private void shrink()
    {
        if (farm)
        {
            box = crops != null ? crops : box;
            return;
        }

        int[] b = null;

        for (int cx = box[0] >> 4; cx <= box[3] >> 4; cx++)
        {
            for (int cz = box[2] >> 4; cz <= box[5] >> 4; cz++)
            {
                Iterator it = StorageCompat.tileEntities(mc.theWorld.getChunkFromChunkCoords(cx, cz)).iterator();

                while (it.hasNext())
                {
                    TileEntity te = (TileEntity)it.next();

                    if (!(te instanceof IInventory) || StorageCompat.isEnderChest(te) || !StorageData.counts(StorageScanner.kindOf(te))
                            || KirCompat.tileX(te) < box[0] || KirCompat.tileY(te) < box[1] || KirCompat.tileZ(te) < box[2] || KirCompat.tileX(te) > box[3] || KirCompat.tileY(te) > box[4] || KirCompat.tileZ(te) > box[5])
                    {
                        continue;
                    }

                    if (b == null)
                    {
                        b = new int[] {KirCompat.tileX(te), KirCompat.tileY(te), KirCompat.tileZ(te), KirCompat.tileX(te), KirCompat.tileY(te), KirCompat.tileZ(te)};
                    }
                    else
                    {
                        b[0] = Math.min(b[0], KirCompat.tileX(te));
                        b[1] = Math.min(b[1], KirCompat.tileY(te));
                        b[2] = Math.min(b[2], KirCompat.tileZ(te));
                        b[3] = Math.max(b[3], KirCompat.tileX(te));
                        b[4] = Math.max(b[4], KirCompat.tileY(te));
                        b[5] = Math.max(b[5], KirCompat.tileZ(te));
                    }
                }
            }
        }

        if (b != null)
        {
            box = b;
        }
    }

    private void create()
    {
        String n = name.getText().trim();

        if (n.length() == 0)
        {
            n = defaultName();
        }

        if (farm)
        {
            StorageFarms.Farm f = StorageFarms.add(n, dim, box);
            StorageFarms.save();
            mc.displayGuiScreen(new GuiStorageSpaces(f.id, true));
            return;
        }

        StorageData.Space s = StorageData.addSpace(n, dim, new int[] {box[0], box[1], box[2]}, new int[] {box[3], box[4], box[5]});
        StorageSpacesMod.spacesChanged();
        StorageData.saveWorld();
        mc.displayGuiScreen(new GuiStorageSpaces(s.id, false));
    }

    protected void keyTyped(char c, int key)
    {
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER)
        {
            if (System.currentTimeMillis() - openedAt > 300L)
            {
                create();
            }

            return;
        }

        if (key == Keyboard.KEY_ESCAPE)
        {
            mc.displayGuiScreen(null);
            return;
        }

        name.textboxKeyTyped(c, key);
    }

    protected void mouseClicked(int mx, int my, int button)
    {
//#if MC < 1.8
        super.mouseClicked(mx, my, button);
//#else
        try
        {
            super.mouseClicked(mx, my, button);
        }
        catch (java.io.IOException e)
        {
            // GuiScreen's own handling only fails on a broken connection or clipboard; nothing to do here.
        }
//#endif
        name.mouseClicked(mx, my, button);
    }

    public void updateScreen()
    {
        name.updateCursorCounter();
    }

    public void drawScreen(int mx, int my, float partialTicks)
    {
        drawDefaultBackground();
        StorageUI.panel(px, py, px + pw, py + ph);
        StorageUI.text(mc.fontRenderer, farm ? "New Farm" : "New Storage Space", px + 10, py + 8, StorageUI.LABEL);
        StorageUI.text(mc.fontRenderer, "Name", px + 10, py + 20, StorageUI.MUTED);
        name.drawTextBox();
        String size = (box[3] - box[0] + 1) + " x " + (box[4] - box[1] + 1) + " x " + (box[5] - box[2] + 1) + " in the " + StorageData.dimName(dim);
        StorageUI.text(mc.fontRenderer, size, px + 10, py + 52, StorageUI.LABEL);
        String found = containers + " container" + (containers == 1 ? "" : "s") + " inside (" + StorageData.CONTAINER_NAMES[StorageData.containers].replace("+ ", "chests + ").toLowerCase() + ")";

        if (farm)
        {
            found = containers < 0 ? "Too big to count the crops here" : containers + " plot" + (containers == 1 ? "" : "s") + " inside, " + planted + " planted";
        }

        StorageUI.text(mc.fontRenderer, StorageUI.fit(mc.fontRenderer, found, pw - 20), px + 10, py + 64, containers > 0 ? StorageUI.GOOD : StorageUI.BAD);
        super.drawScreen(mx, my, partialTicks);
    }
}
