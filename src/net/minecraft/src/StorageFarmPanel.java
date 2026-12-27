package net.minecraft.src;

import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * The farm views of the Storage Spaces screen (GuiStorageSpaces, which keeps the window, tabs, scrolling and
 * controls): all farms and their crops with bars for what is planted, grown and ready, how many plants are at each
 * stage, and a farm's info and buttons.
 */
final class StorageFarmPanel
{
    private static final String[] FARM_VIEWS = new String[] {"Crops", "Stages", "Info"};
    private static final String[] ALL_VIEWS = new String[] {"Farms", "Crops", "Stages"};
    private static final int PLANTED = 0xFF4A7FC0;
    private static final int READY = 0xFFE0B030;
    private static final int ROW_H = 20;
    private static final int STAGE_H = 40;

    private static int farmView;
    private static int allView;

    private final GuiStorageSpaces gui;

    StorageFarmPanel(GuiStorageSpaces gui)
    {
        this.gui = gui;
    }

    private static Minecraft mc()
    {
        return ModLoader.getMinecraftInstance();
    }

    private static FontRenderer font()
    {
        return mc().fontRenderer;
    }

    /** The farm of the open tab, or null for all of them. */
    private StorageFarms.Farm farm()
    {
        return gui.tab >= 0 ? StorageFarms.get(gui.tab) : null;
    }

    private StorageFarms.Stats stats()
    {
        return StorageFarms.stats(farm());
    }

    String view()
    {
        return gui.tab >= 0 ? FARM_VIEWS[farmView] : ALL_VIEWS[allView];
    }

    String title()
    {
        StorageFarms.Farm f = farm();
        return f != null ? f.name : "All Farms";
    }

    static ItemStack icon(int id)
    {
        StorageFarms.Farm f = id >= 0 ? StorageFarms.get(id) : null;

        if (f == null)
        {
            // An iron hoe for all farms.
            return KirCompat.stack(292, 1, 0);
        }

        ItemStack chosen = f.icon != -1 ? StorageData.stack(f.icon) : null;
        return chosen != null ? chosen : StorageFarms.cropIcon(StorageFarms.stats(f).topCrop());
    }

    static String tabTip(int id)
    {
        if (id == GuiStorageSpaces.TAB_NEW)
        {
            return "New Farm\nSelect an area in the world";
        }

        StorageFarms.Farm f = id >= 0 ? StorageFarms.get(id) : null;
        StorageFarms.Stats st = StorageFarms.stats(f);
        return (f != null ? f.name : "All Farms") + "\n" + StorageData.exact(st.plants) + " plants, " + StorageUI.percent(st.growth) + " grown\n" + StorageData.exact(st.ready) + " ready to harvest" + (f != null ? "\n" + StorageData.dimName(f.dim) : "");
    }

    // ---------------------------------------------------------------- lists

    int rows()
    {
        if (StorageFarms.farms.isEmpty())
        {
            return 0;
        }

        String v = view();
        return v.equals("Farms") ? StorageFarms.farms.size() : (v.equals("Info") ? 0 : stats().crops.size());
    }

    int visibleRows()
    {
        return Math.max(1, gui.ch / rowHeight());
    }

    private int rowHeight()
    {
        return view().equals("Stages") ? STAGE_H : ROW_H;
    }

    /** The row under the mouse, or -1. */
    private int rowAt(int mx, int my)
    {
        if (!StorageUI.inside(mx, my, gui.cx, gui.cy, gui.cw - 14, visibleRows() * rowHeight()))
        {
            return -1;
        }

        int i = gui.scroll + (my - gui.cy) / rowHeight();
        return i < rows() ? i : -1;
    }

    // ---------------------------------------------------------------- controls

    void build()
    {
        int vw = Math.min(200, gui.pw - 140);
        gui.controls.add(gui.new Segment(gui.px + gui.pw - 8 - vw, gui.py + 5, vw, 12, gui.tab >= 0 ? FARM_VIEWS : ALL_VIEWS, null)
        {
            int get() { return gui.tab >= 0 ? farmView : allView; }
            void set(int v)
            {
                if (gui.tab >= 0) farmView = v; else allView = v;
                gui.scroll = 0;
                gui.rebuild();
            }
        });

        if (view().equals("Info") && farm() != null)
        {
            buildInfo(farm());
        }
    }

    private void buildInfo(final StorageFarms.Farm f)
    {
        gui.rename = StorageUI.textField(font(), gui.px + 36, gui.py + 18, Math.min(140, gui.pw - 230), 12);
        KirCompat.setMaxLength(gui.rename, 40);
        gui.rename.setText(f.name);
        int bw = (gui.cw - 8) / 3;
        int bx1 = gui.cx;
        int bx2 = gui.cx + bw + 4;
        int bx3 = gui.cx + (bw + 4) * 2;
        int by = gui.py + 100;
        int bh = 16;
        int gap = 18;
        gui.controls.add(gui.new Button(bx1, by, bw, bh, "Select the area again\nThe old box shows until it is saved.")
        {
            String label() { return "Reselect Area"; }
            void press(int b) { mc().displayGuiScreen(null); StorageSelection.start(mc(), f, true); }
        });
        gui.controls.add(gui.new Button(bx2, by, bw, bh, "Outline\nThe farm's box and name in the world\n(Settings > Outlines says when).")
        {
            String label() { return "Outline " + (f.outline ? "On" : "Off"); }
            void press(int b) { f.outline = !f.outline; StorageFarms.changed(); }
        });
        gui.controls.add(gui.new Button(bx3, by, bw, bh, "Color\nThe outline's color. Right-click goes back.")
        {
            String label() { return "Color"; }
            void press(int b)
            {
                int n = StorageData.COLORS.length;
                int i = 0;

                for (int k = 0; k < n; k++)
                {
                    if (StorageData.COLORS[k] == f.color) i = k;
                }

                f.color = StorageData.COLORS[(i + (b == 1 ? n - 1 : 1)) % n];
                StorageFarms.changed();
            }
            void draw(int mx, int my)
            {
                super.draw(mx, my);
                StorageUI.slot(x + w - 16, y + 3, x + w - 4, y + h - 3, 0xFF000000 | f.color);
            }
        });
        gui.controls.add(gui.new Button(bx1, by + gap, bw, bh, "Tab icon\nClick with an item in hand to use it,\nwith an empty hand for the most\nplanted crop (Auto).")
        {
            String label() { return "Icon: " + (f.icon == -1 ? "Auto" : StorageData.itemName(f.icon)); }
            void press(int b)
            {
                ItemStack held = mc().thePlayer.inventory.getCurrentItem();
                f.icon = held != null ? StorageData.itemKey(held) : -1;
                StorageFarms.changed();
            }
        });
        gui.controls.add(gui.new Button(bx2, by + gap, bw, bh, "Restart growth\nMeasures growth from now. It also\nrestarts by itself when the average\ngoes down (harvesting, replanting).")
        {
            String label() { return "Restart Growth"; }
            void press(int b) { StorageFarms.restartGrowth(f); StorageFarmScanner.poke(); gui.setStatus("Growth is measured from now"); }
        });
        gui.controls.add(gui.new Button(bx3, by + gap, bw, bh, "Copy\nCopies a text summary of the crops\nto the clipboard.")
        {
            String label() { return "Copy Summary"; }
            void press(int b) { StorageUI.setClipboard(summary()); gui.setStatus("Summary copied to the clipboard"); }
        });
        gui.controls.add(gui.deleteButton = gui.new Button(bx1, by + gap * 2, bw, bh, "Delete\nForgets this farm (not the crops).\nClick twice.")
        {
            String label() { return gui.confirmDelete ? "\u00a7cClick again to delete" : "Delete Farm"; }
            void press(int b)
            {
                if (!gui.confirmDelete)
                {
                    gui.confirmDelete = true;
                    return;
                }

                StorageFarms.remove(f);
                gui.setStatus("Deleted " + f.name);
                gui.openTab(GuiStorageSpaces.TAB_TOTAL);
            }
        });
        gui.controls.add(gui.new Button(bx3, by + gap * 2, bw / 2 - 2, bh, "Move this tab left")
        {
            String label() { return "<"; }
            boolean enabled() { return StorageFarms.farms.indexOf(f) > 0; }
            void press(int b) { move(f, -1); }
        });
        gui.controls.add(gui.new Button(bx3 + bw / 2 + 2, by + gap * 2, bw - bw / 2 - 2, bh, "Move this tab right")
        {
            String label() { return ">"; }
            boolean enabled() { return StorageFarms.farms.indexOf(f) < StorageFarms.farms.size() - 1; }
            void press(int b) { move(f, 1); }
        });
    }

    private void move(StorageFarms.Farm f, int dir)
    {
        int i = StorageFarms.farms.indexOf(f);
        Collections.swap(StorageFarms.farms, i, i + dir);
        StorageFarms.changed();
        gui.showTab();
    }

    private String summary()
    {
        StorageFarms.Stats st = stats();
        StringBuilder b = new StringBuilder();
        b.append(title()).append(": ").append(StorageData.exact(st.plants)).append(" of ").append(StorageData.exact(st.plots())).append(" plots planted, ").append(StorageUI.percent(st.growth)).append(" grown, ").append(StorageData.exact(st.ready)).append(" ready\n");

        for (int i = 0; i < st.crops.size(); i++)
        {
            StorageFarms.Crop c = (StorageFarms.Crop)st.crops.get(i);
            b.append(StorageFarms.cropName(c.id)).append(": ").append(StorageData.exact(c.plants)).append(" planted, ").append(StorageUI.percent(c.growth())).append(" grown, ").append(StorageData.exact(c.ready)).append(" ready\n");
        }

        return b.toString();
    }

    void click(int mx, int my, int button)
    {
        if (button != 0)
        {
            return;
        }

        if (StorageFarms.farms.isEmpty())
        {
            if (overNew(mx, my))
            {
                gui.openTab(GuiStorageSpaces.TAB_NEW);
            }

            return;
        }

        int row = view().equals("Farms") ? rowAt(mx, my) : -1;

        if (row >= 0)
        {
            KirCompat.playUiSound(mc(), "random.click", 1.0F, 1.0F);
            gui.openTab(((StorageFarms.Farm)StorageFarms.farms.get(row)).id);
        }
    }

    // ---------------------------------------------------------------- drawing

    void draw(int mx, int my, List tips)
    {
        if (StorageFarms.farms.isEmpty())
        {
            drawEmpty(mx, my);
            return;
        }

        StorageFarms.Stats st = stats();
        String v = view();

        if (v.equals("Info"))
        {
            drawInfo(farm(), st);
            return;
        }

        gui.scroll = Math.min(gui.scroll, gui.maxScroll());
        drawSummary(st, mx, my, tips);
        int w = gui.cw - 14;
        StorageUI.slot(gui.cx, gui.cy, gui.cx + w, gui.cy + gui.ch, StorageUI.WELL);

        if (rows() == 0)
        {
            StorageUI.centered(font(), st.known == 0 ? "Not seen yet: go near it" : "Nothing planted here yet", gui.cx + w / 2, gui.cy + gui.ch / 2 - 4, StorageUI.LABEL);
        }

        int hot = rowAt(mx, my);
        int h = rowHeight();

        for (int i = gui.scroll; i < Math.min(rows(), gui.scroll + visibleRows()); i++)
        {
            int y = gui.cy + (i - gui.scroll) * h;

            if (i == hot && !v.equals("Stages"))
            {
                KirCompat.drawRect(gui.cx + 1, y + 1, gui.cx + w - 1, y + h - 1, KirTheme.surface(StorageUI.ROW_HOT));
            }
            else if (i % 2 == 1)
            {
                KirCompat.drawRect(gui.cx + 1, y + 1, gui.cx + w - 1, y + h - 1, KirTheme.surface(StorageUI.ROW_ALT));
            }

            if (v.equals("Farms"))
            {
                drawFarm((StorageFarms.Farm)StorageFarms.farms.get(i), y, w, i == hot, tips);
            }
            else if (v.equals("Crops"))
            {
                drawCrop((StorageFarms.Crop)st.crops.get(i), st, y, w, i == hot, tips);
            }
            else
            {
                drawStages((StorageFarms.Crop)st.crops.get(i), y, w, mx, my, tips);
            }
        }
    }

    private static String count(int n, String word)
    {
        return StorageData.exact(n) + " " + word + (n == 1 ? "" : "s");
    }

    /** A line of totals, and bars for how much is planted, how far it has grown and how much is ready. */
    private void drawSummary(StorageFarms.Stats st, int mx, int my, List tips)
    {
        // No color codes: before 1.3 there is none that goes back to the text's own color.
        String sep = "  |  ";
        String s = count(st.plants, "plant") + sep + StorageData.exact(st.ready) + " ready" + sep + count(st.empty, "empty plot") + (st.dry > 0 ? sep + StorageData.exact(st.dry) + " dry" : "");
        StorageUI.text(font(), StorageUI.fit(font(), s, gui.pw - 16), gui.px + 8, gui.py + 20, StorageUI.LABEL);
        int w = (gui.cw - 8) / 3;
        int y = gui.py + 32;
        int x2 = gui.cx + w + 4;
        int x3 = gui.cx + (w + 4) * 2;
        StorageUI.labeledBar(font(), gui.cx, y, w, 12, st.planted(), PLANTED, "Planted");
        StorageUI.labeledBar(font(), x2, y, w, 12, st.growth, StorageUI.growthColor(st.growth), "Growth");
        StorageUI.labeledBar(font(), x3, y, w, 12, st.readyShare, READY, "Ready");

        if (StorageUI.inside(mx, my, gui.cx, y, w, 12))
        {
            tips.add("Planted\n" + StorageData.exact(st.plants) + " of " + count(st.plots(), "plot") + "\n" + count(st.empty, "empty plot") + "\n" + StorageData.exact(st.dry) + " of " + StorageData.exact(st.farmland) + " farmland dry");
        }
        else if (StorageUI.inside(mx, my, x2, y, w, 12))
        {
            tips.add("Growth\nThe average of every plant:\n0% just planted, 100% fully grown." + (farm() != null ? "\n" + grown(farm(), st) : ""));
        }
        else if (StorageUI.inside(mx, my, x3, y, w, 12))
        {
            tips.add("Ready to harvest\n" + StorageData.exact(st.ready) + " ready, " + count(st.plants, "plant") + "\nFully grown crops, and the pumpkins\nand melons beside their stems.");
        }
    }

    /** "+23% in 14m": growth since the farm was last at its lowest. */
    private static String grown(StorageFarms.Farm f, StorageFarms.Stats st)
    {
        if (f.markTime == 0L || st.plants == 0)
        {
            return "Nothing to measure yet";
        }

        return "\u00a72+" + StorageUI.percent(Math.max(0.0F, st.growth - f.mark)) + "\u00a78 in " + StorageData.ago(f.markTime).replace(" ago", "");
    }

    private void drawFarm(StorageFarms.Farm f, int y, int w, boolean hot, List tips)
    {
        StorageFarms.Stats st = StorageFarms.stats(f);
        KirCompat.drawRect(gui.cx + 1, y + 1, gui.cx + 3, y + ROW_H - 1, 0xFF000000 | f.color);
        StorageUI.item(mc(), icon(f.id), gui.cx + 5, y + 2);
        String planted = StorageUI.percent(st.planted()) + " planted";
        String ready = StorageData.compact(st.ready) + " ready";
        row(f.name, planted + "  \u00a78" + ready, ready, gui.cx + 25, y, w, st.growth);

        if (hot)
        {
            tips.add(f.name + "\n" + StorageData.exact(st.plants) + " of " + count(st.plots(), "plot") + " planted\n" + StorageUI.percent(st.growth) + " grown, " + ready + "\n" + StorageData.dimName(f.dim) + ", " + f.sizeX() + " x " + f.sizeY() + " x " + f.sizeZ() + "\n\u00a7eClick: open");
        }
    }

    private void drawCrop(StorageFarms.Crop c, StorageFarms.Stats st, int y, int w, boolean hot, List tips)
    {
        StorageUI.item(mc(), StorageFarms.cropIcon(c.id), gui.cx + 3, y + 2);
        String ready = StorageData.compact(c.ready) + " ready";
        row(StorageFarms.cropName(c.id), count(c.plants, "plant") + "  \u00a78" + ready, ready, gui.cx + 23, y, w, c.growth());

        if (hot)
        {
            tips.add(StorageFarms.cropName(c.id) + "\n" + count(c.plants, "plant") + ", " + StorageUI.percent(c.plants / (float)st.plants) + " of what is planted\n" + StorageUI.percent(c.growth()) + " grown on average\n" + StorageData.exact(c.ready) + " ready to harvest" + note(c.id));
        }
    }

    private static String note(int crop)
    {
        return StorageFarms.isStem(crop) ? "\n\u00a78Growth is the stems'; ready, the fruit" : (StorageFarms.isColumn(crop) ? "\n\u00a78Fully grown at 3 blocks high" : "");
    }

    /** A row's name, counts (the short ones when the long ones leave the name no room) and growth bar. */
    private void row(String name, String info, String brief, int x, int y, int w, float growth)
    {
        int bw = 80;
        int bx = gui.cx + w - 6 - bw;

        if (bx - 6 - font().getStringWidth(info) - 6 - x < Math.min(60, font().getStringWidth(name)))
        {
            info = brief;
        }

        int ix = bx - 6 - font().getStringWidth(info);
        StorageUI.text(font(), StorageUI.fit(font(), name, ix - 6 - x), x, y + 6, StorageUI.LABEL);
        StorageUI.text(font(), info, ix, y + 6, StorageUI.LABEL);
        StorageUI.labeledBar(font(), bx, y + 4, bw, 12, growth, StorageUI.growthColor(growth), "");
    }

    /** How many plants are at each stage, as columns from just planted to fully grown. */
    private void drawStages(StorageFarms.Crop c, int y, int w, int mx, int my, List tips)
    {
        StorageUI.item(mc(), StorageFarms.cropIcon(c.id), gui.cx + 3, y + 4);
        int x = gui.cx + 112;
        StorageUI.text(font(), StorageUI.fit(font(), StorageFarms.cropName(c.id), x - gui.cx - 27), gui.cx + 23, y + 4, StorageUI.LABEL);
        StorageUI.text(font(), StorageUI.percent(c.growth()) + " grown", gui.cx + 23, y + 15, StorageUI.MUTED);
        StorageUI.text(font(), StorageUI.fit(font(), count(c.plants, "plant"), x - gui.cx - 27), gui.cx + 23, y + 26, StorageUI.MUTED);
        int max = StorageFarms.maxStage(c.id);
        int most = 1;

        for (int i = 0; i <= max; i++)
        {
            most = Math.max(most, c.stages[i]);
        }

        int room = gui.cx + w - 4 - x;
        int base = y + STAGE_H - 4;

        for (int i = 0; i <= max; i++)
        {
            int x1 = x + room * i / (max + 1);
            int x2 = x + room * (i + 1) / (max + 1) - 2;
            int n = c.stages[i];
            int h = n > 0 ? Math.max(1, 21 * n / most) : 0;
            KirCompat.drawRect(x1, base, x2, base + 1, KirTheme.surface(StorageUI.SLOT_DARK));

            if (n > 0)
            {
                KirCompat.drawRect(x1, base - h, x2, base, KirTheme.surface(StorageUI.growthColor(i / (float)max)));
                String s = StorageData.compact(n);

                if (font().getStringWidth(s) <= x2 - x1 + 2)
                {
                    StorageUI.centered(font(), s, (x1 + x2) / 2, base - h - 9, StorageUI.LABEL);
                }
            }

            if (StorageUI.inside(mx, my, x1, y + 1, x2 - x1 + 2, STAGE_H - 2))
            {
                tips.add(StorageFarms.cropName(c.id) + (StorageFarms.isColumn(c.id) ? ", " + count(i + 1, "block") + " high" + (i == max ? " or more" : "") : ", stage " + (i + 1) + " of " + (max + 1)) + "\n" + StorageUI.percent(i / (float)max) + " grown\n" + count(n, "plant") + " (" + StorageUI.percent(n / (float)c.plants) + ")" + (i == max ? "\n\u00a7eFully grown" : ""));
            }
        }
    }

    private void drawInfo(StorageFarms.Farm f, StorageFarms.Stats st)
    {
        StorageUI.text(font(), "Name", gui.px + 8, gui.py + 20, StorageUI.MUTED);
        gui.rename.drawTextBox();
        StringBuilder crops = new StringBuilder();

        for (int i = 0; i < st.crops.size(); i++)
        {
            StorageFarms.Crop c = (StorageFarms.Crop)st.crops.get(i);
            crops.append(i > 0 ? ", " : "").append(StorageData.exact(c.plants)).append(' ').append(StorageFarms.cropName(c.id).toLowerCase());
        }

        String[] lines = new String[] {
            "Area  \u00a78x " + f.x1 + ".." + f.x2 + "  y " + f.y1 + ".." + f.y2 + "  z " + f.z1 + ".." + f.z2 + "  (" + f.sizeX() + " x " + f.sizeY() + " x " + f.sizeZ() + ", " + StorageData.dimName(f.dim) + ")",
            "Grows  \u00a78" + (crops.length() > 0 ? crops.toString() : "nothing"),
            "Planted  \u00a78" + StorageData.exact(st.plants) + " of " + count(st.plots(), "plot") + " (" + StorageUI.percent(st.planted()) + "), " + StorageData.exact(st.ready) + " ready",
            "Farmland  \u00a78" + count(st.farmland, "block") + ", " + StorageData.exact(st.dry) + " dry",
            "Growth  \u00a78" + StorageUI.percent(st.growth) + " on average, " + grown(f, st),
            "Created  \u00a78" + StorageData.ago(f.created)
        };

        for (int i = 0; i < lines.length; i++)
        {
            StorageUI.text(font(), StorageUI.fit(font(), lines[i], gui.cw), gui.cx, gui.py + 35 + i * 10, StorageUI.LABEL);
        }
    }

    private boolean overNew(int mx, int my)
    {
        return StorageUI.inside(mx, my, gui.px + gui.pw / 2 - 80, gui.cy + gui.ch / 2 + 10, 160, 20);
    }

    private void drawEmpty(int mx, int my)
    {
        int x = gui.px + gui.pw / 2;
        int y = gui.cy + gui.ch / 2 - 30;
        StorageUI.centered(font(), "No farms yet.", x, y, StorageUI.LABEL);
        StorageUI.centered(font(), "Select the area of a farm: left-click one corner,", x, y + 14, StorageUI.MUTED);
        StorageUI.centered(font(), "right-click the other, then press Enter.", x, y + 25, StorageUI.MUTED);
        int by = gui.cy + gui.ch / 2 + 10;
        int state = overNew(mx, my) ? 2 : 1;
        StorageUI.button(mc(), x - 80, by, 160, 20, state);
        StorageUI.buttonText(font(), "Select a Farm", x - 80, by, 160, 20, state);
    }

    /** Where the numbers come from: chunks the client has, or as they were last seen (or saved). */
    String source()
    {
        if (StorageFarms.farms.isEmpty())
        {
            return "";
        }

        StorageFarms.Stats st = stats();
        int cached = st.known - st.live;
        int unseen = st.chunks - st.known;

        if (cached == 0 && unseen == 0)
        {
            return "Live";
        }

        String s = st.live + " of " + count(st.chunks, "chunk") + " live";

        if (cached > 0)
        {
            s += ", oldest seen " + StorageData.ago(st.oldest);
        }

        return s + (unseen > 0 ? ", \u00a7c" + unseen + " not seen yet" : "");
    }
}
