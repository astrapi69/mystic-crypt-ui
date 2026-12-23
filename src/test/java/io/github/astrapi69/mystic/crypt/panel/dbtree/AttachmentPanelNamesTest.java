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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.model.BaseModel;

/**
 * The attachment tab does not take a second attachment of one name: the KeePass export keeps one
 * attachment per name and would drop one of the two (astrapi69/mystic-crypt-ui#865)
 */
class AttachmentPanelNamesTest
{

	private final List<String> refusals = new ArrayList<>();

	private static FileContentInfo anAttachment(final String name, final String content)
	{
		return FileContentInfo.builder().name(name).content(content.getBytes()).build();
	}

	private AttachmentPanel panelOf(final MysticCryptEntryModelBean entry)
	{
		return new AttachmentPanel(BaseModel.of(entry))
		{
			@Override
			protected void showRefusal(final String message)
			{
				refusals.add(message);
			}
		};
	}

	@Test
	@DisplayName("An attachment of a name the entry has is refused and the entry is left as it was")
	void anAttachmentOfATakenName_isRefused()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		entry.setResources(new ArrayList<>(List.of(anAttachment("codes.txt", "first"))));
		AttachmentPanel panel = panelOf(entry);

		panel.addAttachment(anAttachment("codes.txt", "second"));

		assertEquals(1, entry.getResources().size());
		assertEquals("first",
			new String(panel.getTblFiles().getGenericTableModel().getData().get(0).getContent()));
		assertEquals(1, panel.getTblFiles().getRowCount());
		assertEquals(1, refusals.size());
		assertTrue(refusals.get(0).contains("codes.txt"), refusals.get(0));
	}

	@Test
	@DisplayName("An attachment of another name is added")
	void anAttachmentOfAnotherName_isAdded()
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		entry.setResources(new ArrayList<>(List.of(anAttachment("codes.txt", "first"))));
		AttachmentPanel panel = panelOf(entry);

		panel.addAttachment(anAttachment("Codes.txt", "second"));

		assertEquals(2, panel.getTblFiles().getRowCount());
		assertTrue(refusals.isEmpty());
	}
}
