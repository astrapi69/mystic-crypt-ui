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

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * One comparison of today's model with what {@link VaultSidecar} knows. It gives every group and
 * entry of the model the identity and the modification time the document requires, and names what
 * was added, changed, moved and deleted since.
 */
final class ModelComparison
{

	/** An entry and the group it stands in. */
	private record Place(MysticCryptEntryModelBean entry, String groupId) {
	}

	private final VaultDocument known;

	private final VaultDocument deleted;

	private final Instant now;

	private final Supplier<UUID> idSource;

	private final ReportCollector report;

	/** Its repairs are counted when the model is mapped, not here. */
	private final GroupMapper groupMapper;

	private final Map<String, VaultGroup> knownGroups;

	private final Map<String, VaultEntry> knownEntries;

	private final Map<String, VaultGroup> deletedGroups;

	private final Map<String, VaultEntry> deletedEntries;

	/** Type and id of every object the vault has a tombstone for. */
	private final Set<List<String>> buried;

	/** Of the entries with one id the one that keeps it. */
	private final Map<String, Place> owners = new HashMap<>();

	private final Set<String> groupIds = new HashSet<>();

	private final Set<String> entryIds = new HashSet<>();

	private final Set<MysticCryptEntryModelBean> seen = Collections
		.newSetFromMap(new IdentityHashMap<>());

	private final List<VaultGroup> groups = new ArrayList<>();

	private final List<VaultEntry> entries = new ArrayList<>();

	/**
	 * Prepares a comparison.
	 *
	 * @param known
	 *            the vault as the sidecar knows it
	 * @param deleted
	 *            the outlines of what was deleted since the vault was opened
	 * @param now
	 *            the time of the change
	 * @param idSource
	 *            the source of new ids
	 * @param report
	 *            counts what is repaired
	 */
	ModelComparison(final VaultDocument known, final VaultDocument deleted, final Instant now,
		final Supplier<UUID> idSource, final ReportCollector report)
	{
		this.known = known;
		this.deleted = deleted;
		this.now = now;
		this.idSource = idSource;
		this.report = report;
		groupMapper = new GroupMapper(now, new ReportCollector());
		knownGroups = groupsById(known);
		knownEntries = entriesById(known);
		deletedGroups = groupsById(deleted);
		deletedEntries = entriesById(deleted);
		buried = known.tombstones().stream()
			.map(tombstone -> List.of(tombstone.objectType(), tombstone.objectId()))
			.collect(Collectors.toSet());
	}

	private static Map<String, VaultGroup> groupsById(final VaultDocument document)
	{
		return document.groups().stream()
			.collect(Collectors.toMap(VaultGroup::id, Function.identity()));
	}

	private static Map<String, VaultEntry> entriesById(final VaultDocument document)
	{
		return document.entries().stream()
			.collect(Collectors.toMap(VaultEntry::id, Function.identity()));
	}

	/**
	 * Compares the model.
	 *
	 * @param model
	 *            the model, which has at least one group
	 * @return what the sidecar knows from now on
	 */
	VaultDocument compare(final ApplicationModelBean model)
	{
		List<LegacyTree.Group> tree = LegacyTree.groupsOf(model.getRootTreeAsMap());
		VaultContentMapper.gatherEntries(tree, model, report);
		Map<Long, String> idsByNode = new HashMap<>();
		for (LegacyTree.Group group : tree)
		{
			String id = identified(group.element());
			idsByNode.put(group.nodeId(), id);
			VaultContentMapper.contentOf(group).ifPresent(beans -> findOwners(beans, id));
		}
		for (LegacyTree.Group group : tree)
		{
			String id = idsByNode.get(group.nodeId());
			groups.add(followed(group, id, idsByNode.get(group.parentNodeId())));
			VaultContentMapper.contentOf(group).ifPresent(beans -> addEntries(beans, id));
		}
		return known.toBuilder().groups(groups).entries(entries)
			.attachments(attachmentsWhere(id -> true)).tombstones(tombstones()).build();
	}

	/**
	 * What {@link #compare} found deleted, together with what was deleted before and did not come
	 * back.
	 *
	 * @return the outlines
	 */
	VaultDocument deleted()
	{
		List<VaultGroup> gone = Stream.concat(deleted.groups().stream(), known.groups().stream())
			.filter(group -> !groupIds.contains(group.id())).toList();
		List<VaultEntry> goneEntries = Stream
			.concat(deleted.entries().stream(), known.entries().stream())
			.filter(entry -> !entryIds.contains(entry.id())).toList();
		Set<String> attachmentIds = goneEntries.stream()
			.flatMap(entry -> Stream.concat(Stream.of(entry.content()), entry.history().stream()))
			.flatMap(content -> content.attachmentIds().stream()).collect(Collectors.toSet());
		return VaultDocument.builder().groups(gone).entries(goneEntries)
			.attachments(attachmentsWhere(attachmentIds::contains)).build();
	}

	/** The known attachments and those of deleted entries, each id once. */
	private List<AttachmentInfo> attachmentsWhere(final Predicate<String> isWanted)
	{
		Map<String, AttachmentInfo> attachments = new LinkedHashMap<>();
		Stream.concat(known.attachments().stream(), deleted.attachments().stream())
			.filter(attachment -> isWanted.test(attachment.id()))
			.forEach(attachment -> attachments.put(attachment.id(), attachment));
		return List.copyOf(attachments.values());
	}

	private String identified(final GenericTreeElement<List<MysticCryptEntryModelBean>> element)
	{
		Object own = element.getProperties().get(VaultSidecar.GROUP_ID_PROPERTY);
		if (own instanceof String text && isCanonicalUuid(text) && groupIds.add(text))
		{
			return text;
		}
		String id = idSource.get().toString();
		groupIds.add(id);
		element.getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, id);
		return id;
	}

	/** Another form would be written, but the reader of the document refuses it. */
	private static boolean isCanonicalUuid(final String text)
	{
		try
		{
			return UUID.fromString(text).toString().equals(text);
		}
		catch (IllegalArgumentException e)
		{
			return false;
		}
	}

	private VaultGroup followed(final LegacyTree.Group group, final String id,
		final String parentId)
	{
		VaultGroup live = groupMapper.map(group, id, parentId, "the group " + group.nodeId());
		VaultGroup before = knownGroups.getOrDefault(id, deletedGroups.get(id));
		if (before != null)
		{
			live = live.toBuilder().lastModificationTime(modificationOf(before, live))
				.extensions(before.extensions()).additionalMembers(before.additionalMembers())
				.build();
		}
		live = live.toBuilder().lastMoveTime(lastMoveOf(live)).build();
		group.element().getProperties().put(
			KeePassTreeConverter.KEEPASS_LAST_MODIFICATION_TIME_PROPERTY,
			live.lastModificationTime().toString());
		return live;
	}

	private Instant modificationOf(final VaultGroup before, final VaultGroup live)
	{
		boolean datedByTheEdit = !live.lastModificationTime().equals(before.lastModificationTime());
		return datedByTheEdit || choicesOf(before).equals(choicesOf(live))
			? live.lastModificationTime()
			: now;
	}

	/** The group reduced to what a user or an import chooses in it. */
	private static VaultGroup choicesOf(final VaultGroup group)
	{
		return group.toBuilder().parentId(null).lastModificationTime(null).lastMoveTime(null)
			.lastAccessTime(null).extensions(null).additionalMembers(null).build();
	}

	private Instant lastMoveOf(final VaultGroup live)
	{
		VaultGroup before = knownGroups.get(live.id());
		if (before != null)
		{
			return Objects.equals(before.parentId(), live.parentId()) ? before.lastMoveTime() : now;
		}
		return isBuried(Tombstone.GROUP, live.id()) ? now : live.lastMoveTime();
	}

	/**
	 * Whether the vault has a tombstone for the object. One that is back has moved at its return:
	 * its own times are older than the deletion, which a copy of the vault may still hold.
	 */
	private boolean isBuried(final String objectType, final String id)
	{
		return buried.contains(List.of(objectType, id));
	}

	private void findOwners(final List<MysticCryptEntryModelBean> beans, final String groupId)
	{
		beans.stream().filter(bean -> bean != null && bean.getId() != null)
			.forEach(bean -> owners.merge(bean.getId().toString(), new Place(bean, groupId),
				(first, next) -> isWhereItWas(next) && !isWhereItWas(first) ? next : first));
	}

	private boolean isWhereItWas(final Place place)
	{
		VaultEntry before = knownEntries.get(place.entry().getId().toString());
		return before != null && before.groupId().equals(place.groupId());
	}

	private void addEntries(final List<MysticCryptEntryModelBean> beans, final String groupId)
	{
		ListIterator<MysticCryptEntryModelBean> places = beans.listIterator();
		while (places.hasNext())
		{
			MysticCryptEntryModelBean bean = places.next();
			if (bean == null)
			{
				continue;
			}
			if (!seen.add(bean))
			{
				bean = copyOf(bean);
				places.set(bean);
			}
			identify(bean);
			date(bean);
			entries.add(followed(bean, groupId));
		}
	}

	/** An entry that stands in two places becomes two, as two ids need two objects. */
	private static MysticCryptEntryModelBean copyOf(final MysticCryptEntryModelBean bean)
	{
		MysticCryptEntryModelBean copy = bean.duplicate();
		copy.setHistory(bean.getHistory());
		return copy;
	}

	private void identify(final MysticCryptEntryModelBean bean)
	{
		if (bean.getId() != null)
		{
			String id = bean.getId().toString();
			if (owners.get(id).entry() == bean)
			{
				entryIds.add(id);
				return;
			}
			report.duplicateEntryIdRenewed();
		}
		bean.setId(idSource.get());
		entryIds.add(bean.getId().toString());
	}

	/** Gives the entry and its versions the modification time the document requires. */
	private void date(final MysticCryptEntryModelBean bean)
	{
		List<Instant> versions = new ArrayList<>();
		for (MysticCryptEntryModelBean version : versionsOf(bean))
		{
			date(version, List.of());
			versions.add(modificationOf(version));
		}
		date(bean, versions);
	}

	private void date(final MysticCryptEntryModelBean bean, final List<Instant> versions)
	{
		if (bean.getLastModificationTime() == null)
		{
			bean.setLastModificationTime(
				EntryMapper.requiredModificationOf(bean, versions, now, whereOf(bean))
					.atOffset(ZoneOffset.UTC));
		}
	}

	private VaultEntry followed(final MysticCryptEntryModelBean bean, final String groupId)
	{
		String id = bean.getId().toString();
		VaultEntry before = knownEntries.getOrDefault(id, deletedEntries.get(id));
		EntryContent content = before == null
			? EntryOutline.at(modificationOf(bean))
			: EntryOutline.dated(before.content(), modificationOf(bean));
		List<EntryContent> outlines = new ArrayList<>();
		if (before != null)
		{
			outlines.addAll(before.history());
			if (content != before.content())
			{
				// only an edit leaves the entry's own version behind; an import may bring another
				// one of the same time
				outlines.add(before.content());
			}
		}
		List<EntryContent> history = versionsOf(bean).stream()
			.map(version -> takeOutlineOf(modificationOf(version), outlines)).toList();
		return VaultEntry.builder().id(id).groupId(groupId)
			.lastMoveTime(lastMoveOf(bean, id, groupId)).content(content).history(history).build();
	}

	private Instant lastMoveOf(final MysticCryptEntryModelBean bean, final String id,
		final String groupId)
	{
		VaultEntry before = knownEntries.get(id);
		if (before != null)
		{
			return before.groupId().equals(groupId) ? before.lastMoveTime() : now;
		}
		if (isBuried(Tombstone.ENTRY, id))
		{
			return now;
		}
		Instant creation = MappingTimes.checked(bean.getCreationTime(),
			whereOf(bean) + " creationTime");
		return creation != null ? creation : now;
	}

	/** A version has no identity of its own; it is known again by its time. */
	private static EntryContent takeOutlineOf(final Instant time, final List<EntryContent> outlines)
	{
		Iterator<EntryContent> remaining = outlines.iterator();
		while (remaining.hasNext())
		{
			EntryContent outline = remaining.next();
			if (outline.lastModificationTime().equals(time))
			{
				remaining.remove();
				return outline;
			}
		}
		return EntryOutline.at(time);
	}

	private List<Tombstone> tombstones()
	{
		List<Tombstone> tombstones = new ArrayList<>();
		known.tombstones().stream().filter(tombstone -> !isAlive(tombstone))
			.forEach(tombstones::add);
		known.groups().stream().map(VaultGroup::id).filter(id -> !groupIds.contains(id))
			.map(id -> tombstoneOf(Tombstone.GROUP, id)).forEach(tombstones::add);
		known.entries().stream().map(VaultEntry::id).filter(id -> !entryIds.contains(id))
			.map(id -> tombstoneOf(Tombstone.ENTRY, id)).forEach(tombstones::add);
		return tombstones;
	}

	private boolean isAlive(final Tombstone tombstone)
	{
		return switch (tombstone.objectType())
		{
			case Tombstone.GROUP -> groupIds.contains(tombstone.objectId());
			case Tombstone.ENTRY -> entryIds.contains(tombstone.objectId());
			default -> false;
		};
	}

	private Tombstone tombstoneOf(final String objectType, final String id)
	{
		return Tombstone.builder().objectType(objectType).objectId(id).deletionTime(now).build();
	}

	private static List<MysticCryptEntryModelBean> versionsOf(final MysticCryptEntryModelBean bean)
	{
		return bean.getHistory() == null ? List.of() : bean.getHistory();
	}

	private static Instant modificationOf(final MysticCryptEntryModelBean bean)
	{
		return MappingTimes.checked(bean.getLastModificationTime(),
			whereOf(bean) + " lastModificationTime");
	}

	private static String whereOf(final MysticCryptEntryModelBean bean)
	{
		return "the entry " + bean.getId();
	}
}
