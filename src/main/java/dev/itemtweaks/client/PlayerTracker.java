package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Modul Spieler-Inventar: findet den Spieler in der Nähe. Läuft ausschließlich auf dem Client-Thread
 * (Tick und HUD), es gibt keine Hintergrund-Threads und keinen geteilten Zustand mit dem Server.
 * Jeder Zugriff ist null-sicher.
 *
 * Deterministik: Kandidaten sind immer nach (Entfernung, Name, UUID) sortiert. Damit das Ziel nicht flackert,
 * wird das bisherige Ziel behalten, solange es höchstens "switchMargin" Blöcke weiter weg ist als der Beste.
 */
public final class PlayerTracker {
	public record Candidate(UUID uuid, String name, double distance, double angleDeg) {}

	private static final Comparator<Candidate> BY_DISTANCE = Comparator
			.comparingDouble(Candidate::distance)
			.thenComparing(c -> c.name().toLowerCase(Locale.ROOT))
			.thenComparing(c -> c.uuid().toString());

	private static final Comparator<Candidate> BY_NAME = Comparator
			.comparing((Candidate c) -> c.name().toLowerCase(Locale.ROOT))
			.thenComparing(c -> c.uuid().toString());

	private static List<Candidate> candidates = List.of();
	private static Candidate current;
	private static UUID lastAuto;
	private static UUID locked;   // per Umschalt-Taste fest gewähltes Ziel

	private PlayerTracker() {}

	public static Candidate current() { return current; }
	public static boolean isLocked() { return current != null && locked != null && locked.equals(current.uuid()); }

	/** Setzt alles zurück (Welt verlassen, Modul aus). */
	public static void clear() {
		candidates = List.of();
		current = null;
		lastAuto = null;
		locked = null;
	}

	/** Jeden Tick aufrufen. */
	public static void update(Minecraft mc) {
		Config cfg = Config.get();
		candidates = collect(mc, cfg, 1.0);
		if (candidates.isEmpty() && locked == null) { current = null; lastAuto = null; return; }

		// Gesperrtes Ziel: bleibt, solange es höchstens 25 % außerhalb des Radius ist (Hysterese)
		if (locked != null) {
			Candidate l = find(collect(mc, cfg, 1.25), locked);
			if (l != null) { current = l; return; }
			locked = null;
		}
		current = pick(candidates, cfg);
		lastAuto = current != null ? current.uuid() : null;
	}

	/** Wie update(), aber sofort und mit frischen Daten (direkt vor dem Tastendruck). */
	public static Candidate resolveNow(Minecraft mc) {
		update(mc);
		return current;
	}

	private static Candidate pick(List<Candidate> list, Config cfg) {
		if (list.isEmpty()) return null;
		boolean look = cfg.invseePriority == Config.InvseePriority.LOOKING_AT;
		Candidate best;
		if (look) {
			Candidate looked = null;
			for (Candidate c : list) {
				if (c.angleDeg() > cfg.invseeLookAngle) continue;
				if (looked == null || c.angleDeg() < looked.angleDeg() - 1e-9
						|| (Math.abs(c.angleDeg() - looked.angleDeg()) <= 1e-9 && BY_DISTANCE.compare(c, looked) < 0)) looked = c;
			}
			best = looked != null ? looked : list.get(0);   // sonst: nächster Spieler
		} else {
			best = list.get(0);
		}
		// Anti-Flackern: bisheriges Ziel behalten, wenn es fast genauso gut ist
		if (lastAuto != null && !lastAuto.equals(best.uuid())) {
			Candidate prev = find(list, lastAuto);
			if (prev != null && prev.distance() - best.distance() < cfg.invseeSwitchMargin
					&& (!look || prev.angleDeg() <= cfg.invseeLookAngle)) {
				return prev;
			}
		}
		return best;
	}

	/**
	 * Umschalt-Taste: wählt das nächste Ziel (alphabetisch, damit die Reihenfolge stabil bleibt) und sperrt es.
	 * @return das neue Ziel; null, wenn niemand da ist oder die Sperre aufgehoben wurde
	 */
	public static Candidate cycle(Minecraft mc) {
		update(mc);
		if (candidates.isEmpty()) { locked = null; return null; }
		List<Candidate> sorted = new ArrayList<>(candidates);
		sorted.sort(BY_NAME);
		int idx = -1;
		if (current != null) for (int i = 0; i < sorted.size(); i++) if (sorted.get(i).uuid().equals(current.uuid())) { idx = i; break; }
		Candidate next = sorted.get((idx + 1) % sorted.size());
		if (locked != null && sorted.size() == 1 && locked.equals(next.uuid())) {   // einziger Spieler: Taste = Sperre aufheben
			locked = null;
			current = next;
			return null;
		}
		locked = next.uuid();
		current = next;
		return next;
	}

	private static Candidate find(List<Candidate> list, UUID id) {
		for (Candidate c : list) if (c.uuid().equals(id)) return c;
		return null;
	}

	private static List<Candidate> collect(Minecraft mc, Config cfg, double factor) {
		LocalPlayer self = mc.player;
		ClientLevel level = mc.level;
		ClientPacketListener conn = mc.getConnection();
		if (self == null || level == null || conn == null) return List.of();

		double r = cfg.invseeRadius * factor;
		double r2 = r * r;
		Vec3 eye = self.getEyePosition();
		Vec3 look = self.getViewVector(1.0f);
		List<Candidate> out = new ArrayList<>();

		for (AbstractClientPlayer p : level.players()) {
			if (p == self || p.getUUID().equals(self.getUUID())) continue;     // eigener Spieler
			if (p.isRemoved()) continue;
			if (cfg.invseeIgnoreSpectators && p.isSpectator()) continue;
			if (cfg.invseeIgnoreInvisible && p.isInvisible()) continue;
			if (conn.getPlayerInfo(p.getUUID()) == null) continue;              // nur echte Spieler aus der Tab-Liste (keine NPCs)
			double d2 = self.distanceToSqr(p);
			if (d2 > r2) continue;

			Vec3 target = p.getEyePosition();
			if (cfg.invseeLineOfSight && !visible(level, self, eye, target)) continue;

			Vec3 dir = target.subtract(eye);
			double len = dir.length();
			double cos = len < 1.0e-4 ? 1.0 : Math.max(-1.0, Math.min(1.0, dir.dot(look) / len));
			out.add(new Candidate(p.getUUID(), p.getName().getString(), Math.sqrt(d2), Math.toDegrees(Math.acos(cos))));
		}
		out.sort(BY_DISTANCE);
		return out;
	}

	private static boolean visible(ClientLevel level, LocalPlayer self, Vec3 from, Vec3 to) {
		HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self));
		return hit.getType() == HitResult.Type.MISS;
	}
}
