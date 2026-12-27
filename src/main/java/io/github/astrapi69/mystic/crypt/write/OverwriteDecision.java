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
package io.github.astrapi69.mystic.crypt.write;

import java.io.File;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.ui.form.TextAsWritten;

/**
 * Whether writing a file needs an answer first, and what that answer is asked for (#300).
 * <p>
 * Display-free on purpose: the question this decides is the same one in a Swing action, in a plugin
 * panel and on the command line, and putting it behind a dialog would make it untestable in the
 * place where it matters. The dialog lives in {@link OverwriteConfirmation}.
 */
public final class OverwriteDecision
{

	private OverwriteDecision()
	{
	}

	/**
	 * Whether the target needs an answer before it is written
	 *
	 * @param target
	 *            the file about to be written
	 * @return true when something is already there and would be replaced
	 */
	public static boolean needsAnAnswer(final File target)
	{
		return target != null && target.isFile();
	}

	/**
	 * The question to put to the user, in the words that fit what the file holds
	 *
	 * @param dataClass
	 *            what the file holds
	 * @param fileName
	 *            the name of the file that would be replaced
	 * @return the message, ready to show
	 */
	public static String messageFor(final DataClass dataClass, final String fileName)
	{
		String shownName = TextAsWritten.inMarkup(fileName);
		return dataClass.isIrreplaceable()
			? String.format(Messages.getString("overwrite.message.irreplaceable",
				"<html><body><div>'%1$s' already exists.</div>"
					+ "<div>Replacing it destroys what it holds, and nothing can produce it "
					+ "again.</div><div>Replace it?</div></body></html>"),
				shownName)
			: String.format(Messages.getString("overwrite.message",
				"<html><body><div>'%1$s' already exists.</div>"
					+ "<div>Replace it?</div></body></html>"),
				shownName);
	}

	/**
	 * The title of the question, which says what is being decided rather than repeating the file
	 * name
	 *
	 * @param dataClass
	 *            what the file holds
	 * @return the dialog title
	 */
	public static String titleFor(final DataClass dataClass)
	{
		return switch (dataClass)
		{
			case IRREPLACEABLE -> Messages.getString("overwrite.title.database",
				"Replace this database?");
			case PRIVATE_KEY -> Messages.getString("overwrite.title.key.file",
				"Replace this key file?");
			case DERIVED -> Messages.getString("overwrite.title.file",
				"Replace the existing file?");
		};
	}
}
