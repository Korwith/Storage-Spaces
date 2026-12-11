package net.minecraft.src;

/**
 * Something the integrated server runs once per tick, after every world has ticked (one of its tickables): see
 * StorageScanHook. IUpdatePlayerListBox's method is update() from 1.4 (versions/1.3.2 has its own copy: 1.3.2's MCP
 * calls it func_73660_a). Before 1.3 there is no integrated server and no such class (remove.txt).
 */
public abstract class StorageTickable implements IUpdatePlayerListBox
{
    /** Server thread, once per tick. */
    protected abstract void tick();

    public void update()
    {
        this.tick();
    }
}
