/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.vault.content;

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.uuid;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A 9.0 document in which every member of every object has a value, loaded the way the application
 * will load it: the model and the sidecar beside it. The groups are root (1), Banking (2) with
 * Cards (3) in it, and Mail (4); the entries are Bank (10) in Banking, Visa (11) in Cards and Post
 * (12) in Mail.
 */
final class SidecarVault
{

	/** The time every object of the document was last changed and moved. */
	static final Instant BEFORE = Instant.parse("2026-11-01T08:00:00.500Z");

	/** The time of a change, with nanoseconds so that the cut to milliseconds shows. */
	static final Instant CHANGE = Instant.parse("2026-12-29T10:00:00.123456789Z");

	/** What the cut of {@link #CHANGE} to milliseconds is. */
	static final Instant CHANGE_CUT = Instant.parse("2026-12-29T10:00:00.123Z");

	/** The time of the save after the change. */
	static final Instant SAVE = Instant.parse("2026-12-29T11:00:00Z");

	static final int BANKING = 2;

	static final int CARDS = 3;

	static final int MAIL = 4;

	static final int BANK = 10;

	static final int VISA = 11;

	static final int POST = 12;

	private static final byte[] NOTE = "hello".getBytes(StandardCharsets.UTF_8);

	private static final byte[] SCAN = "scan".getBytes(StandardCharsets.UTF_8);

	private final AtomicLong ids = new AtomicLong();

	final VaultDocument document;

	final Map<String, byte[]> blobs;

	final ApplicationModelBean model;

	final VaultSidecar sidecar;

	SidecarVault(final VaultDocument document, final Map<String, byte[]> blobs)
	{
		this.document = document;
		this.blobs = blobs;
		MasterPwFileModelBean signIn = new MasterPwFileModelBean();
		signIn.setWithMasterPw(true);
		MappedModel mapped = VaultContentMapper.toModel(document, blobs, signIn);
		model = mapped.model();
		sidecar = mapped.sidecar();
	}

	SidecarVault()
	{
		this(everyMemberFilled(), blobsOfEveryMemberFilled());
	}

	/** A context with the given clock; the ids of one vault count up over all its contexts. */
	MappingContext at(final Instant time)
	{
		return new MappingContext(time, () -> new UUID(9L, ids.incrementAndGet()));
	}

	/** Follows the change just made to the model, at {@link #CHANGE}. */
	void follow()
	{
		sidecar.follow(model, at(CHANGE));
	}

	/** Saves the model at {@link #SAVE}. */
	VaultDocument save()
	{
		return sidecar.toDocument(model, at(SAVE)).document();
	}

	GenericTreeElement<List<MysticCryptEntryModelBean>> element(final int group)
	{
		return LegacyModels.element(model, group);
	}

	List<MysticCryptEntryModelBean> entriesOf(final int group)
	{
		return element(group).getDefaultContent();
	}

	MysticCryptEntryModelBean bank()
	{
		return entriesOf(BANKING).getFirst();
	}

	/** Takes a group out of its parent, as a move or a deletion does. */
	void detach(final int group)
	{
		Long parentId = model.getRootTreeAsMap().get((long)group).getParentId();
		model.getRootTreeAsMap().get(parentId).getChildrenIds().remove((long)group);
	}

	/** Moves a group under another one. */
	void move(final int group, final int newParent)
	{
		detach(group);
		model.getRootTreeAsMap().get((long)group).setParentId((long)newParent);
		model.getRootTreeAsMap().get((long)newParent).getChildrenIds().add((long)group);
	}

	static VaultGroup group(final VaultDocument document, final int number)
	{
		return document.groups().stream().filter(group -> group.id().equals(uuid(number)))
			.findFirst().orElseThrow();
	}

	static VaultEntry entry(final VaultDocument document, final int number)
	{
		return document.entries().stream().filter(entry -> entry.id().equals(uuid(number)))
			.findFirst().orElseThrow();
	}

	private static JsonValue.JsonObject json(final String key)
	{
		return new JsonValue.JsonObject(Map.of(key, new JsonValue.JsonString("value of " + key)));
	}

	private static Map<String, JsonValue> unknown(final String key)
	{
		return Map.of("unknown", json(key));
	}

	private static VaultGroup filledGroup(final int number, final Integer parent, final String name)
	{
		return VaultGroup.builder().id(uuid(number)).parentId(parent == null ? null : uuid(parent))
			.name(name).iconIndex(number).lastModificationTime(BEFORE)
			.lastMoveTime(BEFORE.plusSeconds(number)).creationTime(BEFORE.minusSeconds(number))
			.lastAccessTime(BEFORE).expires(false).expiryTime(BEFORE).recycleBin(false)
			.keepassUuid(uuid(number + 500)).extensions(json("group " + number))
			.additionalMembers(unknown("group " + number)).build();
	}

	private static CustomField field(final String name, final String value, final boolean secret)
	{
		return CustomField.builder().name(name).value(value).protectedValue(secret)
			.additionalMembers(unknown("field " + value)).build();
	}

	private static AttachmentInfo file(final int number, final String name, final byte[] bytes,
		final long offset)
	{
		try
		{
			return AttachmentInfo.builder().id(uuid(number)).name(name).length(bytes.length)
				.offset(offset)
				.sha256(
					HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))
				.contentType("text/plain; n=" + number).extensions(json("attachment " + number))
				.additionalMembers(unknown("attachment " + number)).build();
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException("the JDK has no SHA-256", e);
		}
	}

	private static EntryContent filledContent(final String title, final Instant time,
		final List<CustomField> fields, final List<String> attachmentIds)
	{
		return EntryContent.builder().title(title.toCharArray())
			.userName((title + " user").toCharArray()).password((title + " secret").toCharArray())
			.url((title + " url").toCharArray()).notes((title + " notes").toCharArray())
			.iconIndex(66).expires(true).expiryTime(BEFORE.plusSeconds(90)).creationTime(BEFORE)
			.lastAccessTime(BEFORE).lastModificationTime(time).customFields(fields)
			.attachmentIds(attachmentIds).extensions(json(title)).additionalMembers(unknown(title))
			.build();
	}

	private static VaultEntry filledEntry(final int number, final int group,
		final EntryContent content, final EntryContent... history)
	{
		return VaultEntry.builder().id(uuid(number)).groupId(uuid(group))
			.lastMoveTime(BEFORE.plusSeconds(number)).content(content).history(List.of(history))
			.build();
	}

	private static VaultDocument everyMemberFilled()
	{
		// two versions of one millisecond, two fields of one name with different protection, and
		// the same file in a version and in the entry
		EntryContent oldest = filledContent("Bank, oldest", BEFORE.minusSeconds(2),
			List.of(field("PIN", "1", true)), List.of(uuid(20)));
		EntryContent older = filledContent("Bank, older", BEFORE.minusSeconds(2), List.of(),
			List.of());
		EntryContent bank = filledContent("Bank", BEFORE, List.of(field("PIN", "2", true),
			field("customer", "3", false), field("PIN", "4", false)), List.of(uuid(21), uuid(22)));
		return VaultDocument.builder().vaultId(uuid(100)).lastModificationTime(BEFORE)
			.groups(List.of(filledGroup(1, null, "root"), filledGroup(BANKING, 1, "Banking"),
				filledGroup(CARDS, BANKING, "Cards").toBuilder().leaf(true).build(),
				filledGroup(MAIL, 1, "Mail")))
			.entries(List.of(filledEntry(BANK, BANKING, bank, oldest, older),
				filledEntry(VISA, CARDS, filledContent("Visa", BEFORE, List.of(), List.of())),
				filledEntry(POST, MAIL,
					filledContent("Post", BEFORE, List.of(), List.of(uuid(23))))))
			.attachments(List.of(file(20, "note.txt", NOTE, 0), file(21, "note.txt", NOTE, 13),
				file(22, "scan.txt", SCAN, 26), file(23, "note.txt", NOTE, 38)))
			.tombstones(List.of(
				Tombstone.builder().objectType(Tombstone.ENTRY).objectId(uuid(50))
					.deletionTime(BEFORE).extensions(json("entry tombstone"))
					.additionalMembers(unknown("entry tombstone")).build(),
				Tombstone.builder().objectType(Tombstone.GROUP).objectId(uuid(51))
					.deletionTime(BEFORE).build()))
			.approvedPlugins(List.of(ApprovedPlugin.builder().pluginId("lethenon").version("1.4")
				.zipSha256("0".repeat(64)).build()))
			.extensions(json("vault")).additionalMembers(unknown("vault")).build();
	}

	private static Map<String, byte[]> blobsOfEveryMemberFilled()
	{
		Map<String, byte[]> blobs = new LinkedHashMap<>();
		blobs.put(uuid(20), NOTE.clone());
		blobs.put(uuid(21), NOTE.clone());
		blobs.put(uuid(22), SCAN.clone());
		blobs.put(uuid(23), NOTE.clone());
		return blobs;
	}
}
