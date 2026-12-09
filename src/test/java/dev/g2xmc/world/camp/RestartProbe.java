package dev.g2xmc.world.camp;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;

/**
 * Decides, in a <b>separate JVM</b>, what the login reconciliation would do for one payer.
 *
 * <p>Why a separate process (PR #34 review, NOTE-1): a codec round-trip inside one test JVM
 * still shares every static — the profile cache, the ledger object the first pass built.
 * A real restart has none of that. This probe therefore reads two files written by the
 * test, decodes them with the production codecs and takes the production decision
 * ({@link CampPurchases#unpaidReceipts}); with {@code --charge} it also applies the
 * production debit ({@link CampPurchases#charge}) and writes the profile back, so a second
 * probe can be run against what the first one saved.
 *
 * <p>It deliberately does not start a Minecraft server: the parts a restart can break here
 * are "what is on disk" and "what the decision reads", and those are server-free.
 *
 * <h2>Usage</h2>
 * {@code RestartProbe <world.nbt> <profile.nbt> <payerUuid> <campUuid> [--charge]}
 *
 * <p>Prints one line: {@code PROBE unpaid=<id:fee;...> balance=<n> settled=<n> authorized=<bool>}
 */
public final class RestartProbe {
	private RestartProbe() {
	}

	public static void main(String[] args) throws Exception {
		if (args.length < 4) {
			System.out.println("PROBE error=usage");
			return;
		}
		Path worldFile = Path.of(args[0]);
		Path profileFile = Path.of(args[1]);
		UUID payer = UUID.fromString(args[2]);
		UUID campId = UUID.fromString(args[3]);
		boolean charge = args.length > 4 && "--charge".equals(args[4]);

		CompoundTag worldTag = NbtIo.readCompressed(worldFile, NbtAccounter.unlimitedHeap());
		CompoundTag profileTag = NbtIo.readCompressed(profileFile, NbtAccounter.unlimitedHeap());

		CampSavedData data = CampSavedData.TYPE.codec().parse(NbtOps.INSTANCE, worldTag)
				.resultOrPartial(error -> System.err.println("world decode: " + error))
				.orElseThrow();
		PlayerProfile profile = PlayerProfile.CODEC.parse(NbtOps.INSTANCE, profileTag)
				.resultOrPartial(error -> System.err.println("profile decode: " + error))
				.orElseThrow();

		int charged = 0;
		if (charge) {
			for (CampSavedData.Receipt receipt : CampPurchases.unpaidReceipts(data, profile, payer)) {
				if (CampPurchases.charge(profile, receipt)) {
					charged++;
				}
			}
			CompoundTag updated = (CompoundTag) PlayerProfile.CODEC
					.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
			NbtIo.writeCompressed(updated, profileFile);
		}

		List<CampSavedData.Receipt> unpaid = CampPurchases.unpaidReceipts(data, profile, payer);
		StringBuilder ids = new StringBuilder();
		for (CampSavedData.Receipt receipt : unpaid) {
			ids.append(receipt.settlementId()).append(':').append(receipt.fee()).append(';');
		}
		boolean authorized = data.authorized(campId)
				.contains(FacilityAuthorization.Facility.WEAPON_VAULT);
		System.out.println("PROBE unpaid=" + ids
				+ " balance=" + Economy.get(profile, CampPurchases.CURRENCY)
				+ " settled=" + profile.settled.size()
				+ " authorized=" + authorized
				+ " charged=" + charged);
	}
}
