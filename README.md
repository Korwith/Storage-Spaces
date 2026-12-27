# Storage Spaces
A plugin for the vanilla enhancement mod (Kirmod) for Minecraft Alpha 1.1.2_01, Alpha 1.2.6, Beta 1.6.6, Beta 1.7.3, 1.0,
1.1, 1.2.3, 1.2.5, 1.3.2, 1.4.7, 1.5.2, 1.6.4, 1.7.10, 1.8.8 and 1.8.9: name areas of the world that hold chests and see what is in them, added up per area and over all of them. It can also
index farms: what is planted and how far it has grown.

[![Download](https://img.shields.io/badge/Download-latest%20builds-2ea44f?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Korwith/Storage-Spaces/tree/downloads)
[![Releases](https://img.shields.io/badge/Releases-tagged-1f6feb?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Korwith/Storage-Spaces/releases)

## Installing

Install Kirmod (1.40 or later) for your Minecraft version first (see Kirmod's README), then put
`mod_KirmodStorageSpaces-<version>-mc<minecraft>.zip` for the same Minecraft version in `.minecraft/mods/`.

On **Alpha 1.1.2_01 and Alpha 1.2.6**, add it as a **jar mod** instead, like Kirmod: Alpha's ModLoader only loads
mods inside the game jar.

## Farms

The **Farms >** button at the bottom right of the Storage Spaces screen (I) turns the same screen to your farms, and
**Storage >** turns it back. There the tabs along the top are farms, and **+** selects the area of a new one the same way
as a storage space.

- **Planted, Growth and Ready** bars for each farm and for all of them: how many plots have a crop, how far the crops
  have grown on average, and how many can be harvested.
- **Farms**: every farm in a list, with its bar. **Crops**: each kind of crop. **Stages**: how many plants are at each
  stage of growth. **Info**: the area, dry farmland, how much has grown since the last harvest, and the farm's buttons.
- Counts wheat, sugar cane and cactus (by height), and from the versions that have them pumpkins and melons (their stems'
  growth; the fruit is what is ready), nether wart, cocoa, carrots and potatoes, and modded crops made like wheat.
- Nothing has to be opened, on servers too: crops are read from the chunks around you. In singleplayer the other
  chunks are read from the save; on a server they stay as you last saw them.

To turn farms off, press **Farms: On** at the bottom of the Settings tab (or Farms in Kirmod's Storage Spaces tab). They are
then neither scanned nor shown, and are kept for when they are turned on again. Farms are saved apart from the storage
spaces, in `config/StorageSpaces/farms/`.

## Building

Every push is built by GitHub Actions with [MCPCommit](https://github.com/Korwith/MCPCommit): one build per Minecraft
version in `versions/`, each giving `mod_KirmodStorageSpaces-<version>-mc<minecraft>.zip` in the run's artifacts.
A push to `main` then updates the [downloads branch](https://github.com/Korwith/Storage-Spaces/tree/downloads), whose
README links each version's newest build (`ci/downloads.sh` writes the same page locally, as `DOWNLOADS.md`).
Pushing a tag like `v1.3` (or `v1.3-build2` for a rebuild of the same version) also publishes all of them as a GitHub
release, and each as its own version of [Storage Spaces on Modrinth](https://modrinth.com/mod/storage-spaces)
(`ci/modrinth.py`, using the `MODRINTH_API_KEY` repository secret).

Storage Spaces compiles against Kirmod, laid out for the same Minecraft version. `ci/layout.py <minecraft>` does both
layouts in `build/<minecraft>/` (Kirmod's with Kirmod's own `ci/layout.py`, from a Kirmod checkout in `kirmod/` or
`../Kirmod`, or `$KIRMOD_DIR`), and MCPCommit builds it:

```bash
python3 ci/layout.py 1.4.7 && python3 ../MCPCommit/backend/build_mod.py all --config build/1.4.7/omnimcp.json --out dist
```

(Python 3.8+, JDK 8. `python3 ci/layout.py --list` lists the versions.)

### How the sources are laid out

The same scheme as Kirmod's and Kirmod Extras':

| Path | What it is |
| --- | --- |
| `src/` | The code every version shares: nearly all of Storage Spaces. |
| `layers/pre-integrated-server/` | What the versions before 1.3 (Alpha, Beta, 1.0, 1.1, 1.2.3, 1.2.5) share: there is no integrated server, so loaded chunks are read on the client's thread (`StorageScanHook`), and selection's stand-in controller is a subclass of whichever vanilla controller is in use (`StorageSelectController`, `StorageControllers`). Listed in those versions' `layers.txt`. |
| `layers/pre-1.0/` | What the versions before 1.0 (Alpha 1.1.2_01, Alpha 1.2.6, Beta 1.6.6, Beta 1.7.3) share: `KirStorageBaseMod` on Kirmod's `KirBaseMod` (ModLoader's capitalized hooks), `StorageMouse` (no Attack or Use Item binds) and `StorageControllers` (no creative controller). |
| `layers/alpha/` | What Alpha needs on top: `StoragePieChart`, Storage Spaces' own copy of Kirmod's pie charts, which Kirmod leaves out of Alpha (it has no statistics screen there). |
| `layers/1.8/` | What 1.8.8 and 1.8.9 share: `StorageSelectController` on 1.8's controller (BlockPos, EnumFacing), `StorageTickable` on `net.minecraft.util.ITickable`, and `StorageMouse` (KeyBinding's press count is `pressTime`). |
| `versions/<minecraft>/src/` | That version's own files: `StorageCompat`, and its copies of the classes that differ too much to share (1.3.2: `StorageTickable`; 1.7.10: `StorageSelectController`, `StorageMouse`; 1.0: `StorageControllers`). |
| `versions/<minecraft>/remove.txt` | Before 1.3: `StorageTickable`, which only the integrated server runs. |
| `versions/<minecraft>/renames.txt` | Vanilla names Storage Spaces uses that this version calls otherwise, after Kirmod's own renames for it (1.2.3: MCP 6.0's `ignoreFrustrumCheck`; Alpha: `KirPieChart` is `StoragePieChart`, and a few members Kirmod's searge renames leave alone). |
| `versions/<minecraft>/disabled.txt` | A version left out of CI (`ci/layout.py --list`), with why (none at the moment; Beta 1.6.6 had one until Kirmod's port). |
| `versions/<minecraft>/omnimcp.json` | Overrides for that version's build (usually none; Alpha 1.1.2_01: its file name). |
| `omnimcp.json` | The mod's name, version and file name. The MCP pack, ModLoader, patches and `exclude` come from Kirmod's `versions/<minecraft>/omnimcp.json`. |

The layout copies `src/`, then each layer, then the version's folder over it (a file replaces the one of the same
path), keeps each source's lines for the version (Kirmod's `//#if MC >= 1.8` / `//#else` / `//#endif` preprocessor),
renames what Kirmod's `versions/<minecraft>/renames.txt` lists (before 1.3: `Vec3` is `Vec3D`, `GuiTextField` is
Kirmod's `KirTextField`; Alpha: Beta 1.7.3's member names become Alpha's by searge number; 1.8: `GL11` is Kirmod's
`KirGL`, `Tessellator` its `KirTess`), then what this repository's `versions/<minecraft>/renames.txt` lists, corrects
the imports for the version's vanilla packages (as Kirmod's does), and generates `StorageReflectionNames.java`. For
Alpha 1.1.2_01 (RevEng) every source then moves into the default package, as Kirmod's do, and Kirmod's Alpha
`libraries` (compile-only copies of Risugami's `BaseMod` and `ModLoader`) and `names` are used as Kirmod's build uses
them. Kirmod's laid-out `src/` is the build's `libraries`: compiled, never
shipped. Kirmod's patches are applied for compiling, and every class they touch is excluded, so the zip only ever holds
Storage Spaces' own classes.

### Writing code that works on every version

- Write against 1.3.2's MCP names in `src/`. Where a vanilla name or call differs, use Kirmod's `KirCompat` if it has
  it (`KirCompat.tileX(te)`, `KirCompat.blockIdAt`, `KirCompat.stack`, `KirCompat.bindTexture(mc, "/gui/gui.png")`,
  `KirCompat.printChat`, `KirCompat.buttons(screen)`...); otherwise add a method to **every**
  `versions/*/src/net/minecraft/src/StorageCompat.java` and call that (`StorageCompat.tileEntities(chunk)`,
  `StorageCompat.chunkProvider(world)`, `StorageCompat.worldKey(mc)`...). For a difference of one or two lines that
  only Alpha or 1.8 has, put both in the shared source between `//#if MC < 1.8`, `//#else` and `//#endif` lines
  (versions compare as Minecraft's: `a1.2` < `b1.0` < `1.0`).
- Use a `KirCompat` method only if Kirmod 1.40 already has it, or only in lines kept for versions that need a newer
  Kirmod anyway (Alpha, 1.2.3, 1.8): players of the older versions may still have Kirmod 1.40.
- The mod extends Kirmod's `KirBaseMod`, not `BaseMod`, and registers keys and hooks through it: ModLoader before 1.2
  capitalizes its hooks, and Beta 1.7.3's has no `load()`.
- Sources have no `@Override`, so a vanilla method that is renamed in a version silently stops being overridden; and
  since Storage Spaces' classes share vanilla's package, a protected vanilla member of the same name can be called by
  mistake (in Beta 1.7.3 to 1.1, `World.getChunkProvider()` makes a new chunk provider; the getter is
  `getIChunkProvider()`). When porting, compare which methods override vanilla ones in each version's build, and
  which non-public vanilla members it uses.
- Reflection: `StorageReflection.findField(MinecraftServer.class, "tickables")` takes the MCP name only, as a string
  literal. The layout looks each one up in the version's mappings and writes its obfuscated names into
  `StorageReflectionNames`; a name the version doesn't have fails the layout (and so CI). `ci/layout.py
  --lenient-names` only warns, for porting to a new version.
- `KirEdition.MC_VERSION` is the version being built.
- Farms are in classes of their own: `StorageFarms` (data and files), `StorageFarmScanner` (counting) and
  `StorageFarmPanel` (the views `GuiStorageSpaces` shows). Crops are told apart by block id, which is the same in every
  version; `StorageFarms.maxStage` says which crops a version has.

### The Minecraft versions

Everything works on every version. What differs:

- **Alpha, Beta, 1.0, 1.1, 1.2.3, 1.2.5** have no integrated server: a singleplayer world is the client's own, so loaded
  chunks are read from the client's tick, and spaces in another dimension than the player's are read from the save's
  region files (McRegion `.mcr` before 1.2; Alpha's own file per chunk). A server's address is the last one joined.
  Their `allitems.png` has no creative tabs (none at all before 1.0), so the screen's tabs and scroll knob are drawn
  instead.
- **Alpha and Beta** have no Attack or Use Item key bindings: selection always takes the mouse buttons.
- **Alpha** has no dispensers, item subtypes or F1 (hidden HUD), and draws an entity only when its box is in view, so
  the marker entity that draws the outlines has a box around everything in sight. **Alpha 1.1.2_01** also has one
  world (no Nether), every server is `mp_unknown` (it doesn't remember the address joined), and its player controller
  has no hooks for attacking, using an entity or using an item in the air: while selecting there, those still happen
  (corners, which are block clicks, are picked as everywhere).
- **Beta 1.6.6** is the Beta 1.7.3 build as it is: its MCP 4.1 names every vanilla class and member Storage Spaces
  uses as MCP 4.3 does (Kirmod's `members b1.7.3` renames cover the few Kirmod itself needs), and what differs is
  behind Kirmod's `KirCompat` and `KirBaseMod` (no tile-entity removed flag before pistons, so `KirCompat.isInvalid`
  looks the world up; ModLoader's tick hooks return nothing and stay on).
- **1.3.2 to 1.8.9** read loaded chunks on the integrated server's thread, as one of its tickables.
- **1.8.8 and 1.8.9** save items by name (`minecraft:torch`) in region files, and draw through Kirmod's `KirGL` and
  `KirTess`, which keep 1.7's calls on 1.8's GlStateManager and WorldRenderer.
