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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;

/**
 * The icon chooser of the entry editor offers only the icons the application ships and stores the
 * resource path in the entry's {@code icon} (#1010). This proves the rules behind it without a
 * display
 */
class EntryIconsTest
{

	private static final String FOLDER = "img/keepass/C48_Folder.png";

	@Test
	@DisplayName("the chooser offers the 69 shipped KeePass icons, each by its resource path")
	void theChooserOffersTheShippedSet()
	{
		List<String> choices = EntryIcons.choices();

		assertEquals(KeePassIcons.HIGHEST_INDEX + 1, choices.size());
		assertEquals(KeePassIcons.pathOf(0), choices.get(0));
		assertEquals(FOLDER, choices.get(48));
		choices.forEach(path -> assertNotNull(EntryIcons.iconOf(path), path));
	}

	@ParameterizedTest(name = "the path \"{0}\" names no shipped icon and gives no icon, no exception")
	@NullAndEmptySource
	@ValueSource(strings = { "img/nowhere.png", "../../etc/passwd", "img/keepass/",
			"C48_Folder.png", "img/keepass/C99_Missing.png" })
	void aPathThatIsNotShippedGivesNoIcon(final String path)
	{
		assertFalse(EntryIcons.isShipped(path));
		assertNull(EntryIcons.iconOf(path));
	}

	@Test
	@DisplayName("an entry shows the icon of its KeePass index before its own icon path")
	void theKeePassIndexComesFirst()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().keePassIconIndex(19)
			.icon(FOLDER).build();

		assertSame(KeePassIconImages.of(19), EntryIcons.iconOf(entry));
	}

	@Test
	@DisplayName("an entry without a KeePass index shows the icon of its own path")
	void theOwnPathShowsWhereThereIsNoIndex()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().icon(FOLDER).build();

		assertSame(KeePassIconImages.of(48), EntryIcons.iconOf(entry));
	}

	@Test
	@DisplayName("an entry whose path names no shipped icon, and no index, has no icon")
	void anUnknownPathShowsNothing()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder()
			.icon("img/nowhere.png").build();

		assertNull(EntryIcons.iconOf(entry));
		assertNull(EntryIcons.chosenPathOf(entry));
	}

	@Test
	@DisplayName("the chooser opens on the own path, else on the icon of the KeePass index, else on none")
	void theChooserOpensOnTheEffectiveIcon()
	{
		assertEquals(FOLDER,
			EntryIcons.chosenPathOf(MysticCryptEntryModelBean.builder().icon(FOLDER).build()));
		assertEquals(KeePassIcons.pathOf(19), EntryIcons
			.chosenPathOf(MysticCryptEntryModelBean.builder().keePassIconIndex(19).build()));
		assertNull(EntryIcons.chosenPathOf(MysticCryptEntryModelBean.builder().build()));
	}

	@Test
	@DisplayName("choosing an icon for an entry made by hand stores its path and the KeePass index of that icon, so a KeePass export carries it")
	void choosingStoresThePath()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();

		EntryIcons.choose(entry, FOLDER);

		assertEquals(FOLDER, entry.getIcon());
		assertEquals(48, entry.getKeePassIconIndex());
	}

	@Test
	@DisplayName("choosing for an imported entry moves its KeePass index along, so the table and the export agree")
	void choosingMovesAnExistingIndexAlong()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().keePassIconIndex(19)
			.build();

		EntryIcons.choose(entry, FOLDER);

		assertEquals(FOLDER, entry.getIcon());
		assertEquals(48, entry.getKeePassIconIndex());
	}

	@Test
	@DisplayName("choosing none removes the path and the KeePass index with it")
	void choosingNoneClearsBoth()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().keePassIconIndex(19)
			.icon(FOLDER).build();

		EntryIcons.choose(entry, null);

		assertNull(entry.getIcon());
		assertNull(entry.getKeePassIconIndex());
	}

	@Test
	@DisplayName("a path that is not shipped is refused and changes nothing")
	void aPathThatIsNotShippedIsRefused()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().icon(FOLDER).build();

		assertThrows(IllegalArgumentException.class,
			() -> EntryIcons.choose(entry, "img/nowhere.png"));
		assertEquals(FOLDER, entry.getIcon());
		assertTrue(EntryIcons.isShipped(entry.getIcon()));
	}
}
