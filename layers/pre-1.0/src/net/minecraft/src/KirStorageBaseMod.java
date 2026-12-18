package net.minecraft.src;

/**
 * The BaseMod mod_KirmodStorageSpaces extends, copy for the versions before 1.0 (layers/pre-1.0: Beta 1.6.6, Beta
 * 1.7.3 and Alpha). ModLoader before 1.2 capitalizes its hooks, so this one extends Kirmod's KirBaseMod, which passes
 * them on to the names Storage Spaces implements. There is no FML on these versions, so a superclass in Kirmod's zip
 * is fine here (see src/'s KirStorageBaseMod).
 */
public abstract class KirStorageBaseMod extends KirBaseMod
{
}
