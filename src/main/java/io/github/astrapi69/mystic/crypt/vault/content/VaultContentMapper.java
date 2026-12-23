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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.SignInType;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The one hand-written mapper between today's application objects and the 9.0 vault content
 * document (docs/decisions/vault-content-format-9.0-2026-11-10.md, section 3;
 * docs/vault-content-9.0.md, section 4): the only code that knows both sides. Nothing in it is
 * reflective, and nothing is wired into the saving or the loading of a vault yet.
 *
 * <p>
 * {@link #toDocument} is the MIGRATION path, for a legacy model that has no 9.0 identity yet: it
 * mints a new vault id and new group ids, takes each {@code lastMoveTime} from the creation time or
 * the clock of the run, and fills every required time that is missing from that clock. A 9.0 vault
 * is therefore never saved through {@code toModel} and then {@code toDocument}: that would give
 * every group a new id on each save and lose the ids, the move times, the tombstones and the
 * extensions of the document (the carry belongs to the wiring slice, #866).
 *
 * <p>
 * Today's model to the document ({@link #toDocument}) repairs what the application's own paths can
 * produce and counts it in the {@link MappingReport}, and refuses the rest with a
 * {@link VaultMappingException} (2.6, decision 21).
 *
 * <p>
 * The document to today's model ({@link #toModel}) loses what today's objects have no place for
 * (the vault id, the ids and move times of groups and entries, the tombstones, the allow-list, the
 * extensions, unknown members): {@link MappedModel#notCarried()} names it. This is a finding for
 * the slice that wires the mapper: the application model needs a place for it, or a save would drop
 * it.
 */
public final class VaultContentMapper
{

	private VaultContentMapper()
	{
	}

	/**
	 * Maps today's application model to the 9.0 document, the attachment bytes and a report.
	 *
	 * @param model
	 *            the application model
	 * @param context
	 *            the clock reading and the id source of this run
	 * @return the document, its blobs and what was repaired
	 * @throws VaultMappingException
	 *             if the model holds something the document cannot carry and the mapper does not
	 *             repair
	 */
	public static MappedDocument toDocument(final ApplicationModelBean model,
		final MappingContext context)
	{
		Instant migrationTime = MappingTimes.checked(context.migrationTime(),
			"the migrationTime of the context");
		if (migrationTime == null)
		{
			throw new VaultMappingException(
				"the migrationTime of the context is missing; the migration is refused");
		}
		AttachmentCollector attachments = new AttachmentCollector(
			() -> context.idSource().get().toString());
		try
		{
			return map(model, context, migrationTime, attachments);
		}
		catch (RuntimeException e)
		{
			attachments.wipe();
			throw e;
		}
	}

	private static MappedDocument map(final ApplicationModelBean model,
		final MappingContext context, final Instant migrationTime,
		final AttachmentCollector attachments)
	{
		ReportCollector report = new ReportCollector();
		List<LegacyTree.Group> legacyGroups = legacyGroupsOf(model, report);
		Map<Long, String> groupIds = new HashMap<>();
		List<String> orderedGroupIds = new ArrayList<>();
		for (LegacyTree.Group group : legacyGroups)
		{
			String id = context.idSource().get().toString();
			orderedGroupIds.add(id);
			if (group.nodeId() != null)
			{
				groupIds.put(group.nodeId(), id);
			}
		}
		GroupMapper groupMapper = new GroupMapper(migrationTime, report);
		EntryMapper entryMapper = new EntryMapper(migrationTime, context.idSource(), report,
			attachments);
		List<VaultGroup> groups = new ArrayList<>();
		List<VaultEntry> entries = new ArrayList<>();
		Map<Long, List<MysticCryptEntryModelBean>> movedEntries = dataOfNodesOf(model, groupIds);
		for (int index = 0; index < legacyGroups.size(); index++)
		{
			LegacyTree.Group group = legacyGroups.get(index);
			String where = "the group " + (group.nodeId() == null ? "root" : group.nodeId());
			String parentId = group.parentNodeId() == null
				? null
				: groupIds.get(group.parentNodeId());
			groups.add(groupMapper.map(group, orderedGroupIds.get(index), parentId, where));
			addEntries(entries, entryMapper, entriesOf(group, movedEntries, report),
				orderedGroupIds.get(index), where);
		}
		VaultDocument document = VaultDocument.builder()
			.vaultId(context.idSource().get().toString()).lastModificationTime(migrationTime)
			.groups(groups).entries(entries).attachments(attachments.attachments()).build();
		return new MappedDocument(document, attachments.blobs(), report.build());
	}

	private static List<LegacyTree.Group> legacyGroupsOf(final ApplicationModelBean model,
		final ReportCollector report)
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes = model
			.getRootTreeAsMap();
		if (nodes == null || nodes.isEmpty())
		{
			report.emptyTreeRepaired();
			GenericTreeElement<List<MysticCryptEntryModelBean>> root = GenericTreeElement
				.<List<MysticCryptEntryModelBean>> builder().name("root").build();
			return List.of(new LegacyTree.Group(null, null, root, false, false));
		}
		return LegacyTree.groupsOf(nodes);
	}

	private static Map<Long, List<MysticCryptEntryModelBean>> dataOfNodesOf(
		final ApplicationModelBean model, final Map<Long, String> groupIds)
	{
		Map<Long, List<MysticCryptEntryModelBean>> data = model.getDataOfNodes();
		if (data == null || data.isEmpty())
		{
			return Map.of();
		}
		for (Long nodeId : data.keySet())
		{
			if (!groupIds.containsKey(nodeId))
			{
				throw new VaultMappingException("dataOfNodes holds entries under the node " + nodeId
					+ ", which names no group; the migration is refused");
			}
		}
		return data;
	}

	private static List<MysticCryptEntryModelBean> entriesOf(final LegacyTree.Group group,
		final Map<Long, List<MysticCryptEntryModelBean>> movedEntries, final ReportCollector report)
	{
		List<MysticCryptEntryModelBean> entries = new ArrayList<>();
		String where = "the group " + group.element().getName();
		Object content = group.element().getDefaultContent();
		addBeans(entries, content, where);
		List<MysticCryptEntryModelBean> moved = group.nodeId() == null
			? null
			: movedEntries.get(group.nodeId());
		if (moved != null)
		{
			List<MysticCryptEntryModelBean> beans = new ArrayList<>();
			addBeans(beans, moved, where + " in dataOfNodes");
			for (MysticCryptEntryModelBean entry : beans)
			{
				entries.add(entry);
				report.dataOfNodesEntryMoved();
			}
		}
		return entries;
	}

	private static void addBeans(final List<MysticCryptEntryModelBean> target, final Object content,
		final String where)
	{
		if (content == null)
		{
			return;
		}
		if (!(content instanceof List<?> list))
		{
			throw new VaultMappingException(
				where + " holds a content that is no list of entries; the migration is refused");
		}
		for (Object element : list)
		{
			if (element != null && !(element instanceof MysticCryptEntryModelBean))
			{
				throw new VaultMappingException(where + " holds an element that is no entry ("
					+ element.getClass().getSimpleName() + "); the migration is refused");
			}
			target.add((MysticCryptEntryModelBean)element);
		}
	}

	private static void addEntries(final List<VaultEntry> target, final EntryMapper mapper,
		final List<MysticCryptEntryModelBean> beans, final String groupId, final String groupWhere)
	{
		for (int index = 0; index < beans.size(); index++)
		{
			MysticCryptEntryModelBean bean = beans.get(index);
			String where = "the entry " + index + " of " + groupWhere;
			if (bean == null)
			{
				throw new VaultMappingException(where + " is empty; the migration is refused");
			}
			target.add(mapper.map(bean, groupId, where));
		}
	}

	/**
	 * Maps a 9.0 document to today's application model. The sign-in data are the open call's, never
	 * the document's (decision 11): the model is given both flags and the key-file information from
	 * the credentials the vault was opened with.
	 *
	 * @param document
	 *            the document
	 * @param blobs
	 *            the bytes of each attachment by attachment id
	 * @param signIn
	 *            the sign-in data built from the open call; its variant must not be undefined,
	 *            since a model without one saves nothing and clears {@code dirty} (docs/
	 *            vault-content-9.0.md, 4.1a)
	 * @return the model and what it could not carry
	 * @throws VaultMappingException
	 *             if an attachment has no bytes
	 * @throws IllegalArgumentException
	 *             if the sign-in data are missing or of the undefined variant
	 */
	public static MappedModel toModel(final VaultDocument document, final Map<String, byte[]> blobs,
		final MasterPwFileModelBean signIn)
	{
		if (signIn == null || SignInType.toSignInType(signIn) == SignInType.UNDEFINED)
		{
			throw new IllegalArgumentException("the sign-in data of the open call are missing or "
				+ "of the undefined variant; a model built without them saves nothing");
		}
		ModelBuilder builder = new ModelBuilder(document, blobs);
		return new MappedModel(builder.build(signIn), builder.notCarried());
	}
}
