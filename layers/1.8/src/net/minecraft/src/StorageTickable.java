package net.minecraft.src;

/**
 * Something the integrated server runs once per tick, after every world has ticked (one of its tickables): see
 * StorageScanHook. Copy for 1.8.8 and 1.8.9 (layers/1.8): IUpdatePlayerListBox became net.minecraft.util.ITickable (named in full:
 * 1.8 also has a texture ITickable).
 */
public abstract class StorageTickable implements net.minecraft.util.ITickable
{
    /** Server thread, once per tick. */
    protected abstract void tick();

    public void update()
    {
        this.tick();
    }
}
