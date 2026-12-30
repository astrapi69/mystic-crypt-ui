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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileReader;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileStoreWorker;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * End-to-end: a database in which release 7.2, 7.3 or 8 duplicated a node. The two nodes share
 * their name, their entries and their children in the file. Opened now they are two nodes, and
 * deleting one of them leaves a database that opens again
 */
class ADuplicateOfAnOldReleaseIsSeparatedUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();
	private static final String ORIGINAL = "Bank";
	private static final String DUPLICATE = "Bank-Copy";
	private static final String CHILD = "Cards";

	@Test
	void renamingTheDuplicateLeavesTheOriginalItsName() throws Exception
	{
		ApplicationSteps application = signInWithExistingDatabase(databaseOfRelease8(),
			MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();

		application.editNodeName(frame, DUPLICATE, "Savings");

		assertEquals(ORIGINAL, application.elementOfNode(ORIGINAL).getName());
		assertEquals(List.of(CHILD), application.treeChildNamesOf(ORIGINAL));
		assertEquals(List.of(CHILD), application.treeChildNamesOf("Savings"));
	}

	@Test
	void deletingTheOriginalLeavesADatabaseThatOpens() throws Exception
	{
		File databaseFile = databaseOfRelease8();
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();

		application.deleteNode(frame, ORIGINAL);
		application.saveDatabase();
		shutdownApplication();

		ApplicationSteps reopened = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		assertEquals(List.of(DUPLICATE), reopened.treeRootChildNames());
		assertEquals(List.of(CHILD), reopened.treeChildNamesOf(DUPLICATE));
	}

	private File databaseOfRelease8() throws Exception
	{
		File databaseFile = new File(tempHome, "duplicated-by-release-8.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationModelBean database = ApplicationXmlFileReader
			.getApplicationModelBean(databaseFile, MASTER_PASSWORD.toCharArray());
		database.setRootTreeAsMap(treeOfRelease8());
		database.setLastId(2L);
		database.getMasterPwFileModelBean().setMasterPw(MASTER_PASSWORD.toCharArray());
		ApplicationXmlFileStoreWorker.saveToFileWithPassword(database);
		return databaseFile;
	}

	/** The map release 8 stored: one element for both nodes, and one child that both list */
	private static Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> treeOfRelease8()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> shared = element(DUPLICATE);
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> tree = new LinkedHashMap<>();
		tree.put(0L, node(0L, null, "root", element("root"), Set.of(1L, 3L)));
		tree.put(1L, node(1L, 0L, ORIGINAL, shared, Set.of(4L)));
		tree.put(3L, node(3L, 0L, DUPLICATE, shared, Set.of(4L)));
		tree.put(4L, node(4L, 1L, CHILD, element(CHILD), Set.of()));
		return tree;
	}

	private static TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node(
		final Long number, final Long parentNumber, final String name,
		final GenericTreeElement<List<MysticCryptEntryModelBean>> element, final Set<Long> children)
	{
		return TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
			.id(number).parentId(parentNumber).displayValue(name).value(element)
			.childrenIds(new LinkedHashSet<>(children)).build();
	}

	private static GenericTreeElement<List<MysticCryptEntryModelBean>> element(final String name)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name(name).build();
		element.setDefaultContent(new ArrayList<>(List.of(MysticCryptEntryModelBean.builder()
			.id(UUID.randomUUID()).title(("entry of " + name).toCharArray()).build())));
		return element;
	}
}
