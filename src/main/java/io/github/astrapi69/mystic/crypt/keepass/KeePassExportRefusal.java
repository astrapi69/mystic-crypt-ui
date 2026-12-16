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
package io.github.astrapi69.mystic.crypt.keepass;

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * What a KeePass export tells a person when it cannot write the file: the export of the whole tree
 * and the export of chosen entries say it the same way, from here, in the bundle's words. The text
 * of the exception is never shown (#1005). So does an export of the whole tree refused before it
 * writes a file, because no vault is open or no destination was chosen.
 */
public final class KeePassExportRefusal
{

	private KeePassExportRefusal()
	{
	}

	/**
	 * The title of the dialog that reports a refused export of the whole tree; the export of chosen
	 * entries keeps the title of its own dialog
	 *
	 * @return the title
	 */
	public static String title()
	{
		return Messages.getString("keepass.export.failed.title", "Export failed");
	}

	/**
	 * The message for an export asked for while no vault is open
	 *
	 * @return the message for the person
	 */
	public static String notSignedIn()
	{
		return Messages.getString("keepass.export.failed.not.signed.in", "Please sign in first.");
	}

	/**
	 * The message for an export confirmed without a destination file
	 *
	 * @return the message for the person
	 */
	public static String noFileSelected()
	{
		return Messages.getString("keepass.export.failed.no.file", "No destination file selected.");
	}

	/**
	 * The message for a refused export
	 *
	 * @param refusal
	 *            what the export failed with; its text is not shown. An entry refused because a
	 *            field of it would overwrite another is the one refusal that says more: it names
	 *            the entry by its title and path and the field by its name, and no value
	 *            (astrapi69/mystic-crypt-ui#865)
	 * @return the message for the person
	 */
	public static String messageFor(final Exception refusal)
	{
		if (refusal instanceof EntryFieldNameCollisionException collision)
		{
			return collision.refusalText();
		}
		return Messages.getString("keepass.export.failed.message",
			"Could not export the KeePass file.");
	}
}
