package dev.itemtweaks.client;

import net.fabricmc.loader.api.FabricLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Verwaltet ein Ordner-Ressourcenpaket: .minecraft/resourcepacks/ItemTweaks-Texturen
 * PNGs unter assets/minecraft/textures/... überschreiben Vanilla-Texturen,
 * sobald das Paket in den Ressourcenpaket-Optionen aktiviert ist.
 */
public final class TexturePack {
	private TexturePack() {}

	public static Path root() { return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("ItemTweaks-Texturen"); }
	public static Path texDir() { return root().resolve("assets").resolve("minecraft").resolve("textures"); }

	public static void ensure() {
		try {
			Files.createDirectories(texDir().resolve("item"));
			Files.createDirectories(texDir().resolve("block"));
			Path meta = root().resolve("pack.mcmeta");
			if (!Files.exists(meta)) {
				// Ressourcenpaket-Format 97.x = Minecraft 26.3
				Files.writeString(meta, "{\"pack\":{\"description\":\"Item Tweaks Texturen\",\"min_format\":[97,0],\"max_format\":[97,99]}}");
			}
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	/** Relative Pfade wie "item/diamond.png". */
	public static List<String> list() {
		List<String> out = new ArrayList<>();
		if (!Files.isDirectory(texDir())) return out;
		try (Stream<Path> s = Files.walk(texDir())) {
			s.filter(p -> p.toString().endsWith(".png")).forEach(p -> out.add(texDir().relativize(p).toString().replace('\\', '/')));
		} catch (IOException ignored) {}
		Collections.sort(out);
		return out;
	}

	public static String info(String rel) {
		try {
			BufferedImage img = ImageIO.read(texDir().resolve(rel).toFile());
			return img == null ? "?" : img.getWidth() + "x" + img.getHeight();
		} catch (Exception e) { return "?"; }
	}

	/** @return Fehlermeldung oder null bei Erfolg. */
	public static String importPng(String sourcePath, String target) {
		try {
			Path src = Path.of(sourcePath.trim().replace("\"", ""));
			if (!Files.isRegularFile(src) || !src.toString().toLowerCase().endsWith(".png")) return "Quelle ist keine PNG-Datei";
			String t = target.trim().toLowerCase();
			if (t.startsWith("textures/")) t = t.substring(9);
			if (t.endsWith(".png")) t = t.substring(0, t.length() - 4);
			if (!t.matches("[a-z0-9_./-]+") || t.contains("..") || !t.contains("/")) return "Ziel z.B. item/diamond oder block/stone";
			ensure();
			Path dst = texDir().resolve(t + ".png").normalize();
			if (!dst.startsWith(texDir())) return "Ungültiges Ziel";
			Files.createDirectories(dst.getParent());
			Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
			return null;
		} catch (Exception e) {
			return "Fehler: " + e.getMessage();
		}
	}

	public static void delete(String rel) {
		try { Files.deleteIfExists(texDir().resolve(rel)); } catch (IOException ignored) {}
	}
}
