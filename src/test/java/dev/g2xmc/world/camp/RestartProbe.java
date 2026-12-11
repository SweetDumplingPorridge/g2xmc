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
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/**
 * Decides, in a <b>separate JVM</b>, what the login reconciliation would do for one payer.
 *
 * <p>Why a separate process (PR #34 review, NOTE-1): a codec round-trip inside one test JVM
 * still shares every static — the profile cache, the ledger object the first pass built.
 * A real restart has none of that.
 *
 * <h2>The files are the real on-disk shapes, not bare codec payloads</h2>
 * The world file is what {@code SavedDataStorage} writes: a gzip NBT compound holding the
 * payload under {@code data} and the data version under {@code DataVersion}. The player
 * file is what Fabric's persistent attachment layer writes into the player save: the
 * payload under {@code fabric:attachments → g2xmc:profile}. Reading those wrappers here is
 * the point — a bare-payload probe would skip the layer a restart actually goes through
 * (PR #34 review, NOTE-1).
 *
 * <p>With {@code --charge} the probe applies the production debit
 * ({@link CampPurchases#charge}) and writes the player file back <em>in the same wrapper</em>,
 * so a third process reads what the second one saved.
 *
 * <h2>Usage</h2>
 * {@code RestartProbe <world.nbt> <player.nbt> <payerUuid> <campUuid> [--charge]}
 *
 * <p>Prints one line: {@code PROBE unpaid=<id:fee;...> balance=<n> settled=<n> authorized=<bool> charged=<n>}
 */
public final class RestartProbe {
	/** Key {@code SavedDataStorage} puts the encoded payload under. */
	private static final String SAVED_DATA_PAYLOAD = "data";
	/** Root key Fabric's persistent attachments are stored under. */
	private static final String ATTACHMENTS = "fabric:attachments";
	/** Attachment id of {@code Profiles.PROFILE}; a constant here so the probe stays headless. */
	private static final String PROFILE_ATTACHMENT = "g2xmc:profile";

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

		CampSavedData data = readWorld(worldFile);
		PlayerProfile profile = readProfile(profileFile);

		int charged = 0;
		if (charge) {
			for (CampSavedData.Receipt receipt : CampPurchases.unpaidReceipts(data, profile, payer)) {
				if (CampPurchases.charge(profile, receipt)) {
					charged++;
				}
			}
			writeProfile(profileFile, profile);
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

	private static CampSavedData readWorld(Path file) throws Exception {
		CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		Tag payload = root.get(SAVED_DATA_PAYLOAD);
		if (payload == null) {
			throw new IllegalStateException("world file has no '" + SAVED_DATA_PAYLOAD + "' payload");
		}
		// SavedDataStorage stamps the file; a probe that ignored it would not be reading the
		// real format. It is only reported, because a same-version save needs no fixup.
		System.err.println("world DataVersion=" + NbtUtils.getDataVersion(root, -1));
		return CampSavedData.TYPE.codec().parse(NbtOps.INSTANCE, payload)
				.resultOrPartial(error -> System.err.println("world decode: " + error))
				.orElseThrow();
	}

	private static PlayerProfile readProfile(Path file) throws Exception {
		CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		CompoundTag attachments = root.getCompound(ATTACHMENTS).orElse(null);
		if (attachments == null) {
			throw new IllegalStateException("player file has no '" + ATTACHMENTS + "' section");
		}
		Tag payload = attachments.get(PROFILE_ATTACHMENT);
		if (payload == null) {
			throw new IllegalStateException("player file has no '" + PROFILE_ATTACHMENT + "' attachment");
		}
		return PlayerProfile.CODEC.parse(NbtOps.INSTANCE, payload)
				.resultOrPartial(error -> System.err.println("profile decode: " + error))
				.orElseThrow();
	}

	private static void writeProfile(Path file, PlayerProfile profile) throws Exception {
		CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		CompoundTag attachments = root.getCompound(ATTACHMENTS).orElseGet(CompoundTag::new);
		attachments.put(PROFILE_ATTACHMENT,
				PlayerProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow());
		root.put(ATTACHMENTS, attachments);
		NbtIo.writeCompressed(root, file);
	}
}
