package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Zentrale GUI (Taste O). Vier Tabs: Boden, Drop-Blocker, Texturen, Look & HUD. */
public class ItemTweaksScreen extends Screen {
	private static final int ROW = 24;
	private static final int[][] PALETTE = {
			{79, 195, 247}, {102, 187, 106}, {255, 112, 67}, {171, 71, 188}, {255, 213, 79}, {236, 64, 122}, {255, 255, 255}
	};
	private static final String[] TABS = {"Boden", "Drop-Blocker", "Texturen", "Look & HUD"};

	private int tab = 0;
	private int listPage = 0;
	private int paletteIdx = 0;
	private String status = "";
	private String itemFieldText = "";
	private String texSrcText = "";
	private String texDstText = "item/";

	private int px, py, pw, ph, cx, cw, colW, y0;

	public ItemTweaksScreen() {
		super(Component.literal("Item Tweaks"));
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}

	@Override
	protected void init() {
		Config c = Config.get();
		pw = Math.min(this.width - 16, 400);
		ph = Math.min(this.height - 16, 262);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		cx = px + 10;
		cw = pw - 20;
		colW = (cw - 8) / 2;
		y0 = py + 50;

		// Panel + Beschriftungen werden VOR den Widgets gezeichnet (Renderable-Lambda, unabhängig vom Methodennamen).
		this.addRenderableOnly((g, mx, my, dt) -> drawPanel(g));

		int tw = cw / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			addRenderableWidget(Button.builder(Component.literal(TABS[i]), b -> { tab = idx; listPage = 0; status = ""; rebuildWidgets(); })
					.bounds(cx + i * tw, py + 22, tw - 2, 20).build());
		}

		switch (tab) {
			case 0 -> buildGround(c);
			case 1 -> buildBlocker(c);
			case 2 -> buildTextures();
			case 3 -> buildLook(c);
		}

		addRenderableWidget(Button.builder(Component.literal("Zurücksetzen"), b -> { Config.reset(); rebuildWidgets(); })
				.bounds(cx, py + ph - 26, 110, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
				.bounds(cx + cw - 110, py + ph - 26, 110, 20).build());
	}

	// ------------------------------------------------------------------ Tab 0
	private void buildGround(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Boden-Tweaks", () -> c.groundEnabled, v -> c.groundEnabled = v);
		cycle(lx, y0 + ROW, colW, "Drehung", Config.SpinMode.values(), () -> c.spinMode, v -> c.spinMode = v, e -> e.label);
		slider(lx, y0 + ROW * 2, colW, "Dreh-Tempo", -4f, 4f, c.spinSpeed, v -> c.spinSpeed = v, "%.2f");
		cycle(lx, y0 + ROW * 3, colW, "Schweben", Config.BobMode.values(), () -> c.bobMode, v -> c.bobMode = v, e -> e.label);
		slider(lx, y0 + ROW * 4, colW, "Schwebe-Tempo", 0f, 4f, c.bobSpeed, v -> c.bobSpeed = v, "%.2f");

		slider(rx, y0 + ROW, colW, "Item-Größe", 0.25f, 4f, c.itemScale, v -> c.itemScale = v, "x%.2f");
		toggle(rx, y0 + ROW * 2, colW, "Flach liegen", () -> c.flat, v -> c.flat = v);
		slider(rx, y0 + ROW * 3, colW, "Flach-Höhe", -0.6f, 0.4f, c.flatOffset, v -> c.flatOffset = v, "%.2f");
		cycle(rx, y0 + ROW * 4, colW, "Drop-Richtung", Config.DropDir.values(), () -> c.dropDir, v -> c.dropDir = v, e -> e.label);
		slider(rx, y0 + ROW * 5, colW, "Drop-Stärke", 0f, 4f, c.dropPower, v -> c.dropPower = v, "x%.2f");
	}

	// ------------------------------------------------------------------ Tab 1
	private void buildBlocker(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Drop-Blocker", () -> c.blockerEnabled, v -> c.blockerEnabled = v);
		cycle(rx, y0, colW, "Modus", Config.BlockMode.values(), () -> c.blockMode, v -> c.blockMode = v, e -> e.label);

		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addBlocked(DropBlocker.idOf(s));
		}).bounds(lx, y0 + ROW, colW, 20).build());

		EditBox box = new EditBox(this.font, rx, y0 + ROW, colW - 24, 20, Component.literal("Item-ID"));
		box.setMaxLength(100);
		box.setHint(Component.literal("minecraft:diamond"));
		box.setValue(itemFieldText);
		box.setResponder(s -> itemFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			Identifier id = Identifier.tryParse(itemFieldText.trim().toLowerCase(Locale.ROOT));
			if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
			addBlocked(id.toString());
			itemFieldText = "";
			rebuildWidgets();
		}).bounds(rx + colW - 20, y0 + ROW, 20, 20).build());

		List<String> list = c.blockedItems;
		int perPage = 4;
		int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < perPage; i++) {
			int idx = listPage * perPage + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); rebuildWidgets(); })
					.bounds(cx + cw - 20, y0 + ROW * 2 + 6 + i * 22, 20, 20).build());
		}
		pageButtons(y0 + ROW * 2 + 6 + perPage * 22, pages);
	}

	private void addBlocked(String id) {
		List<String> list = Config.get().blockedItems;
		if (!list.contains(id)) list.add(id);
		status = "Hinzugefügt: " + id;
		rebuildWidgets();
	}

	// ------------------------------------------------------------------ Tab 2
	private void buildTextures() {
		EditBox src = new EditBox(this.font, cx, y0 + 12, cw, 20, Component.literal("PNG-Pfad"));
		src.setMaxLength(512);
		src.setHint(Component.literal("Voller Pfad zu deiner PNG, z.B. C:\\Bilder\\mein_diamant.png"));
		src.setValue(texSrcText);
		src.setResponder(s -> texSrcText = s);
		addRenderableWidget(src);

		EditBox dst = new EditBox(this.font, cx, y0 + 38, cw - 110, 20, Component.literal("Ziel"));
		dst.setMaxLength(128);
		dst.setValue(texDstText);
		dst.setResponder(s -> texDstText = s);
		addRenderableWidget(dst);
		addRenderableWidget(Button.builder(Component.literal("Importieren"), b -> {
			String err = TexturePack.importPng(texSrcText, texDstText);
			status = err == null ? "Importiert! Dann 'Neu laden' klicken." : err;
			rebuildWidgets();
		}).bounds(cx + cw - 106, y0 + 38, 106, 20).build());

		addRenderableWidget(Button.builder(Component.literal("Neu laden"), b -> {
			Minecraft.getInstance().reloadResourcePacks();
			status = "Ressourcen werden neu geladen ...";
		}).bounds(cx, y0 + 64, 100, 20).build());

		List<String> files = TexturePack.list();
		int perPage = 3;
		int pages = Math.max(1, (files.size() + perPage - 1) / perPage);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < perPage; i++) {
			int idx = listPage * perPage + i;
			if (idx >= files.size()) break;
			final String rel = files.get(idx);
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { TexturePack.delete(rel); rebuildWidgets(); })
					.bounds(cx + cw - 20, y0 + 90 + i * 22, 20, 20).build());
		}
		pageButtons(y0 + 64, pages, cx + 106);
	}

	// ------------------------------------------------------------------ Tab 3
	private void buildLook(Config c) {
		int lx = cx, rx = cx + colW + 8;
		slider(lx, y0, colW, "Rot", 0, 255, c.accentR, v -> c.accentR = Math.round(v), "%.0f");
		slider(lx, y0 + ROW, colW, "Grün", 0, 255, c.accentG, v -> c.accentG = Math.round(v), "%.0f");
		slider(lx, y0 + ROW * 2, colW, "Blau", 0, 255, c.accentB, v -> c.accentB = Math.round(v), "%.0f");
		addRenderableWidget(Button.builder(Component.literal("Farb-Preset"), b -> {
			int[] p = PALETTE[paletteIdx++ % PALETTE.length];
			c.accentR = p[0]; c.accentG = p[1]; c.accentB = p[2];
			rebuildWidgets();
		}).bounds(lx, y0 + ROW * 3, colW, 20).build());

		cycle(rx, y0, colW, "Stil", Config.Style.values(), () -> c.style, v -> c.style = v, e -> e.label);
		slider(rx, y0 + ROW, colW, "GUI-Deckkraft", 0.05f, 1f, c.guiOpacity, v -> c.guiOpacity = v, "%.2f");
		toggle(rx, y0 + ROW * 2, colW, "HUD anzeigen", () -> c.hudEnabled, v -> c.hudEnabled = v);
		cycle(rx, y0 + ROW * 3, colW, "HUD-Ecke", Config.Corner.values(), () -> c.hudCorner, v -> c.hudCorner = v, e -> e.label);
		slider(rx, y0 + ROW * 4, colW, "HUD-Deckkraft", 0f, 1f, c.hudOpacity, v -> c.hudOpacity = v, "%.2f");
	}

	// ------------------------------------------------------------------ Zeichnen
	private void drawPanel(GuiGraphicsExtractor g) {
		Config c = Config.get();
		Theme.panel(g, px, py, pw, ph, c.guiOpacity);
		g.text(this.font, "Item Tweaks", cx, py + 8, c.accent(), true);

		int tw = cw / TABS.length;
		g.fill(cx + tab * tw, py + 43, cx + tab * tw + tw - 2, py + 45, c.accent());

		switch (tab) {
			case 0 -> g.text(this.font, "Wirkt auf Items, die auf dem Boden liegen (Drop-Richtung: nur Einzelspieler).", cx, y0 + ROW * 6 + 4, 0xFFAAAAAA, false);
			case 1 -> {
				List<String> list = c.blockedItems;
				g.text(this.font, "Liste (" + list.size() + "):", cx, y0 + ROW * 2 - 4, 0xFFAAAAAA, false);
				for (int i = 0; i < 4; i++) {
					int idx = listPage * 4 + i;
					if (idx >= list.size()) break;
					g.text(this.font, list.get(idx), cx + 4, y0 + ROW * 2 + 12 + i * 22, 0xFFFFFFFF, false);
				}
			}
			case 2 -> {
				g.text(this.font, "PNG-Datei (voller Pfad) und Ziel-Textur:", cx, y0, 0xFFAAAAAA, false);
				List<String> files = TexturePack.list();
				g.text(this.font, "Paket: " + TexturePack.root(), cx, y0 + 90 - 12, 0xFF888888, false);
				for (int i = 0; i < 3; i++) {
					int idx = listPage * 3 + i;
					if (idx >= files.size()) break;
					String rel = files.get(idx);
					g.text(this.font, rel + "  (" + TexturePack.info(rel) + ")", cx + 4, y0 + 96 + i * 22, 0xFFFFFFFF, false);
				}
			}
			default -> { }
		}
		if (!status.isEmpty()) g.text(this.font, status, cx + 120, py + ph - 20, c.accent(), false);
	}

	// ------------------------------------------------------------------ Helfer
	private void pageButtons(int y, int pages) { pageButtons(y, pages, cx); }

	private void pageButtons(int y, int pages, int x) {
		addRenderableWidget(Button.builder(Component.literal("<"), b -> { listPage = Math.max(0, listPage - 1); rebuildWidgets(); })
				.bounds(x, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal(">"), b -> { listPage = Math.min(pages - 1, listPage + 1); rebuildWidgets(); })
				.bounds(x + 24, y, 20, 20).build());
	}

	private void toggle(int x, int y, int w, String label, Supplier<Boolean> get, Consumer<Boolean> set) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + (get.get() ? "AN" : "AUS")), b -> {
			boolean n = !get.get();
			set.accept(n);
			b.setMessage(Component.literal(label + ": " + (n ? "AN" : "AUS")));
		}).bounds(x, y, w, 20).build());
	}

	private <E extends Enum<E>> void cycle(int x, int y, int w, String label, E[] values, Supplier<E> get, Consumer<E> set, Function<E, String> name) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + name.apply(get.get())), b -> {
			E n = values[(get.get().ordinal() + 1) % values.length];
			set.accept(n);
			b.setMessage(Component.literal(label + ": " + name.apply(n)));
		}).bounds(x, y, w, 20).build());
	}

	private void slider(int x, int y, int w, String label, float min, float max, float cur, Consumer<Float> set, String fmt) {
		addRenderableWidget(new Slider(x, y, w, 20, label, min, max, cur, set, fmt));
	}

	private static class Slider extends AbstractSliderButton {
		private final String label;
		private final float min, max;
		private final Consumer<Float> set;
		private final String fmt;

		Slider(int x, int y, int w, int h, String label, float min, float max, float cur, Consumer<Float> set, String fmt) {
			super(x, y, w, h, Component.empty(), (Math.max(min, Math.min(max, cur)) - min) / (max - min));
			this.label = label; this.min = min; this.max = max; this.set = set; this.fmt = fmt;
			updateMessage();
		}

		private float val() { return (float) (min + (max - min) * this.value); }

		@Override
		protected void updateMessage() {
			if (label == null) return;
			setMessage(Component.literal(label + ": " + String.format(Locale.ROOT, fmt, val())));
		}

		@Override
		protected void applyValue() { set.accept(val()); }
	}
}
