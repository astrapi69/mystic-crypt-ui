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

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.nio.CharBuffer;

import io.github.astrapi69.awt.extension.ClipboardExtensions;

/**
 * A secret the user or the application put on the system clipboard, and how it gets off it again.
 * Clearing is conditional: somebody who copied something else in the meantime keeps it, since an
 * unconditional clear would destroy that instead (#352)
 */
public final class ClipboardSecret
{

	private ClipboardSecret()
	{
	}

	/**
	 * Clears the system clipboard if it still holds exactly the given secret, for example after a
	 * field took it out of the clipboard by a paste (#804). A clipboard that holds something else,
	 * or cannot be read, is left alone
	 *
	 * @param secret
	 *            what the clipboard is expected to hold; read, not modified, and not kept
	 * @return true when the clipboard was cleared
	 */
	public static boolean clearIfStillThere(final char[] secret)
	{
		if (!isStillThere(secret))
		{
			return false;
		}
		ClipboardExtensions.copyToClipboard("");
		return true;
	}

	/**
	 * Whether the system clipboard holds exactly the secret. An unreadable or non-text clipboard
	 * answers false - "cannot tell it is still ours" is not "still ours".
	 * <p>
	 * Compared through a {@link CharBuffer} view of the array rather than {@code new
	 * String(secret)}: the clipboard API only speaks {@link String}, so the value read back is one
	 * already, and wrapping the array instead of copying it is what keeps this from adding a second
	 * unwiped String of the same secret next to the one already necessary
	 */
	private static boolean isStillThere(final char[] secret)
	{
		try
		{
			Object current = Toolkit.getDefaultToolkit().getSystemClipboard()
				.getData(DataFlavor.stringFlavor);
			return current instanceof String currentText
				&& currentText.contentEquals(CharBuffer.wrap(secret));
		}
		catch (Exception unreadable)
		{
			return false;
		}
	}
}
