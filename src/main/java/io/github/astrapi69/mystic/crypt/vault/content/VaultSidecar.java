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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * What a 9.0 document holds and today's application objects have no place for, kept beside the
 * model while the vault is open (#866, decided by the maintainer on 2026-12-29): the vault id, the
 * ids of the groups, the move times, the tombstones, the approved plugins, every {@code extensions}
 * object and unknown member, and the ids and content types of the attachments. Objects are found
 * again by their UUID: an entry carries its own, a group the property {@link #GROUP_ID_PROPERTY}.
 *
 * <p>
 * It is the last loaded or written document without the contents of its entries, so that no secret
 * is held twice; it goes with the vault when the vault is closed. No edit path knows it:
 * {@link #follow} compares the model with it wherever the vault is marked as changed, which dates a
 * deletion, a move and a rename at the click, and {@link #toDocument} compares once more, which
 * catches a path that marked nothing. What was deleted is remembered until the vault is closed, so
 * that an entry that comes back, by an import or a plugin, has its extensions and the ids of its
 * attachments again.
 *
 * <p>
 * Not wired into the opening or the saving of a vault yet: a 9.0 vault opens read-only, so nothing
 * of it is written back.
 */
public final class VaultSidecar
{

	/**
	 * The property of a group's tree element that holds its UUID as text. "Duplicate node" leaves
	 * it behind, since the copy is another group.
	 */
	public static final String GROUP_ID_PROPERTY = "vault.groupId";

	private VaultDocument known;

	/** The outlines of what was deleted since the vault was opened and has not come back. */
	private VaultDocument deleted = VaultDocument.builder().build();

	private VaultSidecar(final VaultDocument known)
	{
		this.known = known;
	}

	/**
	 * The sidecar of a document that was read or written.
	 *
	 * @param document
	 *            the document, which stays as it is
	 * @return the sidecar
	 */
	static VaultSidecar of(final VaultDocument document)
	{
		return new VaultSidecar(EntryOutline.of(document));
	}

	/**
	 * The sidecar of a vault that has no 9.0 document yet, made right before its first save: a new
	 * vault id and nothing known, so that every group and entry of the model counts as new.
	 *
	 * @param context
	 *            the clock reading and the id source of this run
	 * @return the sidecar
	 */
	public static VaultSidecar forMigration(final MappingContext context)
	{
		return new VaultSidecar(VaultDocument.builder().vaultId(context.idSource().get().toString())
			.lastModificationTime(timeOf(context)).build());
	}

	/**
	 * Takes over what has changed in the model since the last call: a group or an entry that is
	 * gone gets a tombstone, one with another parent a new move time, a group with another name,
	 * icon or "Is leaf" choice a new modification time. An object without an id gets one, and an
	 * object without a modification time the one the document requires, both kept in the model, so
	 * that the next save writes the same. Another order among siblings is no move.
	 *
	 * @param model
	 *            the application model; one without a tree, as after closing a vault, changes
	 *            nothing
	 * @param context
	 *            the time of the change and the id source
	 */
	public void follow(final ApplicationModelBean model, final MappingContext context)
	{
		if (hasGroups(model))
		{
			ModelComparison comparison = new ModelComparison(known, deleted, timeOf(context),
				context.idSource(), new ReportCollector());
			known = comparison.compare(model);
			deleted = comparison.deleted();
		}
	}

	/**
	 * Maps the model to the document of the next save, with everything this sidecar holds.
	 *
	 * @param model
	 *            the application model
	 * @param context
	 *            the time of the save, used for what {@link #follow} has not seen yet, and the id
	 *            source
	 * @return the document, its blobs and what was repaired
	 * @throws VaultMappingException
	 *             if the model holds something the document cannot carry, or no group at all while
	 *             the vault had some
	 */
	public MappedDocument toDocument(final ApplicationModelBean model, final MappingContext context)
	{
		ReportCollector report = new ReportCollector();
		if (!hasGroups(model))
		{
			giveRootTo(model, report);
		}
		ModelComparison comparison = new ModelComparison(known, deleted, timeOf(context),
			context.idSource(), report);
		MappedDocument mapped = VaultContentMapper.toDocument(model, context,
			comparison.compare(model), report);
		known = EntryOutline.of(mapped.document());
		deleted = comparison.deleted();
		return mapped;
	}

	/** What this sidecar knows: the document without the contents of its entries. */
	VaultDocument known()
	{
		return known;
	}

	private void giveRootTo(final ApplicationModelBean model, final ReportCollector report)
	{
		if (!known.groups().isEmpty())
		{
			throw new VaultMappingException("the model holds no group, but the vault has "
				+ known.groups().size() + "; an empty vault is not written over it");
		}
		GenericTreeElement<List<MysticCryptEntryModelBean>> root = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name("root").build();
		root.setDefaultContent(new ArrayList<>());
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> tree = new LinkedHashMap<>();
		tree.put(1L,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(1L)
				.childrenIds(new LinkedHashSet<>()).displayValue("root").value(root).build());
		model.setRootTreeAsMap(tree);
		model.setLastId(1L);
		report.emptyTreeRepaired();
	}

	private static boolean hasGroups(final ApplicationModelBean model)
	{
		return model.getRootTreeAsMap() != null && !model.getRootTreeAsMap().isEmpty();
	}

	private static Instant timeOf(final MappingContext context)
	{
		return VaultContentMapper.timeOf(context);
	}
}
