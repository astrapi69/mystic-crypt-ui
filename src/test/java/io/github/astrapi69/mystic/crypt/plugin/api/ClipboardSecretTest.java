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
package io.github.astrapi69.mystic.crypt.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * Taking a secret off the clipboard (#804, #1092), over the real system clipboard: what ends up
 * there is the property under test
 */
@NeedsADisplay
class ClipboardSecretTest
{

	@AfterEach
	void clearTheRealClipboard()
	{
		copyToClipboard(new StringSelection(""));
	}

	@Test
	@DisplayName("cleared at once when the clipboard still holds exactly the secret")
	void clearIfStillThere_clears_whenTheClipboardHoldsTheSecret()
		throws IOException, UnsupportedFlavorException
	{
		copyToClipboard(new StringSelection("the-pasted-words"));
		char[] pasted = "the-pasted-words".toCharArray();

		assertTrue(ClipboardSecret.clearIfStillThere(pasted));

		assertEquals("", clipboard().getData(DataFlavor.stringFlavor));
		assertEquals("the-pasted-words", new String(pasted),
			"the caller's secret is read, not changed");
	}

	@ParameterizedTest(name = "a clipboard that holds {0} is left alone")
	@ValueSource(strings = { "something-else", "the-pasted-word", "the-pasted-words and more",
			"The-Pasted-Words" })
	void clearIfStillThere_leavesTheClipboard_whenItHoldsSomethingElse(final String copied)
		throws IOException, UnsupportedFlavorException
	{
		copyToClipboard(new StringSelection(copied));

		assertFalse(ClipboardSecret.clearIfStillThere("the-pasted-words".toCharArray()));

		assertEquals(copied, clipboard().getData(DataFlavor.stringFlavor));
	}

	@Test
	@DisplayName("a clipboard that holds no text is left alone")
	void clearIfStillThere_leavesTheClipboard_whenItHoldsNoText()
	{
		copyToClipboard(new NoText());

		assertFalse(ClipboardSecret.clearIfStillThere("the-pasted-words".toCharArray()));

		assertTrue(clipboard().isDataFlavorAvailable(DataFlavor.imageFlavor),
			"what another program copied is still there");
	}

	private static Clipboard clipboard()
	{
		return Toolkit.getDefaultToolkit().getSystemClipboard();
	}

	private static void copyToClipboard(final Transferable contents)
	{
		clipboard().setContents(contents, null);
	}

	/** What another program may put on the clipboard: something, and no text */
	private static final class NoText implements Transferable
	{

		@Override
		public DataFlavor[] getTransferDataFlavors()
		{
			return new DataFlavor[] { DataFlavor.imageFlavor };
		}

		@Override
		public boolean isDataFlavorSupported(final DataFlavor flavor)
		{
			return DataFlavor.imageFlavor.equals(flavor);
		}

		@Override
		public Object getTransferData(final DataFlavor flavor) throws UnsupportedFlavorException
		{
			throw new UnsupportedFlavorException(flavor);
		}
	}
}
