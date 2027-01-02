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
package io.github.astrapi69.mystic.crypt.lock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.swing.menu.enumeration.BaseMenuId;

/**
 * The decision that used to be a blacklist, now where it can be read and mutated: what may be
 * offered while no vault is open (#232)
 */
class PublicAccessTest
{

	@ParameterizedTest(name = "signedIn={0}, declaredPublic={1} -> offered={2}")
	@CsvSource({ "true,  true,  true", "true,  false, true", "false, true,  true",
			"false, false, false" })
	@DisplayName("without a vault, only what declares itself public is offered")
	void theTruthTable(final boolean signedIn, final boolean declaredPublic, final boolean expected)
	{
		assertEquals(expected, PublicAccess.isOffered(signedIn, declaredPublic));
	}

	@Test
	@DisplayName("showing the database view is private, opening a database file is the public way in")
	void showingTheViewIsNotPublicButOpeningAFileIs()
	{
		assertFalse(PublicAccess.isPublicMenuId(MenuId.OPEN_DATABASE.propertiesKey()),
			"the action behind that label re-shows a vault that is already open, so it has nothing "
				+ "to do without one. It used to throw here and now returns instead (#285), which "
				+ "makes it harmless rather than worth offering");
		assertTrue(PublicAccess.isPublicMenuId(MenuId.OPEN_DATABASE_FILE.propertiesKey()),
			"and this is the way back IN that #266 asked for: without it, cancelling the sign-in "
				+ "left Exit and a restart as the only moves");
		assertFalse(PublicAccess.isPublicMenuId(MenuId.CLOSE_DATABASE.propertiesKey()),
			"with nothing open there is nothing to close (#281)");
	}

	@Test
	@DisplayName("what needs a vault is not public, and that is the whole list of what was wrong")
	void theEntriesThatUsedToSlipThroughAreNotPublic()
	{
		assertFalse(PublicAccess.isPublicMenuId(MenuId.IMPORT_KEEPASS.propertiesKey()),
			"importing into a vault that is not open answers a click with 'Import failed'");
		assertFalse(PublicAccess.isPublicMenuId(MenuId.EXPORT_KEEPASS.propertiesKey()),
			"exporting a vault that is not open answers a click with 'Export failed'");
		assertFalse(PublicAccess.isPublicMenuId(MenuId.LOCK_WORKSPACE.propertiesKey()),
			"locking nothing does nothing, silently");
		assertFalse(PublicAccess.isPublicMenuId(MenuId.SAVE_APPLICATION_FILE.propertiesKey()));
		assertFalse(PublicAccess.isPublicMenuId(MenuId.SEARCH.propertiesKey()));
		assertFalse(PublicAccess.isPublicMenuId(MenuId.SECRET_KEY.propertiesKey()));
	}

	@ParameterizedTest(name = "{0}, aVaultIsOpen={1}, declaredPublic={2} -> {3}")
	@CsvSource({
			// the lock entry: the way back to the unlock prompt while a vault is locked (#889),
			// whatever the lists say, and nothing to do without a vault
			"global.menu.file.lock.workspace,  true,  false, true",
			"global.menu.file.lock.workspace,  false, false, false",
			"global.menu.file.lock.workspace,  false, true,  false",
			// the new database button: refused while a vault is locked, the way to a first one
			// with nothing open (#270)
			"global.toolbar.menu.file.new.database, true,  true,  false",
			"global.toolbar.menu.file.new.database, false, false, true",
			// the File menu item asks the same question as the button (the menu used to have none)
			"global.menu.file.new.database,     true,  true,  false",
			"global.menu.file.new.database,     false, false, true",
			// every other entry follows its declaration, locked or not
			"global.menu.file.save,             true,  false, false",
			"global.menu.file.exit,             true,  true,  true",
			"global.menu.file.exit,             false, true,  true" })
	@DisplayName("without a sign-in, the state-dependent entries ask the state and the rest their declaration")
	void stateDependentEntriesAskTheState(final String name, final boolean aVaultIsOpen,
		final boolean declaredPublic, final boolean expected)
	{
		assertEquals(expected,
			PublicAccess.isOfferedWithoutSignIn(name, aVaultIsOpen, declaredPublic));
	}

	@Test
	@DisplayName("the state-dependent entries are the lock entry and the new database button and menu item, on no list")
	void theStateDependentEntriesAreKnownAndOnNoList()
	{
		assertEquals(
			Set.of(MenuId.LOCK_WORKSPACE.propertiesKey(),
				MenuId.NEW_DATABASE_TOOL_BAR.propertiesKey(), MenuId.NEW_DATABASE.propertiesKey()),
			PublicAccess.stateDependentIds());
		PublicAccess.stateDependentIds().forEach(name -> {
			assertFalse(PublicAccess.isPublicMenuId(name), name + " is on the public menu list");
			assertFalse(PublicAccess.isPublicToolbarId(name),
				name + " is on the public toolbar list");
		});
		assertFalse(PublicAccess.isOfferedWithoutSignIn(null, true, false),
			"an entry without a name is not state-dependent and not public");
	}

	@Test
	@DisplayName("an entry nobody listed is private, which is the point of a whitelist")
	void anUnknownEntryIsPrivate()
	{
		assertFalse(PublicAccess.isPublicMenuId("global.menu.something.added.tomorrow"));
		assertFalse(PublicAccess.isPublicMenuId(null), "and so is one without a name at all");
	}

	@ParameterizedTest(name = "{0} is public")
	@EnumSource(FlatLafTheme.class)
	@DisplayName("every FlatLaf theme is public, by the name its own item carries")
	void everyFlatLafThemeIsPublic(final FlatLafTheme theme)
	{
		assertTrue(PublicAccess.isPublicMenuId(theme.menuItemName()),
			"the list derives these names from FlatLafTheme, so a new theme is public without "
				+ "anyone having to remember this list");
	}

	@Test
	@DisplayName("the containers are public, or nothing below them can be reached")
	void theContainersArePublic()
	{
		Arrays
			.asList(BaseMenuId.FILE.propertiesKey(), BaseMenuId.HELP.propertiesKey(),
				MenuId.VIEW.propertiesKey(), MenuId.PLUGINS.propertiesKey())
			.forEach(container -> assertTrue(PublicAccess.isPublicMenuId(container), container));
	}

	@Test
	@DisplayName("the Window items of the View menu are public: the window is no vault")
	void theWindowItemsArePublic()
	{
		Arrays
			.asList(MenuId.VIEW_WINDOW, MenuId.VIEW_WINDOW_MAXIMIZE, MenuId.VIEW_WINDOW_MINIMIZE,
				MenuId.VIEW_WINDOW_RESTORE, MenuId.VIEW_WINDOW_MOVE_TO_SCREEN)
			.forEach(id -> assertTrue(PublicAccess.isPublicMenuId(id.propertiesKey()), id.name()));
	}

	@Test
	@DisplayName("the View menu id is the name the menu actually carries")
	void theViewMenuIdMatchesTheMenuItIsBuiltWith()
	{
		assertEquals("global.menu.view", MenuId.VIEW.propertiesKey(),
			"a different string would build a View menu the whitelist does not know, and the "
				+ "menu would go private without anyone noticing");
	}
}
