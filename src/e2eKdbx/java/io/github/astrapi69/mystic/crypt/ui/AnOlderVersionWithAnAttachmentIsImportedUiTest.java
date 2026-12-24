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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * A database written by KeePassXC 2.7.10 in which older versions of an entry carry an attachment is
 * imported through the menus with those attachments byte for byte. KeePassJava2 attaches only the
 * entries of the tree to the database, so reading a history version's attachment threw and the
 * import said "Import failed" (8.18).
 * <p>
 * The fixture and how it was made: {@code src/e2eKdbx/resources/kdbx/README.md}.
 */
class AnOlderVersionWithAnAttachmentIsImportedUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String FIXTURE = "keepassxc-2.7.10-kdbx31-history-attachment.kdbx";

	private static final byte[] ATTACHMENT = "invoice, 2026-12-17\n"
		.getBytes(StandardCharsets.UTF_8);

	@Test
	@DisplayName("the attachment of an older version of an entry arrives with the import")
	void anOlderVersionWithAnAttachment_isImportedWithIt() throws Exception
	{
		File vault = new File(tempHome, "imports-a-history-attachment.mcrdb");
		createDatabaseFileHeadless(vault, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(vault, MASTER_PASSWORD);

		application.importKeePassDatabase(KdbxFixtures.copy(FIXTURE, tempHome),
			TestPasswords.KEEPASSXC_FIXTURE);

		MysticCryptEntryModelBean entry = KdbxFixtures
			.liveEntryTitled("Entry with history, renamed");
		assertAttachment(entry.getResources());
		List<MysticCryptEntryModelBean> history = entry.getHistory();
		assertEquals(3, history.size(), "the three older versions KeePassXC kept");
		assertTrue(history.get(0).getResources().isEmpty(),
			"the first version was kept before the attachment was added");
		assertAttachment(history.get(1).getResources());
		assertAttachment(history.get(2).getResources());
	}

	private static void assertAttachment(final List<FileContentInfo> attachments)
	{
		assertEquals(1, attachments.size(), "one attachment");
		assertEquals("invoice.txt", attachments.get(0).getName());
		assertArrayEquals(ATTACHMENT, attachments.get(0).getContent(),
			"the attachment arrives byte for byte");
	}
}
