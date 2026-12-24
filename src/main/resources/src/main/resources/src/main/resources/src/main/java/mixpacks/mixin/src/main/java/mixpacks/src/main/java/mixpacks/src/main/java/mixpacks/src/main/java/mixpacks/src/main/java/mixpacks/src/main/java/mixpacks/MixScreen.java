package mixpacks;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

public class MixScreen extends Screen {
    private record Icon(Identifier id, int w, int h, int frame) {}

    private static final int PANEL = 0xD0202430, CARD = 0x50FFFFFF, HOVER = 0x80FFFFFF;
    private static final int ACCENT = 0xFF3D7BE0, WHITE = 0xFFFFFFFF, GRAY = 0xFFB0B4C0;
    private static final int CELL_W = 62, CELL_H = 56, ROW = 14;
    private static int nextIcon;

    private final Map<String, String> choice = MixConfig.get();
    private final Map<String, Icon> icons = new HashMap<>();
    private final List<String> options = new ArrayList<>(); // null = стандарт
    private Category category = Category.ALL.get(0);
    private int x, y, w, h, gridX, gridW, sideX, columns;
    private int scroll, menuScroll;
    private boolean iconLoaded;

    public MixScreen() {
        super(Text.literal("MixPacks"));
    }

    @Override
    protected void init() {
        w = Math.min(width - 16, 540);
        h = Math.min(height - 16, 290);
        x = (width - w) / 2;
        y = (height - h) / 2;
        gridX = x + 108;
        sideX = x + w - 104;
        gridW = sideX - gridX - 8;
        columns = Math.max(1, gridW / CELL_W);
        PackLibrary.scan();
        select(category);
    }

    private void select(Category value) {
        category = value;
        scroll = 0;
        options.clear();
        options.add(null);
        for (PackLibrary.Pack pack : PackLibrary.all()) {
            if (PackLibrary.has(value, pack)) options.add(pack.name());
        }
    }

    private int top() { return y + 24; }
    private int bottom() { return y + h - 6; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void box(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x + 2, y, x + w - 2, y + 1, color);
        c.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        c.fill(x, y + 2, x + w, y + h - 2, color);
        c.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        c.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    private String shorten(String s, int max) {
        if (textRenderer.getWidth(s) <= max) return s;
        return textRenderer.trimToWidth(s, max - textRenderer.getWidth("...")) + "...";
    }

    private static String title(String pack) {
        if (pack == null) return "Стандарт";
        return pack.toLowerCase().endsWith(".zip") ? pack.substring(0, pack.length() - 4) : pack;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        iconLoaded = false;
        String tooltip = null;

        box(c, x, y, w - 110, h, PANEL);
        box(c, sideX, y, 104, h, PANEL);
        c.drawTextWithShadow(textRenderer, "MixPacks", x + 10, y + 9, WHITE);
        c.drawTextWithShadow(textRenderer,
                shorten(category.title() + "  (" + options.size() + ")", gridW), gridX, y + 9, WHITE);

        // Категории
        c.enableScissor(x, top(), gridX, bottom());
        for (int i = 0; i < Category.ALL.size(); i++) {
            Category cat = Category.ALL.get(i);
            int ry = top() + i * ROW - menuScroll;
            boolean hover = my >= top() && my < bottom() && in(mx, my, x + 5, ry, 96, ROW - 1);
            if (cat == category) box(c, x + 5, ry, 96, ROW - 1, ACCENT);
            else if (hover) box(c, x + 5, ry, 96, ROW - 1, CARD);
            c.drawTextWithShadow(textRenderer, shorten(cat.title(), 88), x + 9, ry + 3,
                    cat == category ? WHITE : GRAY);
        }
        c.disableScissor();

        // Варианты
        String current = choice.get(category.id());
        c.enableScissor(gridX, top(), gridX + gridW, bottom());
        for (int i = 0; i < options.size(); i++) {
            int cx = gridX + (i % columns) * CELL_W;
            int cy = top() + (i / columns) * CELL_H - scroll;
            if (cy + CELL_H < top() || cy > bottom()) continue;
            String pack = options.get(i);
            boolean hover = my >= top() && my < bottom()
                    && in(mx, my, cx, cy, CELL_W - 4, CELL_H - 4);
            boolean active = java.util.Objects.equals(pack, current);
            box(c, cx, cy, CELL_W - 4, CELL_H - 4, active ? ACCENT : hover ? HOVER : CARD);
            drawIcon(c, pack, cx + (CELL_W - 4) / 2, cy + 20, 30);
            c.drawCenteredTextWithShadow(textRenderer, shorten(title(pack), CELL_W - 10),
                    cx + (CELL_W - 4) / 2, cy + CELL_H - 15, WHITE);
            if (hover) tooltip = title(pack);
        }
        c.disableScissor();

        // Правая панель
        c.drawTextWithShadow(textRenderer, "Выбрано", sideX + 8, y + 9, GRAY);
        if (client != null && client.player != null) {
            InventoryScreen.drawEntity(c, sideX + 8, y + 22, sideX + 96, y + 112,
                    38, 0.0625f, mx, my, client.player);
        }
        int center = sideX + 52;
        drawIcon(c, current, center, y + 132, 32);
        c.drawCenteredTextWithShadow(textRenderer, shorten(title(current), 92), center, y + 153, WHITE);
        c.drawCenteredTextWithShadow(textRenderer, shorten(category.title(), 92), center, y + 165, GRAY);
        button(c, "Папка паков", y + h - 60, CARD, mx, my);
        button(c, "Сбросить всё", y + h - 41, CARD, mx, my);
        button(c, "Готово", y + h - 22, ACCENT, mx, my);

        if (tooltip != null) c.drawTooltip(textRenderer, Text.literal(tooltip), mx, my);
    }

    private void button(DrawContext c, String text, int by, int color, int mx, int my) {
        box(c, sideX + 6, by, 92, 16, in(mx, my, sideX + 6, by, 92, 16) ? HOVER : color);
        c.drawCenteredTextWithShadow(textRenderer, text, sideX + 52, by + 4, WHITE);
    }

    private void drawIcon(DrawContext c, String pack, int cx, int cy, int size) {
        if (pack == null) {
            c.drawCenteredTextWithShadow(textRenderer, "—", cx, cy - 4, GRAY);
            return;
        }
        String key = category.id() + "|" + pack;
        if (!icons.containsKey(key)) {
            if (iconLoaded) return; // не больше одной картинки за кадр
            iconLoaded = true;
            icons.put(key, loadIcon(pack));
        }
        Icon icon = icons.get(key);
        if (icon == null) {
            c.drawCenteredTextWithShadow(textRenderer, "?", cx, cy - 4, GRAY);
            return;
        }
        float scale = (float) size / Math.max(icon.w(), icon.frame());
        int dw = Math.max(1, Math.round(icon.w() * scale));
        int dh = Math.max(1, Math.round(icon.frame() * scale));
        c.drawTexture(RenderLayer::getGuiTextured, icon.id(), cx - dw / 2, cy - dh / 2, 0f, 0f,
                dw, dh, icon.w(), icon.frame(), icon.w(), icon.h());
    }

    private Icon loadIcon(String name) {
        PackLibrary.Pack pack = PackLibrary.get(name);
        if (pack == null || client == null) return null;
        Path path = null;
        for (String icon : category.icons()) {
            path = pack.files().get("minecraft/" + icon);
            if (path != null) break;
        }
        if (path == null) {
            Map<String, Path> files = PackLibrary.collect(category, pack);
            path = files.keySet().stream().filter(k -> k.endsWith(".png")).sorted()
                    .findFirst().map(files::get).orElse(null);
        }
        if (path == null) return null;
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(in);
            int iw = image.getWidth(), ih = image.getHeight();
            Identifier id = Identifier.of("mixpacks", "icon/" + nextIcon++);
            client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
            // У анимированных текстур показываем первый кадр
            return new Icon(id, iw, ih, ih > iw && ih % iw == 0 ? iw : ih);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (in(mx, my, sideX + 6, y + h - 60, 92, 16)) {
            Util.getOperatingSystem().open(PackLibrary.folder().toUri());
            return true;
        }
        if (in(mx, my, sideX + 6, y + h - 41, 92, 16)) {
            choice.clear();
            return true;
        }
        if (in(mx, my, sideX + 6, y + h - 22, 92, 16)) {
            boolean changed = !choice.equals(MixConfig.get());
            if (changed) MixConfig.save(choice);
            close();
            if (changed && client != null) client.reloadResources();
            return true;
        }
        if (my >= top() && my < bottom()) {
            for (int i = 0; i < Category.ALL.size(); i++) {
                if (in(mx, my, x + 5, top() + i * ROW - menuScroll, 96, ROW - 1)) {
                    select(Category.ALL.get(i));
                    return true;
                }
            }
            for (int i = 0; i < options.size(); i++) {
                int cx = gridX + (i % columns) * CELL_W;
                int cy = top() + (i / columns) * CELL_H - scroll;
                if (in(mx, my, cx, cy, CELL_W - 4, CELL_H - 4)) {
                    String pack = options.get(i);
                    if (pack == null) choice.remove(category.id());
                    else choice.put(category.id(), pack);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int view = bottom() - top();
        if (mx < gridX) {
            int max = Math.max(0, Category.ALL.size() * ROW - view);
            menuScroll = Math.max(0, Math.min(max, menuScroll - (int) (dy * ROW * 2)));
        } else {
            int rows = (options.size() + columns - 1) / columns;
            int max = Math.max(0, rows * CELL_H - view);
            scroll = Math.max(0, Math.min(max, scroll - (int) (dy * 28)));
        }
        return true;
    }

    @Override
    public void removed() {
        if (client != null) {
            for (Icon icon : icons.values()) {
                if (icon != null) client.getTextureManager().destroyTexture(icon.id());
            }
        }
        icons.clear();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
