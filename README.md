# Storage Spaces
A plugin for the vanilla enhancement mod (Kirmod) for Minecraft Beta 1.7.3, 1.0, 1.1, 1.2.5, 1.3.2, 1.4.7, 1.5.2, 1.6.4
and 1.7.10: name areas of the world that hold chests and see what is in them, added up per area and over all of them.

[![Download](https://img.shields.io/badge/Download-latest%20builds-2ea44f?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Korwith/Storage-Spaces/tree/downloads)
[![Releases](https://img.shields.io/badge/Releases-tagged-1f6feb?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Korwith/Storage-Spaces/releases)

## Installing

Install Kirmod (1.40 or later) for your Minecraft version first (see Kirmod's README), then put
`mod_KirmodStorageSpaces-<version>-mc<minecraft>.zip` for the same Minecraft version in `.minecraft/mods/`.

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
| `layers/pre-integrated-server/` | What the versions before 1.3 (Beta 1.7.3, 1.0, 1.1, 1.2.5) share: there is no integrated server, so loaded chunks are read on the client's thread (`StorageScanHook`), and selection's stand-in controller is a subclass of whichever vanilla controller is in use (`StorageSelectController`, `StorageControllers`). Listed in those versions' `layers.txt`. |
| `versions/<minecraft>/src/` | That version's own files: `StorageCompat`, and its copies of the classes that differ too much to share (1.3.2: `StorageTickable`; 1.7.10: `StorageSelectController`, `StorageMouse`; 1.0 and Beta 1.7.3: `StorageControllers`; Beta 1.7.3: `StorageMouse`). |
| `versions/<minecraft>/remove.txt` | Before 1.3: `StorageTickable`, which only the integrated server runs. |
| `versions/<minecraft>/omnimcp.json` | Overrides for that version's build (usually none). |
| `omnimcp.json` | The mod's name, version and file name. The MCP pack, ModLoader, patches and `exclude` come from Kirmod's `versions/<minecraft>/omnimcp.json`. |

The layout copies `src/`, then each layer, then the version's folder over it (a file replaces the one of the same
path), renames the vanilla classes Kirmod's `versions/<minecraft>/renames.txt` lists (before 1.3: `Vec3` is `Vec3D`,
`GuiTextField` is Kirmod's `KirTextField`), corrects the imports for the version's vanilla packages (as Kirmod's does),
and generates `StorageReflectionNames.java`. Kirmod's laid-out `src/` is the build's `libraries`: compiled, never
shipped. Kirmod's patches are applied for compiling, and every class they touch is excluded, so the zip only ever holds
Storage Spaces' own classes.

### Writing code that works on every version

- Write against 1.3.2's MCP names in `src/`. Where a vanilla name or call differs, use Kirmod's `KirCompat` if it has
  it (`KirCompat.tileX(te)`, `KirCompat.blockIdAt`, `KirCompat.stack`, `KirCompat.bindTexture(mc, "/gui/gui.png")`,
  `KirCompat.printChat`, `KirCompat.buttons(screen)`...); otherwise add a method to **every**
  `versions/*/src/net/minecraft/src/StorageCompat.java` and call that (`StorageCompat.tileEntities(chunk)`,
  `StorageCompat.chunkProvider(world)`, `StorageCompat.worldKey(mc)`...).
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

### The Minecraft versions

Everything works on every version. What differs:

- **Beta 1.7.3, 1.0, 1.1, 1.2.5** have no integrated server: a singleplayer world is the client's own, so loaded
  chunks are read from the client's tick, and spaces in another dimension than the player's are read from the save's
  region files (McRegion `.mcr` before 1.2). A server's address is the last one joined. Their `allitems.png` has no
  creative tabs (Beta 1.7.3 has none at all), so the screen's tabs and scroll knob are drawn instead.
- **Beta 1.7.3** has no Attack or Use Item key bindings: selection always takes the mouse buttons.
- **1.3.2 to 1.7.10** read loaded chunks on the integrated server's thread, as one of its tickables.
