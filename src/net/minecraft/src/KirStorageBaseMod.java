package net.minecraft.src;

/**
 * The BaseMod mod_KirmodStorageSpaces extends. It is in this plugin's own zip so that Forge finds the mod: FML (1.3.2
 * to 1.5.2) only takes a mod_ class in a mods/ zip for a ModLoader mod if its superclass is BaseMod or a BaseMod
 * subclass in the same zip, so a mod_KirmodStorageSpaces extending Kirmod's KirBaseMod (in Kirmod's zip) would be put
 * on the classpath as a "non-mod file" and never loaded. From ModLoader 1.2.5 on KirBaseMod only has static helpers,
 * which this plugin calls as KirBaseMod.registerKey(...). Before 1.2 (Beta 1.7.3, 1.0, 1.1; no FML) this extends
 * KirBaseMod instead, for its bridging of ModLoader's capitalized hooks: see those versions' own copies.
 */
public abstract class KirStorageBaseMod extends BaseMod
{
}
