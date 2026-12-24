package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Inventory Summary (links) und Pinned-Panel (rechts) am Survival-Inventar.
 * Die Panels werden nur angezeigt, wenn genug Platz ist (kein offenes Rezeptbuch, genug Breite),
 * damit nichts überlappt - auch bei großen GUI-Skalierungen.
 */
public final class InventoryPanels {
	private static final int PER_PAGE = 7, ROW_H = 18, PANEL_W = 128, HEAD = 16;

	private InventoryPanels() {}

	private record Row(ItemStack stack, String id, int count, String name) {}

	public static void install(Supplier<int[]> geo, Consumer<Button> addWidget, Consumer<Renderable> addRenderable) {
		Config c = Config.get();
		if (!c.modEnabled || (!c.summaryEnabled && !c.pinnedPanelEnabled && !c.sortButtonEnabled)) return;
		if (Minecraft.getInstance().player == null) return;
		new Panels(geo).build(addWidget, addRenderable);
	}

	private static final class Panels {
		private final Supplier<int[]> geo;
		private List<Row> summary = new ArrayList<>();
		private List<Row> pinned = new ArrayList<>();
		private int sumPage, pinPage;
		private final Button[] sumPin = new Button[PER_PAGE];
		private final Button[] pinRem = new Button[PER_PAGE];
		private Button sumPrev, sumNext, pinPrev, pinNext;
		private Button sortBtn, presetBtn, layoutSaveBtn, layoutApplyBtn;
		private String lastPresetLabel = "";

		Panels(Supplier<int[]> geo) { this.geo = geo; }

		void build(Consumer<Button> addWidget, Consumer<Renderable> addRenderable) {
			// Zuerst das Zeichnen (liegt hinter den Buttons), dann die Buttons.
			addRenderable.accept((g, mx, my, dt) -> frame(g));
			for (int i = 0; i < PER_PAGE; i++) {
				final int idx = i;
				sumPin[i] = btn("+", 14, b -> togglePin(summary, sumPage, idx));
				pinRem[i] = btn("x", 14, b -> togglePin(pinned, pinPage, idx));
				addWidget.accept(sumPin[i]);
				addWidget.accept(pinRem[i]);
			}
			sumPrev = btn("<", 16, b -> sumPage = Math.max(0, sumPage - 1));
			sumNext = btn(">", 16, b -> sumPage++);
			pinPrev = btn("<", 16, b -> pinPage = Math.max(0, pinPage - 1));
			pinNext = btn(">", 16, b -> pinPage++);
			for (Button b : new Button[] {sumPrev, sumNext, pinPrev, pinNext}) addWidget.accept(b);

			// Sortier-Buttons unter dem Inventar: [Preset wechseln] [Sortieren]
			sortBtn = Button.builder(Component.literal("Sortieren"), b -> InventorySorter.start())
					.bounds(0, 0, 64, 14).build();
			presetBtn = Button.builder(Component.literal("Preset"), b -> {
				Config cc = Config.get();
				cc.activeSortPreset = (cc.activeSortPreset + 1) % Math.max(1, cc.sortPresets.size());
				Config.save();
			}).bounds(0, 0, 100, 14).build();
			addWidget.accept(presetBtn);
			addWidget.accept(sortBtn);

			// zweite Reihe: Layout speichern / anwenden
			layoutSaveBtn = Button.builder(Component.literal("Layout speichern"), b -> InventorySorter.say(LayoutManager.capture()))
					.bounds(0, 0, 106, 14).build();
			layoutApplyBtn = Button.builder(Component.literal("Anwenden"), b -> InventorySorter.startLayout())
					.bounds(0, 0, 66, 14).build();
			addWidget.accept(layoutSaveBtn);
			addWidget.accept(layoutApplyBtn);
		}

		private static Button btn(String label, int w, Button.OnPress press) {
			return Button.builder(Component.literal(label), press).bounds(0, 0, w, 14).build();
		}

		private void togglePin(List<Row> rows, int page, int idx) {
			int i = page * PER_PAGE + idx;
			if (i < 0 || i >= rows.size()) return;
			List<String> pins = Config.get().pinnedItems;
			String id = rows.get(i).id();
			if (!pins.remove(id)) pins.add(id);
			Config.save();
		}

		// ---- Daten ----
		private void refresh(Player p) {
			Map<String, int[]> counts = new LinkedHashMap<>();
			Map<String, ItemStack> reps = new HashMap<>();
			Inventory inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (s.isEmpty()) continue;
				String id = DropBlocker.idOf(s);
				counts.computeIfAbsent(id, k -> new int[1])[0] += s.getCount();
				reps.putIfAbsent(id, s.copyWithCount(1));
			}
			List<Row> sum = new ArrayList<>();
			for (Map.Entry<String, int[]> e : counts.entrySet()) {
				ItemStack rep = reps.get(e.getKey());
				sum.add(new Row(rep, e.getKey(), e.getValue()[0], rep.getItemName().getString()));
			}
			sum.sort(Comparator.comparingInt(Row::count).reversed());
			summary = sum;

			List<Row> pins = new ArrayList<>();
			for (String id : Config.get().pinnedItems) {
				Identifier ident = Identifier.tryParse(id);
				if (ident == null) continue;
				Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ident);
				if (item.isEmpty()) continue;
				ItemStack st = new ItemStack(item.get());
				int[] cnt = counts.get(id);
				pins.add(new Row(st, id, cnt == null ? 0 : cnt[0], st.getItemName().getString()));
			}
			pinned = pins;
		}

		// ---- Layout ----
		private int[] summaryRect(int[] g, Config c) {
			if (!c.summaryEnabled) return null;
			boolean recipeBookOpen = Math.abs(g[0] - (g[4] - g[2]) / 2) > 2;
			int x = g[0] - PANEL_W - 6;
			if (recipeBookOpen || x < 2) return null;
			return new int[] {x, g[1], PANEL_W, g[3]};
		}

		private int[] pinnedRect(int[] g, Config c) {
			if (!c.pinnedPanelEnabled) return null;
			int x = g[0] + g[2] + 6;
			Player p = Minecraft.getInstance().player;
			if (p != null && !p.getActiveEffects().isEmpty()) {
				// Vanilla zeigt Effekte rechts neben dem Inventar: Panel daneben schieben
				int avail = g[4] - (g[0] + g[2] + 2);
				x += (avail >= 120 ? 120 : 32) + 4;
			}
			if (x + PANEL_W > g[4] - 2) return null;
			return new int[] {x, g[1], PANEL_W, g[3]};
		}

		// ---- Zeichnen (pro Frame) ----
		private void frame(GuiGraphicsExtractor g) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			Config c = Config.get();
			int[] geo = this.geo.get();
			refresh(mc.player);

			int[] sr = summaryRect(geo, c);
			int[] pr = pinnedRect(geo, c);

			sumPage = clampPage(sumPage, summary.size());
			pinPage = clampPage(pinPage, pinned.size());

			if (sr != null) drawPanel(g, mc, c, sr, "Übersicht (" + summary.size() + ")", summary, sumPage, true);
			if (pr != null) drawPanel(g, mc, c, pr, "Angepinnt (" + pinned.size() + ")", pinned, pinPage, false);

			layoutButtons(sr, summary, sumPage, sumPin, sumPrev, sumNext, true, c);
			layoutButtons(pr, pinned, pinPage, pinRem, pinPrev, pinNext, false, c);
			layoutSortButtons(g, mc, c, geo);
		}

		private void layoutSortButtons(GuiGraphicsExtractor g, Minecraft mc, Config c, int[] geo) {
			boolean show = c.modEnabled && c.sortButtonEnabled;
			sortBtn.visible = show;
			presetBtn.visible = show;
			layoutSaveBtn.visible = show;
			layoutApplyBtn.visible = show;
			boolean idle = !InventorySorter.running();
			sortBtn.active = show && idle;
			presetBtn.active = show;
			layoutSaveBtn.active = show;
			layoutApplyBtn.active = show && idle && LayoutManager.exists();
			if (!show) return;
			int y = Math.min(geo[1] + geo[3] + 3, geo[5] - 34);
			int right = geo[0] + geo[2];
			// Reihe 1: [Preset] [Sortieren]   Reihe 2: [Layout speichern] [Anwenden]
			sortBtn.setX(right - 64);
			sortBtn.setY(y);
			presetBtn.setX(right - 64 - 4 - 100);
			presetBtn.setY(y);
			layoutApplyBtn.setX(right - 66);
			layoutApplyBtn.setY(y + 16);
			layoutSaveBtn.setX(right - 66 - 4 - 106);
			layoutSaveBtn.setY(y + 16);
			String label = fit(mc, c.currentSortPreset().name, 92);
			if (!label.equals(lastPresetLabel)) {
				lastPresetLabel = label;
				presetBtn.setMessage(Component.literal(label));
			}
			String toast = InventorySorter.status();
			if (toast != null) g.text(mc.font, toast, right - mc.font.width(toast), y + 34, c.accent(), true);
		}

		private static int clampPage(int page, int size) {
			int pages = Math.max(1, (size + PER_PAGE - 1) / PER_PAGE);
			return Math.max(0, Math.min(pages - 1, page));
		}

		private void layoutButtons(int[] r, List<Row> rows, int page, Button[] rowBtns, Button prev, Button next, boolean isSummary, Config c) {
			boolean show = r != null;
			int pages = Math.max(1, (rows.size() + PER_PAGE - 1) / PER_PAGE);
			prev.visible = show && pages > 1;
			next.visible = show && pages > 1;
			prev.active = prev.visible;
			next.active = next.visible;
			if (show) {
				int ny = r[1] + r[3] - 18;
				prev.setX(r[0] + 6); prev.setY(ny);
				next.setX(r[0] + r[2] - 22); next.setY(ny);
			}
			for (int i = 0; i < PER_PAGE; i++) {
				Button b = rowBtns[i];
				int idx = page * PER_PAGE + i;
				boolean vis = show && idx < rows.size();
				b.visible = vis;
				b.active = vis;
				if (vis) {
					b.setX(r[0] + r[2] - 18);
					b.setY(r[1] + HEAD + i * ROW_H + 2);
					if (isSummary) b.setMessage(Component.literal(c.pinnedItems.contains(rows.get(idx).id()) ? "-" : "+"));
				}
			}
		}

		private void drawPanel(GuiGraphicsExtractor g, Minecraft mc, Config c, int[] r, String title, List<Row> rows, int page, boolean isSummary) {
			Theme.panel(g, r[0], r[1], r[2], r[3], c.guiOpacity);
			g.text(mc.font, title, r[0] + 6, r[1] + 5, c.accent(), true);
			for (int i = 0; i < PER_PAGE; i++) {
				int idx = page * PER_PAGE + i;
				if (idx >= rows.size()) break;
				Row row = rows.get(idx);
				int y = r[1] + HEAD + i * ROW_H;
				IconDraw.item(g, row.stack(), r[0] + 4, y);
				String cnt = row.count() > 0 || isSummary ? String.valueOf(row.count()) : "0";
				int cw = mc.font.width(cnt);
				g.text(mc.font, cnt, r[0] + r[2] - 22 - cw, y + 5, row.count() == 0 ? 0xFFFF7777 : 0xFFFFFFFF, true);
				int maxW = r[2] - 24 - cw - 26;
				g.text(mc.font, fit(mc, row.name(), maxW), r[0] + 24, y + 5, 0xFFDDDDDD, false);
			}
			int pages = Math.max(1, (rows.size() + PER_PAGE - 1) / PER_PAGE);
			if (pages > 1) {
				String t = (page + 1) + "/" + pages;
				g.text(mc.font, t, r[0] + (r[2] - mc.font.width(t)) / 2, r[1] + r[3] - 15, 0xFFAAAAAA, false);
			}
			if (rows.isEmpty()) {
				g.text(mc.font, isSummary ? "Inventar leer" : "Nichts angepinnt", r[0] + 6, r[1] + HEAD + 4, 0xFF999999, false);
			}
		}

		private static String fit(Minecraft mc, String s, int maxW) {
			if (mc.font.width(s) <= maxW) return s;
			String t = s;
			while (t.length() > 1 && mc.font.width(t + "..") > maxW) t = t.substring(0, t.length() - 1);
			return t + "..";
		}
	}
}
