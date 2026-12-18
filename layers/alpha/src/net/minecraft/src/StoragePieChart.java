package net.minecraft.src;

import org.lwjgl.opengl.GL11;

/**
 * Storage Spaces' copy of Kirmod's KirPieChart for Alpha (layers/alpha), where Kirmod leaves its pie charts out (they
 * are for its statistics screen, and Alpha has no statistics): the parts of it the Storage Spaces screen draws, put in
 * the place of KirPieChart by the Alpha versions' renames.txt. Slices clockwise from 12 o'clock, the hovered one
 * pulled out and lit, a dark rim and lines between slices, and a soft shadow.
 */
public class StoragePieChart
{
    /** Slice colours: distinct in hue and lightness, readable on the dark panels. The last is "Other". */
    public static final int[] COLORS = new int[] {0x3F7FD9, 0xE0763A, 0x4FB34F, 0xD9C326, 0x9B59D0, 0x2FB8B0, 0xD94F7F, 0x8C6A3F, 0x6F8FAF, 0xB0D94F, 0xD98FD9};
    public static final int OTHER = 0x7A7A7A;

    private static final int RIM = 0xFF1A1A1A;
    private static final int LINE = 0xC0000000;

    /** A pie chart of fractions (summing to 1 or less); the hot slice (or -1) is pulled out. */
    public static void draw(int cx, int cy, int radius, float[] fractions, int[] colors, int hot)
    {
        Tessellator var6 = Tessellator.instance;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        fan(cx + 2, cy + 2, radius + 1, 0x50000000);
        fan(cx, cy, radius + 1, RIM);
        double var7 = 0.0D;

        for (int var9 = 0; var9 < fractions.length; ++var9)
        {
            double var10 = (double)fractions[var9] * Math.PI * 2.0D;

            if (var10 <= 0.0D)
            {
                continue;
            }

            double var12 = var7 + var10 / 2.0D;
            double var14 = var9 == hot ? Math.sin(var12) * 3.0D : 0.0D;
            double var16 = var9 == hot ? -Math.cos(var12) * 3.0D : 0.0D;
            int var18 = colors[var9];
            float var19 = (float)(var18 >> 16 & 255) / 255.0F;
            float var20 = (float)(var18 >> 8 & 255) / 255.0F;
            float var21 = (float)(var18 & 255) / 255.0F;

            if (var9 == hot)
            {
                var19 = Math.min(1.0F, var19 * 1.2F + 0.08F);
                var20 = Math.min(1.0F, var20 * 1.2F + 0.08F);
                var21 = Math.min(1.0F, var21 * 1.2F + 0.08F);
            }

            int var22 = Math.max(2, (int)(var10 * (double)radius / 3.0D));
            var6.startDrawing(GL11.GL_TRIANGLE_FAN);
            var6.setColorRGBA_F(var19, var20, var21, 1.0F);
            var6.addVertex((double)cx + var14, (double)cy + var16, 0.0D);
            // The rim a little darker, for depth.
            var6.setColorRGBA_F(var19 * 0.8F, var20 * 0.8F, var21 * 0.8F, 1.0F);

            for (int var23 = var22; var23 >= 0; --var23)
            {
                double var24 = var7 + var10 * (double)var23 / (double)var22;
                var6.addVertex((double)cx + var14 + Math.sin(var24) * (double)radius, (double)cy + var16 - Math.cos(var24) * (double)radius, 0.0D);
            }

            var6.draw();
            var7 += var10;
        }

        if (fractions.length > 1)
        {
            GL11.glLineWidth(1.0F);
            var6.startDrawing(GL11.GL_LINES);
            var6.setColorRGBA(LINE >> 16 & 255, LINE >> 8 & 255, LINE & 255, LINE >>> 24);
            var7 = 0.0D;

            for (int var26 = 0; var26 < fractions.length; ++var26)
            {
                if (fractions[var26] > 0.0F && fractions[var26] < 0.999F)
                {
                    var6.addVertex((double)cx, (double)cy, 0.0D);
                    var6.addVertex((double)cx + Math.sin(var7) * (double)radius, (double)cy - Math.cos(var7) * (double)radius, 0.0D);
                }

                var7 += (double)fractions[var26] * Math.PI * 2.0D;
            }

            var6.draw();
        }

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** A filled circle: the hole of a ring, or the place of an empty chart. */
    public static void disc(int cx, int cy, int radius, int argb)
    {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        fan(cx, cy, radius, argb);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** A filled circle, drawn with texturing already off. */
    private static void fan(int cx, int cy, int radius, int argb)
    {
        Tessellator var4 = Tessellator.instance;
        var4.startDrawing(GL11.GL_TRIANGLE_FAN);
        var4.setColorRGBA(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        var4.addVertex((double)cx, (double)cy, 0.0D);

        for (int var5 = 64; var5 >= 0; --var5)
        {
            double var6 = Math.PI * 2.0D * (double)var5 / 64.0D;
            var4.addVertex((double)cx + Math.sin(var6) * (double)radius, (double)cy - Math.cos(var6) * (double)radius, 0.0D);
        }

        var4.draw();
    }

    /** Which slice (or -1) a point is over. */
    public static int sliceAt(int mx, int my, int cx, int cy, int radius, float[] fractions)
    {
        double var6 = (double)(mx - cx);
        double var8 = (double)(my - cy);

        if (var6 * var6 + var8 * var8 > (double)((radius + 3) * (radius + 3)))
        {
            return -1;
        }

        double var10 = Math.atan2(var6, -var8);

        if (var10 < 0.0D)
        {
            var10 += Math.PI * 2.0D;
        }

        double var12 = var10 / (Math.PI * 2.0D);
        double var14 = 0.0D;

        for (int var16 = 0; var16 < fractions.length; ++var16)
        {
            var14 += (double)fractions[var16];

            if (var12 < var14)
            {
                return var16;
            }
        }

        return -1;
    }
}
