package net.minecraft.src;

/**
 * Something the integrated server runs once per tick, after every world has ticked (one of its tickables): see
 * StorageScanHook. Minecraft 1.3.2 copy: its MCP leaves IUpdatePlayerListBox's method unnamed (func_73660_a,
 * update() from 1.4).
 */
public abstract class StorageTickable implements IUpdatePlayerListBox
{
    /** Server thread, once per tick. */
    protected abstract void tick();

    public void func_73660_a()
    {
        this.tick();
    }
}
