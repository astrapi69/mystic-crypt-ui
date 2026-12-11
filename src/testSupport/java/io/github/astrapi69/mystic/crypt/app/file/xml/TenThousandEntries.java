/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import java.util.ArrayList;
import java.util.List;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The vault of 10,000 entries the unit test and the UI test of a large vault both use (#1112): 100
 * groups of 100 entries below the root, each entry with a title, a user name, a password, a URL and
 * notes, every field different from every other entry's. Only the notes of the last entry hold the
 * term the caller gives, so a search for it finds the last group and no other.
 */
public final class TenThousandEntries
{

	/** The number of groups below the root */
	public static final int GROUPS = 100;

	/** The number of entries in each group */
	public static final int ENTRIES_OF_A_GROUP = 100;

	/** The number of entries of the vault */
	public static final int ENTRIES = GROUPS * ENTRIES_OF_A_GROUP;

	private TenThousandEntries()
	{
	}

	/**
	 * The vault, its entries in the groups of {@code rootTreeAsMap}, where the application keeps
	 * them
	 *
	 * @param termOfTheLastEntry
	 *            what the notes of the last entry end with, and no other entry's
	 * @return the model; its passwords are made for this call
	 */
	public static ApplicationModelBean model(final String termOfTheLastEntry)
	{
		String secretOfThisRun = TestPasswords.throwaway();
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = BaseTreeNode
			.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(1L)
			.value(SampleVaults.group("root", List.of())).leaf(false).build();
		for (int group = 1; group <= GROUPS; group++)
		{
			List<MysticCryptEntryModelBean> entries = new ArrayList<>();
			for (int position = 1; position <= ENTRIES_OF_A_GROUP; position++)
			{
				int number = (group - 1) * ENTRIES_OF_A_GROUP + position;
				entries.add(anEntry(number, secretOfThisRun,
					number == ENTRIES ? termOfTheLastEntry : "nothing more"));
			}
			root.addChild(
				BaseTreeNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
					.id(group + 1L).value(SampleVaults.group(nameOfGroup(group), entries))
					.parent(root).leaf(false).build());
		}
		return ApplicationModelBean.builder().rootTreeAsMap(BaseTreeNodeTransformer.toKeyMap(root))
			.lastId(GROUPS + 1L).build();
	}

	/**
	 * The name of a group
	 *
	 * @param group
	 *            its number, from 1 to {@link #GROUPS}
	 * @return its name
	 */
	public static String nameOfGroup(final int group)
	{
		return "group-" + group;
	}

	/**
	 * The title of an entry
	 *
	 * @param number
	 *            its number, from 1 to {@link #ENTRIES}
	 * @return its title
	 */
	public static String titleOf(final int number)
	{
		return "entry " + number;
	}

	/**
	 * An entry with the five fields a person fills in, each different from every other entry's
	 */
	private static MysticCryptEntryModelBean anEntry(final int number, final String secretOfThisRun,
		final String endOfTheNotes)
	{
		return MysticCryptEntryModelBean.builder().title(titleOf(number).toCharArray())
			.userName(("user-" + number + "@example.org").toCharArray())
			.password((secretOfThisRun + "-" + number).toCharArray())
			.url(("https://host-" + number + ".example.org").toCharArray())
			.notes(("the notes of entry " + number + ", " + endOfTheNotes).toCharArray()).build();
	}
}
