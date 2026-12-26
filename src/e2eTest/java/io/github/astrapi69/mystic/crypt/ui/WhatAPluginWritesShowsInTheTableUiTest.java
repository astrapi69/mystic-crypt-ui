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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessContribution;

/**
 * What a plugin writes into the open vault shows in the entries table at once, as the application's
 * own edits do (point 6 of docs/decisions/plugin-vault-access-2026-10-31.md), and what the user
 * then does with the row reaches the vault.
 * <p>
 * The table holds a list of its own, filled when a node is selected. A plugin's change went into
 * the vault past it: a new entry was missing until another node was selected, and after a change
 * the row stood for an entry the vault no longer held, so an edit or a deletion of the row was
 * lost.
 * <p>
 * The plugin here is a contribution of the test, connected the way the application connects one.
 */
class WhatAPluginWritesShowsInTheTableUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String MARKER = "probe.entry";

	private static final String TITLE = "written by a plugin";

	private static final String TYPED_TITLE = "typed by the user";

	private ApplicationSteps application;

	private FrameFixture frame;

	private VaultAccess plugin;

	/** The threads a plugin may write from */
	enum Writer
	{
		/** A click in the plugin's window */
		ON_THE_EVENT_THREAD(change -> GuiActionRunner.execute(change::run)),

		/** A worker of the plugin */
		ON_ANOTHER_THREAD(Runnable::run);

		private final Consumer<Runnable> runner;

		Writer(final Consumer<Runnable> runner)
		{
			this.runner = runner;
		}
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Writer.class)
	@DisplayName("an entry a plugin adds shows in the table of the root's entries at once")
	void anAddedEntry_showsAtOnce(final Writer writer) throws Exception
	{
		signInWithAConnectedPlugin("plugin-adds-" + writer.name() + ".mcrdb");

		writer.runner.accept(() -> plugin.add(entryOfThePlugin()));
		robot.waitForIdle();

		assertEquals(List.of(TITLE), titlesInTheTable());
	}

	@Test
	@DisplayName("an entry a plugin adds to the root does not show among the entries of another selected node")
	void anAddedEntry_doesNotShowAmongTheEntriesOfAnotherNode() throws Exception
	{
		signInWithAConnectedPlugin("plugin-adds-elsewhere.mcrdb");
		application.addNodeToTreeRoot(frame, "Bank").selectTreeRowByName(frame, "Bank")
			.addEntry(frame, "Account", "someone", TestPasswords.throwaway());

		GuiActionRunner.execute(() -> plugin.add(entryOfThePlugin()));
		robot.waitForIdle();

		assertEquals(List.of("Account"), titlesInTheTable());
	}

	@Test
	@DisplayName("an entry a plugin removes leaves the table at once")
	void aRemovedEntry_leavesTheTableAtOnce() throws Exception
	{
		signInWithAConnectedPlugin("plugin-removes.mcrdb");
		addAnEntryAndShowIt();

		GuiActionRunner.execute(() -> plugin.remove(plugin.entries().get(0).getId()));
		robot.waitForIdle();

		assertEquals(List.of(), titlesInTheTable());
	}

	@Test
	@DisplayName("what the user types into the edit dialog of an entry a plugin changed before reaches the vault")
	void anEditAfterAPluginsChange_reachesTheVault() throws Exception
	{
		signInWithAConnectedPlugin("plugin-changes.mcrdb");
		addAnEntryAndShowIt();
		GuiActionRunner.execute(this::changeTheMarker);
		robot.waitForIdle();

		application.selectEntryRowByTitle(frame, TITLE).openTheEditDialog(frame)
			.typeTitle(TYPED_TITLE).ok();

		assertEquals(List.of(TYPED_TITLE), titlesInTheVault());
		assertEquals(Map.of(MARKER, "2"), VaultEntryProperties.valuesOf(plugin.entries().get(0)),
			"the edit keeps what the plugin wrote");
	}

	@Test
	@DisplayName("what the user types into the edit dialog reaches the vault when a plugin changes the entry while the dialog is open")
	void anEditDuringAPluginsChange_reachesTheVault() throws Exception
	{
		signInWithAConnectedPlugin("plugin-changes-meanwhile.mcrdb");
		addAnEntryAndShowIt();
		EditCryptEntrySteps editor = application.selectEntryRowByTitle(frame, TITLE)
			.openTheEditDialog(frame).typeTitle(TYPED_TITLE);

		GuiActionRunner.execute(this::changeTheMarker);
		robot.waitForIdle();
		editor.ok();

		assertEquals(List.of(TYPED_TITLE), titlesInTheVault());
	}

	@Test
	@DisplayName("an entry a plugin changed before leaves the vault when the user deletes its row")
	void aDeletionAfterAPluginsChange_reachesTheVault() throws Exception
	{
		signInWithAConnectedPlugin("plugin-changes-then-deleted.mcrdb");
		addAnEntryAndShowIt();
		GuiActionRunner.execute(this::changeTheMarker);
		robot.waitForIdle();

		application.selectEntryRowByTitle(frame, TITLE).deleteSelectedEntry(frame);

		assertEquals(List.of(), titlesInTheVault());
	}

	@Test
	@DisplayName("a write of a plugin's worker right before the vault is closed ends without an error")
	void aWriteRightBeforeTheVaultCloses_endsWithoutAnError() throws Exception
	{
		signInWithAConnectedPlugin("plugin-writes-then-closed.mcrdb");
		List<Throwable> uncaught = new CopyOnWriteArrayList<>();
		Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((thread, failure) -> uncaught.add(failure));
		try
		{
			GuiActionRunner.execute(() -> {
				Thread worker = new Thread(() -> plugin.add(entryOfThePlugin()));
				worker.start();
				worker.join();
				MysticCryptApplicationFrame.getInstance().closeOpenVault();
			});
			robot.waitForIdle();
		}
		finally
		{
			Thread.setDefaultUncaughtExceptionHandler(before);
		}

		assertEquals(List.of(), uncaught);
	}

	private void signInWithAConnectedPlugin(final String fileName) throws Exception
	{
		File databaseFile = new File(tempHome, fileName);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		frame = application.showMainFrame();
		assertTrue(GuiActionRunner.execute(() -> MysticCryptApplicationFrame.getInstance()
			.getPluginVaultConnections().connect("probe-plugin", new VaultAccessContribution()
			{
				@Override
				public String getEntryMarker()
				{
					return MARKER;
				}

				@Override
				public void connect(final VaultAccess access)
				{
					plugin = access;
				}
			})), "the application refused the test's plugin");
		assertEquals(List.of(), titlesInTheTable(), "this test starts with no entry at the root");
	}

	/** The plugin adds its entry, and the root's entries are loaded into the table */
	private void addAnEntryAndShowIt()
	{
		GuiActionRunner.execute(() -> plugin.add(entryOfThePlugin()));
		application.selectTreeRow(frame, 0);
		GuiActionRunner.execute(() -> frame.tree().target().clearSelection());
		assertEquals(List.of(TITLE), titlesInTheTable(), "this test needs the row in the table");
	}

	private static MysticCryptEntryModelBean entryOfThePlugin()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder()
			.title(TITLE.toCharArray()).build();
		VaultEntryProperties.replace(entry, Map.of(MARKER, "1"), Set.of());
		return entry;
	}

	private void changeTheMarker()
	{
		MysticCryptEntryModelBean entry = plugin.entries().get(0);
		VaultEntryProperties.replace(entry, Map.of(MARKER, "2"), Set.of());
		plugin.change(entry);
	}

	private List<String> titlesInTheVault()
	{
		return GuiActionRunner.execute(
			() -> plugin.entries().stream().map(entry -> new String(entry.getTitle())).toList());
	}

	private static List<String> titlesInTheTable()
	{
		return GuiActionRunner
			.execute(() -> MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTblTreeEntryTable().getGenericTableModel()
				.getData().stream().map(entry -> new String(entry.getTitle())).toList());
	}
}
