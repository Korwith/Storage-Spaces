package net.minecraft.src;

import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * The look of the Storage Spaces screens: vanilla's container style (the grey inventory panel, sunken
 * slots, gui.png buttons) drawn at any size, the creative menu's tabs and scroll knob. The pie charts are Kirmod's (KirPieChart, Kirmod 1.40).
 *
 * Kirmod's Dark Theme (Interface tab, Kirmod 1.30) applies here like on every plugin screen: the
 * surfaces (panel, slots, wells, rows, buttons, tabs, the knob and bars; GuiStorageSpaces coats the pie slices it gives KirPieChart) are drawn through
 * KirTheme, which coats them when the theme is on. Items and text are drawn after them and are not
 * darkened; the text colors below are lightened by KirTheme so they read on the darker panel. This
 * replaces Storage Spaces' own Light/Dark theme (Storage Spaces plugin 1.0).
 */
public class StorageUI
{
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BUTTON_TEXT = 0xFFE0E0E0;
    public static final int BUTTON_HOT = 0xFFFFFFA0;
    public static final int ACCENT = 0xFF7FE8DC;

    // Surfaces: vanilla's colors. The drawing methods below (and screens drawing these directly) pass
    // them through KirTheme.surface.
    public static final int PANEL = 0xFFC6C6C6;
    public static final int PANEL_LIGHT = 0xFFFFFFFF;
    public static final int PANEL_SHADE = 0xFF555555;
    public static final int SLOT = 0xFF8B8B8B;
    public static final int SLOT_DARK = 0xFF373737;
    public static final int SLOT_LIGHT = 0xFFFFFFFF;
    /** The sunken box behind lists and the chart. */
    public static final int WELL = 0xFFB8B8B8;
    public static final int ROW_ALT = 0xFFB0B0B0;
    public static final int ROW_HOT = 0xFFA8A8A8;
    /** Laid over item slots behind a message. */
    public static final int OVERLAY = 0xC0C6C6C6;
    /** An item slot holding the located item. */
    public static final int LOCATED = 0xFF5FBF6F;
    public static final int PIE_OTHER = 0x8F8F8F;
    public static final int PIE_EMPTY = 0xE8E8E8;

    // Text: set by refresh(), lightened while the Dark Theme is on.
    /** Headings and values. */
    public static int LABEL;
    /** Captions, hints and secondary text. */
    public static int MUTED;
    /** Placeholder text. */
    public static int FAINT;
    /** Numbers that should stand out (legend percentages). */
    public static int STRONG;
    public static int GOOD;
    public static int BAD;
    private static boolean dark;

    static
    {
        dark = !KirTheme.isDark();
        refresh();
    }

    /** Follows Kirmod's Dark Theme; cheap when it hasn't changed, so screens call it every frame. */
    public static void refresh()
    {
        boolean d = KirTheme.isDark();

        if (d == dark)
        {
            return;
        }

        dark = d;
        LABEL = KirTheme.text(0xFF404040);
        MUTED = KirTheme.text(0xFF505050);
        FAINT = KirTheme.text(0xFF707070);
        STRONG = KirTheme.text(0xFF303030);
        GOOD = KirTheme.text(0xFF1F6F2F);
        BAD = KirTheme.text(0xFF8F3F3F);
    }

    /** Formatting codes written for the light panel (dark gray, dark green, dark red) lightened for the Dark Theme. */
    public static String themed(String s)
    {
        return KirTheme.text(s);
    }

//#if MC < 1.8
    private static final RenderItem itemRenderer = new RenderItem();
//#else
    private static final RenderItem itemRenderer = KirCompat.itemRenderer();
//#endif
    private static final Gui gui = new Gui();

    /** The inventory's panel: black rim with cut corners, white light top-left, grey shade bottom-right. */
    public static void panel(int x1, int y1, int x2, int y2)
    {
        refresh();
        KirCompat.drawRect(x1 + 2, y1, x2 - 2, y1 + 1, 0xFF000000);
        KirCompat.drawRect(x1 + 2, y2 - 1, x2 - 2, y2, 0xFF000000);
        KirCompat.drawRect(x1, y1 + 2, x1 + 1, y2 - 2, 0xFF000000);
        KirCompat.drawRect(x2 - 1, y1 + 2, x2, y2 - 2, 0xFF000000);
        KirCompat.drawRect(x1 + 1, y1 + 1, x1 + 2, y1 + 2, 0xFF000000);
        KirCompat.drawRect(x2 - 2, y1 + 1, x2 - 1, y1 + 2, 0xFF000000);
        KirCompat.drawRect(x1 + 1, y2 - 2, x1 + 2, y2 - 1, 0xFF000000);
        KirCompat.drawRect(x2 - 2, y2 - 2, x2 - 1, y2 - 1, 0xFF000000);
        KirCompat.drawRect(x1 + 2, y1 + 1, x2 - 2, y2 - 1, KirTheme.surface(PANEL));
        KirCompat.drawRect(x1 + 1, y1 + 2, x2 - 1, y2 - 2, KirTheme.surface(PANEL));
        KirCompat.drawRect(x1 + 2, y1 + 1, x2 - 3, y1 + 3, KirTheme.surface(PANEL_LIGHT));
        KirCompat.drawRect(x1 + 1, y1 + 2, x1 + 3, y2 - 3, KirTheme.surface(PANEL_LIGHT));
        KirCompat.drawRect(x1 + 3, y2 - 3, x2 - 2, y2 - 1, KirTheme.surface(PANEL_SHADE));
        KirCompat.drawRect(x2 - 3, y1 + 3, x2 - 1, y2 - 2, KirTheme.surface(PANEL_SHADE));
    }

    /** A sunken box, like an inventory slot. */
    public static void slot(int x1, int y1, int x2, int y2, int fill)
    {
        KirCompat.drawRect(x1, y1, x2, y2, KirTheme.surface(fill));
        KirCompat.drawRect(x1, y1, x2 - 1, y1 + 1, KirTheme.surface(SLOT_DARK));
        KirCompat.drawRect(x1, y1, x1 + 1, y2 - 1, KirTheme.surface(SLOT_DARK));
        KirCompat.drawRect(x1 + 1, y2 - 1, x2, y2, KirTheme.surface(SLOT_LIGHT));
        KirCompat.drawRect(x2 - 1, y1 + 1, x2, y2, KirTheme.surface(SLOT_LIGHT));
    }

    /**
     * Binds a gui texture. 1.5 remembers which texture it bound last and skips binding it again, but Kirmod's
     * bindTexture (up to 1.41 at least) binds behind its back: the next text would be drawn with this texture.
     */
    private static void bind(Minecraft mc, String path)
    {
        KirCompat.bindTexture(mc, path);
//#if MC == 1.5.2
        mc.renderEngine.resetBoundTexture();
//#endif
    }

    /**
     * A vanilla button from gui.png at any size: the texture's four corners are stitched together.
     * state 0 is disabled, 1 normal, 2 hovered (vanilla's getHoverState).
     */
    public static void button(Minecraft mc, int x, int y, int w, int h, int state)
    {
        bind(mc, "/gui/gui.png");
        KirTheme.textureColor();
        int v = 46 + state * 20;
        int lw = w / 2;
        int rw = w - lw;
        int th = h / 2;
        int bh = h - th;
        gui.drawTexturedModalRect(x, y, 0, v, lw, th);
        gui.drawTexturedModalRect(x + lw, y, 200 - rw, v, rw, th);
        gui.drawTexturedModalRect(x, y + th, 0, v + 20 - bh, lw, bh);
        gui.drawTexturedModalRect(x + lw, y + th, 200 - rw, v + 20 - bh, rw, bh);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void buttonText(FontRenderer font, String s, int x, int y, int w, int h, int state)
    {
        int color = state == 0 ? 0xFFA0A0A0 : (state == 2 ? BUTTON_HOT : BUTTON_TEXT);
        s = fit(font, s, w - 4);
        font.drawStringWithShadow(s, x + (w - font.getStringWidth(s)) / 2, y + (h - 8) / 2, color);
    }

    public static void text(FontRenderer font, String s, int x, int y, int color)
    {
        font.drawString(themed(s), x, y, KirTheme.text(color));
    }

    public static void centered(FontRenderer font, String s, int cx, int y, int color)
    {
        font.drawString(themed(s), cx - font.getStringWidth(s) / 2, y, KirTheme.text(color));
    }

    /** Draws text scaled up, for the block count. */
    public static void big(FontRenderer font, String s, int x, int y, float scale, int color)
    {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0.0F);
        GL11.glScalef(scale, scale, 1.0F);
        font.drawStringWithShadow(s, 0, 0, color);
        GL11.glPopMatrix();
    }

    /** A text field (1.8's constructor takes an id first). */
    public static GuiTextField textField(FontRenderer font, int x, int y, int width, int height)
    {
//#if MC < 1.8
        return new GuiTextField(font, x, y, width, height);
//#else
        return new GuiTextField(0, font, x, y, width, height);
//#endif
    }

    public static boolean inside(int mx, int my, int x, int y, int w, int h)
    {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    public static void item(Minecraft mc, ItemStack stack, int x, int y)
    {
        if (stack == null || stack.getItem() == null)
        {
            return;
        }

        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        KirCompat.enableGuiItemLighting();
        // Alpha's items take on the color of whatever was drawn last.
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        try
        {
            KirCompat.renderItemIntoGUI(itemRenderer, mc, stack, x, y);
        }
        catch (Exception e)
        {
            // A broken modded item shouldn't take the screen down.
        }

        RenderHelper.disableStandardItemLighting();
        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }

    /** Cuts a string to fit a width, ending it with "..". */
    public static String fit(FontRenderer font, String s, int width)
    {
        if (font.getStringWidth(s) <= width)
        {
            return s;
        }

        while (s.length() > 1 && font.getStringWidth(s + "..") > width)
        {
            s = s.substring(0, s.length() - 1);
        }

        return s + "..";
    }
    /**
     * A creative menu tab from allitems.png, standing on the panel's top edge. column 0 is the
     * leftmost (its side runs into the panel's), 5 the rightmost, anything between a middle tab.
     */
    public static void tab(Minecraft mc, int x, int panelTop, int column, boolean selected)
    {
        if (!StorageCompat.HAS_CREATIVE_TABS)
        {
            drawnTab(x, panelTop, selected);
            return;
        }

        bind(mc, "/gui/allitems.png");
        KirTheme.textureColor();
        GL11.glDisable(GL11.GL_LIGHTING);
        gui.drawTexturedModalRect(x, panelTop - 28, column * 28, selected ? 32 : 0, 28, 32);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * A tab drawn like allitems.png's, for the versions before 1.3, whose allitems.png is the old creative
     * inventory (Beta 1.7.3 has none): the selected tab runs into the panel, the others stand behind it.
     */
    private static void drawnTab(int x, int panelTop, boolean selected)
    {
        int top = panelTop - (selected ? 28 : 26);
        int bottom = selected ? panelTop + 3 : panelTop;
        int fill = KirTheme.surface(selected ? PANEL : 0xFFA0A0A0);
        KirCompat.drawRect(x + 2, top, x + 26, top + 1, 0xFF000000);
        KirCompat.drawRect(x + 1, top + 1, x + 2, top + 2, 0xFF000000);
        KirCompat.drawRect(x + 26, top + 1, x + 27, top + 2, 0xFF000000);
        KirCompat.drawRect(x, top + 2, x + 1, bottom, 0xFF000000);
        KirCompat.drawRect(x + 27, top + 2, x + 28, bottom, 0xFF000000);
        KirCompat.drawRect(x + 2, top + 1, x + 26, bottom, fill);
        KirCompat.drawRect(x + 1, top + 2, x + 27, bottom, fill);
        KirCompat.drawRect(x + 2, top + 1, x + 25, top + 3, KirTheme.surface(PANEL_LIGHT));
        KirCompat.drawRect(x + 1, top + 2, x + 3, bottom, KirTheme.surface(PANEL_LIGHT));
        KirCompat.drawRect(x + 25, top + 3, x + 27, bottom, KirTheme.surface(PANEL_SHADE));
    }

    /** The creative menu's scroll knob, 12 x 15. */
    public static void knob(Minecraft mc, int x, int y, boolean enabled)
    {
        if (!StorageCompat.HAS_CREATIVE_TABS)
        {
            // Drawn as allitems.png's knob looks, before 1.3 (see drawnTab).
            KirCompat.drawRect(x, y, x + 12, y + 15, KirTheme.surface(enabled ? PANEL : SLOT));
            KirCompat.drawRect(x, y, x + 11, y + 1, KirTheme.surface(PANEL_LIGHT));
            KirCompat.drawRect(x, y, x + 1, y + 14, KirTheme.surface(PANEL_LIGHT));
            KirCompat.drawRect(x + 1, y + 14, x + 12, y + 15, KirTheme.surface(PANEL_SHADE));
            KirCompat.drawRect(x + 11, y + 1, x + 12, y + 15, KirTheme.surface(PANEL_SHADE));
            return;
        }

        bind(mc, "/gui/allitems.png");
        KirTheme.textureColor();
        gui.drawTexturedModalRect(x, y, enabled ? 232 : 244, 0, 12, 15);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Puts text on the system clipboard, as GuiScreen.setClipboardString does from 1.3 (through AWT on every version). */
    public static void setClipboard(String text)
    {
        try
        {
            java.awt.datatransfer.StringSelection selection = new java.awt.datatransfer.StringSelection(text);
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, (java.awt.datatransfer.ClipboardOwner)null);
        }
        catch (Exception e)
        {
            // No clipboard (headless, or another program holds it).
        }
    }

    /** A sunken bar filled to a fraction, green to red as it fills. */
    public static void bar(int x, int y, int w, int h, float fraction)
    {
        bar(x, y, w, h, fraction, fraction < 0.6F ? 0xFF3FB34F : (fraction < 0.85F ? 0xFFD9A426 : 0xFFD94040));
    }

    /** A sunken bar filled to a fraction, in one color. */
    public static void bar(int x, int y, int w, int h, float fraction, int color)
    {
        slot(x, y, x + w, y + h, SLOT_DARK);
        fraction = Math.max(0.0F, Math.min(1.0F, fraction));
        int fill = (int)((w - 2) * fraction);

        if (fill > 0)
        {
            KirCompat.drawRect(x + 1, y + 1, x + 1 + fill, y + h - 1, KirTheme.surface(color));
            KirCompat.drawRect(x + 1, y + 1, x + 1 + fill, y + 2, 0x40FFFFFF);
        }
    }

    /** How far something has grown, as a color: brown sprouts through green to ripe gold. */
    public static int growthColor(float f)
    {
        if (f >= 1.0F)
        {
            return 0xFFE0B030;
        }

        f = Math.max(0.0F, f);
        return 0xFF000000 | (int)(138 - 82 * f) << 16 | (int)(94 + 80 * f) << 8 | (int)(46 + 20 * f);
    }

    /** A percentage that only says 0% and 100% when it is exactly that. */
    public static String percent(float f)
    {
        int p = Math.round(f * 100.0F);
        return (f > 0.0F && f < 1.0F ? Math.max(1, Math.min(99, p)) : p) + "%";
    }

    /** A bar with its label ("Growth 63%", cut to the percentage when it doesn't fit) on it. */
    public static void labeledBar(FontRenderer font, int x, int y, int w, int h, float fraction, int color, String label)
    {
        bar(x, y, w, h, fraction, color);
        String s = label + " " + percent(fraction);

        if (label.length() == 0 || font.getStringWidth(s) > w - 4)
        {
            s = percent(fraction);
        }

        font.drawStringWithShadow(s, x + (w - font.getStringWidth(s)) / 2, y + (h - 8) / 2, 0xFFFFFF);
    }

    /**
     * A count in the corner of an item, like a stack size. A longer count ("999", "1.2k", "350k")
     * would run into the next slot's, so it is drawn smaller, on a soft dark tag tucked into
     * the corner, with its k / M in a color of its own so the size reads at a glance. The smaller text
     * keeps a whole number of screen pixels per font pixel (2/3 at GUI scale 3, 1/2 at scale 2), so
     * it stays sharp. At GUI scale 1 the font can't shrink, so the count is drawn in a 3x5 pixel font.
     */
    public static void count(Minecraft mc, FontRenderer font, long n, int x, int y)
    {
        String s = StorageData.compact(n);
        int scale = KirCompat.scaleFactor(KirCompat.scaledResolution(mc));
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        // Up to two digits, like a vanilla stack size; anything longer touches the next slot's count.
        if (font.getStringWidth(s) <= 12)
        {
            font.drawStringWithShadow(s, x + 17 - font.getStringWidth(s), y + 9, 0xFFFFFF);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            return;
        }

        if (scale < 2)
        {
            tinyCount(s, x + 16, y + 16);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            return;
        }

        float f = (float)(scale - 1) / (float)scale;
        int split = s.length();

        while (split > 0 && !Character.isDigit(s.charAt(split - 1)))
        {
            split--;
        }

        String digits = s.substring(0, split);
        String unit = s.substring(split);
        int w = font.getStringWidth(s);
        GL11.glPushMatrix();
        // Scaled about the slot's inner corner, so the tag sits on whole screen pixels.
        GL11.glTranslatef((float)(x + 16), (float)(y + 16), 0.0F);
        GL11.glScalef(f, f, 1.0F);
        // A tag with a rounded top-left corner, flush with the slot's bottom-right edge.
        KirCompat.drawRect(-w - 1, -8, 0, 0, COUNT_TAG);
        KirCompat.drawRect(-w, -9, 0, -8, COUNT_TAG);
        font.drawStringWithShadow(digits, -w, -8, 0xFFFFFF);
        font.drawStringWithShadow(unit, -w + font.getStringWidth(digits), -8, unit.startsWith("M") ? 0x7FD4FF : 0xFFD24F);
        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    /** Behind a shrunk item count: dark and see-through, so the item still shows around it. */
    private static final int COUNT_TAG = 0x9A101418;

    /** 3x5 pixel glyphs (5 for M) for counts at GUI scale 1: rows top to bottom, # is lit. */
    private static final String TINY_CHARS = "0123456789.kM";
    private static final String[] TINY = new String[] {
        "###,#.#,#.#,#.#,###", ".#.,##.,.#.,.#.,###", "##.,..#,.#.,#..,###", "##.,..#,.#.,..#,##.", "#.#,#.#,###,..#,..#",
        "###,#..,##.,..#,##.", ".##,#..,###,#.#,###", "###,..#,.#.,.#.,.#.", "###,#.#,###,#.#,###", "###,#.#,###,..#,##.",
        ".,.,.,.,#", "#..,#.#,##.,#.#,#.#", "#...#,##.##,#.#.#,#...#,#...#"};

    /** A count in the 3x5 font on a count tag, its bottom-right corner at (right, bottom). */
    private static void tinyCount(String s, int right, int bottom)
    {
        int w = -1;

        for (int i = 0; i < s.length(); i++)
        {
            int g = TINY_CHARS.indexOf(s.charAt(i));
            w += (g < 0 ? 3 : TINY[g].indexOf(',')) + 1;
        }

        int left = right - w - 1;
        KirCompat.drawRect(left - 1, bottom - 6, right, bottom, COUNT_TAG);
        KirCompat.drawRect(left, bottom - 7, right, bottom - 6, COUNT_TAG);
        int cx = left;

        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            int g = TINY_CHARS.indexOf(c);

            if (g < 0)
            {
                cx += 4;
                continue;
            }

            String[] rows = TINY[g].split(",");
            int color = c == 'k' ? 0xFFFFD24F : (c == 'M' ? 0xFF7FD4FF : 0xFFFFFFFF);

            for (int r = 0; r < rows.length; r++)
            {
                for (int k = 0; k < rows[r].length(); k++)
                {
                    if (rows[r].charAt(k) == '#')
                    {
                        KirCompat.drawRect(cx + k, bottom - 6 + r, cx + k + 1, bottom - 5 + r, color);
                    }
                }
            }

            cx += rows[0].length() + 1;
        }
    }

    /** A vanilla GuiButton drawn with the theme's buttons, for screens built from controlList. */
    public static class ThemedButton extends GuiButton
    {
        public ThemedButton(int id, int x, int y, int w, int h, String label)
        {
            super(id, x, y, w, h, label);
        }

        public void drawButton(Minecraft mc, int mx, int my)
        {
            if (!KirCompat.buttonVisible(this))
            {
                return;
            }

            int x = KirCompat.buttonX(this);
            int y = KirCompat.buttonY(this);
            int w = KirCompat.buttonWidth(this);
            int h = KirCompat.buttonHeight(this);
            boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
            int state = getHoverState(over);
            StorageUI.button(mc, x, y, w, h, state);
            StorageUI.buttonText(mc.fontRenderer, displayString, x, y, w, h, state);
        }
    }
}
