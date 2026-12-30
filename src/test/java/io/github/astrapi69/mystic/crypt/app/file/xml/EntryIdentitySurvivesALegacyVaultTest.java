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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.security.Security;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.vault.EntryIdentitySupport;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The round trip {@code quality-checks.md} requires for #272, against a vault file that really was
 * written without identifiers.
 * <p>
 * The fixture is not a hand-built xml string: the file is produced by the application's own writer
 * from entries that carry no id, which is byte for byte what a version before identifiers wrote -
 * the field simply was never set, and XStream writes nothing for it. A synthetic fixture is what
 * {@code lessons-learned.md} records as having hidden the 2026-08-25 migration bug through a green
 * unit suite.
 * <p>
 * What is proven here is the decision taken in the issue, including the part that is a limitation:
 * loading assigns identifiers but writes nothing, so the identifiers are stable only from the first
 * real save onwards. A test that asserted stability before that save would be asserting something
 * the application does not do.
 */
class EntryIdentitySurvivesALegacyVaultTest
{

	private static final char[] MASTER_PASSWORD = TestPasswords.throwawayChars();

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@Test
	@DisplayName("a vault written before identifiers gets them on load, and keeps them from the "
		+ "first save on")
	void identifiersAreAssignedOnLoadAndSurviveEveryLaterOpen(@TempDir File tempDir)
		throws Exception
	{
		File vaultFile = writeLegacyVault(tempDir, "before-identifiers.mcrdb");

		ApplicationModelBean asWritten = read(vaultFile);
		for (MysticCryptEntryModelBean entry : entriesOf(asWritten))
		{
			assertNull(entry.getId(), "the fixture has to BE a vault without identifiers - if the "
				+ "writer put one in, this test proves nothing about the legacy path");
		}

		ApplicationModelBean firstOpen = read(vaultFile);
		EntryIdentitySupport.migrateOnLoad(firstOpen);
		List<UUID> beforeTheSave = identifiersOf(firstOpen);
		assertEquals(3, beforeTheSave.size());
		beforeTheSave.forEach(id -> assertNotNull(id,
			"every entry of the old file gets an identifier, not only the ones created later"));

		ApplicationModelBean openedAgainWithoutSaving = read(vaultFile);
		EntryIdentitySupport.migrateOnLoad(openedAgainWithoutSaving);
		assertNotEquals(beforeTheSave, identifiersOf(openedAgainWithoutSaving),
			"before the first save the identifiers are fresh on every open. That is the known "
				+ "limitation of assigning without writing, and it is asserted so that a later "
				+ "change which makes them stable earlier cannot pass unnoticed");

		save(firstOpen);

		ApplicationModelBean firstReopen = read(vaultFile);
		assertEquals(beforeTheSave, identifiersOf(firstReopen),
			"the identifiers the save wrote are the ones that come back");
		ApplicationModelBean secondReopen = read(vaultFile);
		assertEquals(beforeTheSave, identifiersOf(secondReopen),
			"and they are the same on every further open - an identifier regenerated per session "
				+ "is not an identifier");
	}

	@Test
	@DisplayName("identifiers given on open wait for a save, the save ends the wait, and an open that gives none does not wait (#1118)")
	void identifiersGivenOnOpen_waitForASave(@TempDir File tempDir) throws Exception
	{
		File vaultFile = writeLegacyVault(tempDir, "waiting-for-a-save.mcrdb");

		ApplicationModelBean opened = read(vaultFile);
		EntryIdentitySupport.migrateOnLoad(opened);
		assertTrue(opened.isIdentifiersAwaitASave(),
			"the open gave identifiers that a later open would not see, and nothing says so");
		assertFalse(opened.isDirty(), "opening a vault is still no change the user made (#272)");

		opened.getMasterPwFileModelBean().setMasterPw(MASTER_PASSWORD.clone());
		ApplicationXmlFileStoreWorker.storeApplicationFile(opened);
		assertFalse(opened.isIdentifiersAwaitASave(), "the save wrote the identifiers");

		ApplicationModelBean openedAfterTheSave = read(vaultFile);
		EntryIdentitySupport.migrateOnLoad(openedAfterTheSave);
		assertFalse(openedAfterTheSave.isIdentifiersAwaitASave(),
			"every entry had its identifier in the file, so there is nothing to wait for");
	}

	@Test
	@DisplayName("an identifier that came in with a KeePass import is never replaced")
	void anExistingIdentifierIsKeptThroughTheRoundTrip(@TempDir File tempDir) throws Exception
	{
		UUID imported = UUID.randomUUID();
		File vaultFile = writeVault(tempDir, "mixed.mcrdb",
			List.of(
				MysticCryptEntryModelBean.builder().id(imported)
					.title("imported from KeePass".toCharArray()).build(),
				MysticCryptEntryModelBean.builder().title("written here, long ago".toCharArray())
					.build()));

		ApplicationModelBean opened = read(vaultFile);
		assertEquals(imported, identifiersOf(opened).get(0),
			"the imported identifier has to survive being written and read back at all");

		EntryIdentitySupport.migrateOnLoad(opened);
		assertEquals(imported, identifiersOf(opened).get(0),
			"an identifier once assigned never changes and is never reused");
		assertNotNull(identifiersOf(opened).get(1));

		save(opened);
		assertEquals(imported, identifiersOf(read(vaultFile)).get(0));
	}

	@Test
	@DisplayName("loading an old vault does not mark it as having unsaved changes")
	void loadingAssignsIdentifiersWithoutMakingTheVaultDirty(@TempDir File tempDir) throws Exception
	{
		File vaultFile = writeLegacyVault(tempDir, "not-dirtied-by-opening.mcrdb");

		ApplicationModelBean opened = read(vaultFile);
		opened.setDirty(false);
		EntryIdentitySupport.migrateOnLoad(opened);

		assertFalse(opened.isDirty(),
			"opening a file is not a change the user made. Marking it dirty here puts an "
				+ "unsaved-changes question in front of somebody who only looked at their vault, "
				+ "which is what #304 decided against for the lock and what the decision on #272 "
				+ "decided against here");
	}

	@Test
	@DisplayName("the nodes an old \"Duplicate node\" left with one element are still one in the file, two on open, and two in the file after the save")
	void nodesSharingAnElement_areSeparatedOnOpenAndSaved(@TempDir File tempDir) throws Exception
	{
		File vaultFile = writeVault(tempDir, "duplicated-by-release-8.mcrdb", List.of());
		ApplicationModelBean old = read(vaultFile);
		old.setRootTreeAsMap(treeWithADuplicateOfRelease8());
		save(old);
		ApplicationModelBean asWritten = read(vaultFile);
		assertSame(asWritten.getRootTreeAsMap().get(1L).getValue(),
			asWritten.getRootTreeAsMap().get(2L).getValue(),
			"the fixture has to BE a vault in which the two nodes share their element");

		EntryIdentitySupport.migrateOnLoad(asWritten);
		save(asWritten);

		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> saved = read(
			vaultFile).getRootTreeAsMap();
		assertEquals("Bank", saved.get(1L).getValue().getName());
		assertEquals("Bank-Copy", saved.get(2L).getValue().getName());
		MysticCryptEntryModelBean ofTheOriginal = saved.get(1L).getValue().getDefaultContent()
			.getFirst();
		MysticCryptEntryModelBean ofTheDuplicate = saved.get(2L).getValue().getDefaultContent()
			.getFirst();
		assertEquals("giro", String.valueOf(ofTheOriginal.getTitle()));
		assertEquals("giro", String.valueOf(ofTheDuplicate.getTitle()));
		assertNotEquals(ofTheOriginal.getId(), ofTheDuplicate.getId());
	}

	private static Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> treeWithADuplicateOfRelease8()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> shared = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name("Bank-Copy").build();
		shared.setDefaultContent(new ArrayList<>(List.of(MysticCryptEntryModelBean.builder()
			.id(UUID.randomUUID()).title("giro".toCharArray()).build())));
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> tree = new LinkedHashMap<>();
		tree.put(0L,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(0L)
				.displayValue("root").value(GenericTreeElement
					.<List<MysticCryptEntryModelBean>> builder().name("root").build())
				.childrenIds(new LinkedHashSet<>(List.of(1L, 2L))).build());
		tree.put(1L,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(1L)
				.parentId(0L).displayValue("Bank").value(shared).build());
		tree.put(2L,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(2L)
				.parentId(0L).displayValue("Bank-Copy").value(shared).build());
		return tree;
	}

	private File writeLegacyVault(File tempDir, String name) throws Exception
	{
		return writeVault(tempDir, name,
			List.of(MysticCryptEntryModelBean.builder().title("bank".toCharArray()).build(),
				MysticCryptEntryModelBean.builder().title("mail".toCharArray()).build(),
				MysticCryptEntryModelBean.builder().title("router".toCharArray()).build()));
	}

	private File writeVault(File tempDir, String name, List<MysticCryptEntryModelBean> entries)
		throws Exception
	{
		File vaultFile = new File(tempDir, name);
		Files.createFile(vaultFile.toPath());
		Map<Long, List<MysticCryptEntryModelBean>> dataOfNodes = new LinkedHashMap<>();
		dataOfNodes.put(1L, new ArrayList<>(entries));
		ApplicationModelBean applicationModelBean = ApplicationModelBean.builder()
			.masterPwFileModelBean(credentialsFor(vaultFile)).dataOfNodes(dataOfNodes).build();

		File written = ApplicationXmlFileStoreWorker.saveToFileWithPassword(applicationModelBean);

		assertTrue(written.length() > 0, "the fixture must be a real written vault file");
		return vaultFile;
	}

	private void save(ApplicationModelBean applicationModelBean)
	{
		applicationModelBean.getMasterPwFileModelBean().setMasterPw(MASTER_PASSWORD.clone());
		ApplicationXmlFileStoreWorker.saveToFileWithPassword(applicationModelBean);
	}

	private ApplicationModelBean read(File vaultFile) throws Exception
	{
		ApplicationModelBean applicationModelBean = ApplicationXmlFileReader
			.getApplicationModelBean(vaultFile, MASTER_PASSWORD.clone());
		assertNotNull(applicationModelBean);
		return applicationModelBean;
	}

	private MasterPwFileModelBean credentialsFor(File vaultFile)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(vaultFile))
			.selectedApplicationFilePath(vaultFile.getAbsolutePath())
			.masterPw(MASTER_PASSWORD.clone()).withMasterPw(true).withKeyFile(false)
			.minPasswordLength(6).build();
	}

	private List<MysticCryptEntryModelBean> entriesOf(ApplicationModelBean applicationModelBean)
	{
		List<MysticCryptEntryModelBean> entries = new ArrayList<>();
		applicationModelBean.getDataOfNodes().values().forEach(entries::addAll);
		return entries;
	}

	private List<UUID> identifiersOf(ApplicationModelBean applicationModelBean)
	{
		return entriesOf(applicationModelBean).stream().map(MysticCryptEntryModelBean::getId)
			.toList();
	}
}
