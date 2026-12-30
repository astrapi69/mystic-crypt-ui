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
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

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
 * reflective. The application opens a 9.0 vault through {@link #toModel}, read-only; no save writes
 * one yet.
 *
 * <p>
 * {@link #toDocument} is the MIGRATION path, for a legacy model that has no 9.0 identity yet: it
 * mints a new vault id and new group ids, takes each {@code lastMoveTime} from the creation time or
 * the clock of the run, and fills every required time that is missing from that clock. A 9.0 vault
 * is therefore never saved through {@code toModel} and then {@code toDocument}: that would give
 * every group a new id on each save and lose the ids, the move times, the tombstones and the
 * extensions of the document. It is saved through {@link VaultSidecar#toDocument}, which a vault
 * that stays open after its migration needs as well ({@link VaultSidecar#forMigration}).
 *
 * <p>
 * Today's model to the document ({@link #toDocument}) repairs what the application's own paths can
 * produce and counts it in the {@link MappingReport}, and refuses the rest with a
 * {@link VaultMappingException} (2.6, decision 21).
 *
 * <p>
 * The document to today's model ({@link #toModel}): what today's objects have no place for (the
 * vault id, the ids of groups, the move times, the tombstones, the allow-list, the extensions,
 * unknown members) comes beside the model, as {@link MappedModel#sidecar()}.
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
		ReportCollector report = new ReportCollector();
		return wipingOnFailure(context, attachments -> map(model, context, attachments,
			group -> context.idSource().get().toString(), report));
	}

	/**
	 * Maps the model of a vault that has a sidecar: every group already carries its id
	 * ({@link VaultSidecar#GROUP_ID_PROPERTY}).
	 *
	 * @param model
	 *            the application model
	 * @param context
	 *            the clock reading and the id source of this run
	 * @param followed
	 *            what the sidecar knows of this very model
	 * @param report
	 *            counts what is repaired
	 * @return the document with everything the sidecar holds
	 */
	static MappedDocument toDocument(final ApplicationModelBean model, final MappingContext context,
		final VaultDocument followed, final ReportCollector report)
	{
		return wipingOnFailure(context, attachments -> CarriedMembers.onto(followed, map(model,
			context, attachments,
			group -> group.element().getProperties().get(VaultSidecar.GROUP_ID_PROPERTY).toString(),
			report)));
	}

	/** The clock reading of a run, cut to milliseconds; a run without one is refused. */
	static Instant timeOf(final MappingContext context)
	{
		Instant migrationTime = MappingTimes.checked(context.migrationTime(),
			"the migrationTime of the context");
		if (migrationTime == null)
		{
			throw new VaultMappingException(
				"the migrationTime of the context is missing; the migration is refused");
		}
		return migrationTime;
	}

	private static MappedDocument wipingOnFailure(final MappingContext context,
		final Function<AttachmentCollector, MappedDocument> mapping)
	{
		AttachmentCollector attachments = new AttachmentCollector(
			() -> context.idSource().get().toString());
		try
		{
			return mapping.apply(attachments);
		}
		catch (RuntimeException e)
		{
			attachments.wipe();
			throw e;
		}
	}

	private static MappedDocument map(final ApplicationModelBean model,
		final MappingContext context, final AttachmentCollector attachments,
		final Function<LegacyTree.Group, String> groupIdOf, final ReportCollector report)
	{
		Instant migrationTime = timeOf(context);
		List<LegacyTree.Group> legacyGroups = legacyGroupsOf(model, report);
		Map<Long, String> groupIds = new HashMap<>();
		List<String> orderedGroupIds = new ArrayList<>();
		for (LegacyTree.Group group : legacyGroups)
		{
			String id = groupIdOf.apply(group);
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
		checkDataOfNodes(model, groupIds.keySet());
		for (int index = 0; index < legacyGroups.size(); index++)
		{
			LegacyTree.Group group = legacyGroups.get(index);
			String where = "the group " + (group.nodeId() == null ? "root" : group.nodeId());
			String parentId = group.parentNodeId() == null
				? null
				: groupIds.get(group.parentNodeId());
			groups.add(groupMapper.map(group, orderedGroupIds.get(index), parentId, where));
			addEntries(entries, entryMapper, entriesOf(group, model, report),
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

	private static void checkDataOfNodes(final ApplicationModelBean model,
		final Set<Long> groupNodes)
	{
		if (model.getDataOfNodes() == null)
		{
			return;
		}
		for (Long nodeId : model.getDataOfNodes().keySet())
		{
			if (!groupNodes.contains(nodeId))
			{
				throw new VaultMappingException("dataOfNodes holds entries under the node " + nodeId
					+ ", which names no group; the migration is refused");
			}
		}
	}

	private static List<MysticCryptEntryModelBean> entriesOf(final LegacyTree.Group group,
		final ApplicationModelBean model, final ReportCollector report)
	{
		List<MysticCryptEntryModelBean> entries = new ArrayList<>();
		contentOf(group).ifPresent(entries::addAll);
		dataOfNodesOf(group, model).ifPresent(moved -> {
			entries.addAll(moved);
			moved.forEach(entry -> report.dataOfNodesEntryMoved());
		});
		return entries;
	}

	/**
	 * Puts the entries an older build kept in {@code dataOfNodes} into their groups, behind the
	 * groups' own, and leaves none there: a group deleted later would otherwise leave entries under
	 * a node that is no group, and every save after that would be refused.
	 *
	 * @param groups
	 *            the groups of the model
	 * @param model
	 *            the model, which is left as it was if anything in it is refused
	 * @param report
	 *            counts the entries moved
	 */
	static void gatherEntries(final List<LegacyTree.Group> groups, final ApplicationModelBean model,
		final ReportCollector report)
	{
		if (model.getDataOfNodes() == null)
		{
			return;
		}
		checkDataOfNodes(model,
			groups.stream().map(LegacyTree.Group::nodeId).collect(Collectors.toSet()));
		for (LegacyTree.Group group : groups)
		{
			contentOf(group);
			dataOfNodesOf(group, model);
		}
		for (LegacyTree.Group group : groups)
		{
			dataOfNodesOf(group, model).ifPresent(older -> gather(group, older, report));
		}
		model.setDataOfNodes(null);
	}

	private static void gather(final LegacyTree.Group group,
		final List<MysticCryptEntryModelBean> older, final ReportCollector report)
	{
		List<MysticCryptEntryModelBean> own = contentOf(group).orElse(null);
		if (own == older)
		{
			return;
		}
		if (own == null)
		{
			group.element().setDefaultContent(older);
		}
		else
		{
			own.addAll(older);
		}
		older.forEach(entry -> report.dataOfNodesEntryMoved());
	}

	/** The entries of a group, if it has a list of them. */
	static Optional<List<MysticCryptEntryModelBean>> contentOf(final LegacyTree.Group group)
	{
		return checkedBeans(group.element().getDefaultContent(),
			"the group " + group.element().getName());
	}

	private static Optional<List<MysticCryptEntryModelBean>> dataOfNodesOf(
		final LegacyTree.Group group, final ApplicationModelBean model)
	{
		return model.getDataOfNodes() == null || group.nodeId() == null
			? Optional.empty()
			: checkedBeans(model.getDataOfNodes().get(group.nodeId()),
				"the group " + group.element().getName() + " in dataOfNodes");
	}

	@SuppressWarnings("unchecked")
	private static Optional<List<MysticCryptEntryModelBean>> checkedBeans(final Object content,
		final String where)
	{
		if (content == null)
		{
			return Optional.empty();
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
		}
		return Optional.of((List<MysticCryptEntryModelBean>)list);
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
	 * @return the model, and beside it what the model has no place for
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
		return new MappedModel(new ModelBuilder(document, blobs).build(signIn),
			VaultSidecar.of(document));
	}
}
