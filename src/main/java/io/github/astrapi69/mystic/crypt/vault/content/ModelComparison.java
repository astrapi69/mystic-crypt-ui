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
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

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

	private final VaultDocument known;

	private final Instant now;

	private final Supplier<UUID> idSource;

	private final ReportCollector report;

	/** Its repairs are counted when the model is mapped, not here. */
	private final GroupMapper groupMapper;

	private final Map<String, VaultGroup> knownGroups;

	private final Map<String, VaultEntry> knownEntries;

	private final Set<String> groupIds = new HashSet<>();

	private final Set<String> entryIds = new HashSet<>();

	private final Set<MysticCryptEntryModelBean> seen = Collections
		.newSetFromMap(new IdentityHashMap<>());

	private final List<VaultGroup> groups = new ArrayList<>();

	private final List<VaultEntry> entries = new ArrayList<>();

	ModelComparison(final VaultDocument known, final Instant now, final Supplier<UUID> idSource,
		final ReportCollector report)
	{
		this.known = known;
		this.now = now;
		this.idSource = idSource;
		this.report = report;
		groupMapper = new GroupMapper(now, new ReportCollector());
		knownGroups = known.groups().stream()
			.collect(Collectors.toMap(VaultGroup::id, Function.identity()));
		knownEntries = known.entries().stream()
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
		Map<Long, String> idsByNode = new HashMap<>();
		for (LegacyTree.Group group : tree)
		{
			idsByNode.put(group.nodeId(), identified(group.element()));
		}
		for (LegacyTree.Group group : tree)
		{
			String id = idsByNode.get(group.nodeId());
			groups.add(followed(group, id, idsByNode.get(group.parentNodeId())));
			VaultContentMapper.entryListsOf(group, model).forEach(beans -> addEntries(beans, id));
		}
		return known.toBuilder().groups(groups).entries(entries).tombstones(tombstones()).build();
	}

	private String identified(final GenericTreeElement<List<MysticCryptEntryModelBean>> element)
	{
		Object own = element.getProperties().get(VaultSidecar.GROUP_ID_PROPERTY);
		if (own != null && groupIds.add(own.toString()))
		{
			return own.toString();
		}
		String id = idSource.get().toString();
		groupIds.add(id);
		element.getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, id);
		return id;
	}

	private VaultGroup followed(final LegacyTree.Group group, final String id,
		final String parentId)
	{
		VaultGroup live = groupMapper.map(group, id, parentId, "the group " + group.nodeId());
		VaultGroup before = knownGroups.get(id);
		if (before != null)
		{
			live = live.toBuilder().lastModificationTime(modificationOf(before, live))
				.lastMoveTime(parentIsTheSame(before, live) ? before.lastMoveTime() : now)
				.extensions(before.extensions()).additionalMembers(before.additionalMembers())
				.build();
		}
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

	private static boolean parentIsTheSame(final VaultGroup before, final VaultGroup live)
	{
		return Objects.equals(before.parentId(), live.parentId());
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
		if (bean.getId() != null && entryIds.add(bean.getId().toString()))
		{
			return;
		}
		if (bean.getId() != null)
		{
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
		VaultEntry before = knownEntries.get(id);
		EntryContent content = before == null
			? EntryOutline.at(modificationOf(bean))
			: before.content().toBuilder().lastModificationTime(modificationOf(bean)).build();
		List<EntryContent> outlines = new ArrayList<>();
		if (before != null)
		{
			outlines.addAll(before.history());
			outlines.add(before.content());
		}
		List<EntryContent> history = versionsOf(bean).stream()
			.map(version -> takeOutlineOf(modificationOf(version), outlines)).toList();
		return VaultEntry.builder().id(id).groupId(groupId)
			.lastMoveTime(lastMoveOf(bean, before, groupId)).content(content).history(history)
			.build();
	}

	private Instant lastMoveOf(final MysticCryptEntryModelBean bean, final VaultEntry before,
		final String groupId)
	{
		if (before != null)
		{
			return before.groupId().equals(groupId) ? before.lastMoveTime() : now;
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
