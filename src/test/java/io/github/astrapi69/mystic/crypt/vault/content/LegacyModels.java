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
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/** Today's application model, built the way the application builds it, for the mapper tests. */
final class LegacyModels
{

	/** The clock reading of a run, with nanoseconds so that the cut to milliseconds shows. */
	static final Instant MIGRATION = Instant.parse("2026-12-16T10:00:00.123456789Z");

	/** What the cut of {@link #MIGRATION} to milliseconds is. */
	static final Instant MIGRATION_CUT = Instant.parse("2026-12-16T10:00:00.123Z");

	private LegacyModels()
	{
	}

	/** A context with the fixed clock and ids that count up. */
	static MappingContext context()
	{
		AtomicLong counter = new AtomicLong();
		return new MappingContext(MIGRATION, () -> new UUID(7L, counter.incrementAndGet()));
	}

	/**
	 * A file of an entry with its name and bytes; the first constructor argument is the checksum.
	 */
	static FileContentInfo file(final String name, final byte[] bytes)
	{
		return FileContentInfo.builder().name(name).content(bytes).build();
	}

	/** The id of the entry with the number n. */
	static UUID entryId(final long number)
	{
		return new UUID(3L, number);
	}

	/** An entry with a title and an id; everything else is unset. */
	static MysticCryptEntryModelBean entry(final long number, final String title)
	{
		return MysticCryptEntryModelBean.builder().id(entryId(number)).title(title.toCharArray())
			.build();
	}

	/** A node of the tree, with its tree element and the entries of the group. */
	static TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node(final long id,
		final Long parentId, final String name, final boolean leaf, final List<Long> childIds,
		final List<MysticCryptEntryModelBean> entries)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name(name).leaf(leaf).build();
		element.setDefaultContent(new ArrayList<>(entries));
		return TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
			.id(id).parentId(parentId).childrenIds(new LinkedHashSet<>(childIds)).displayValue(name)
			.value(element).leaf(leaf).build();
	}

	/** A model holding the given nodes. */
	@SafeVarargs
	static ApplicationModelBean model(
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>... nodes)
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> map = new LinkedHashMap<>();
		for (TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node : nodes)
		{
			map.put(node.getId(), node);
		}
		return ApplicationModelBean.builder().rootTreeAsMap(map).build();
	}

	/** The tree the application makes for a new vault: root (1) and its child mykeys (2). */
	static ApplicationModelBean rootAndMykeys(final List<MysticCryptEntryModelBean> rootEntries,
		final List<MysticCryptEntryModelBean> mykeysEntries)
	{
		return model(node(1, null, "root", false, List.of(2L), rootEntries),
			node(2, 1L, "mykeys", true, List.of(), mykeysEntries));
	}

	/** The group of the document with the given name. */
	static VaultGroup group(final VaultDocument document, final String name)
	{
		return document.groups().stream().filter(candidate -> candidate.name().equals(name))
			.findFirst().orElseThrow();
	}

	/** The element of the tree element with the given node id. */
	static GenericTreeElement<List<MysticCryptEntryModelBean>> element(
		final ApplicationModelBean model, final long nodeId)
	{
		return model.getRootTreeAsMap().get(nodeId).getValue();
	}
}
