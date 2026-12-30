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
package io.github.astrapi69.mystic.crypt.ui.screen;

import java.awt.Component;

import javax.swing.JOptionPane;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.write.FailedWriteReport;

/**
 * Says in a dialog that a database was not written, with the file and the reason. Both come from
 * outside and are shown as they are written ({@link TextAsWritten}).
 */
public final class FailedWriteDialog implements FailedWriteReport
{

	private final Component parent;

	/**
	 * Instantiates the report for a component
	 *
	 * @param parent
	 *            the component the dialogs belong to
	 */
	public FailedWriteDialog(final Component parent)
	{
		this.parent = parent;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void databaseNotSaved(final String file, final String reason)
	{
		JOptionPane.showMessageDialog(parent, notSavedMessage(file, reason),
			Messages.getString("dialog.save.failed.title", "The database could not be saved"),
			JOptionPane.ERROR_MESSAGE);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void databaseNotCreated(final String file, final String reason)
	{
		JOptionPane.showMessageDialog(parent, notCreatedMessage(file, reason),
			Messages.getString("dialog.create.failed.title", "The database could not be created"),
			JOptionPane.ERROR_MESSAGE);
	}

	static String notSavedMessage(final String file, final String reason)
	{
		return String.format(
			Messages.getString("dialog.save.failed.message",
				"<html><body><div>The database could not be saved.</div>"
					+ "<div>File: %1$s</div><div>Reason: %2$s</div>"
					+ "<div>Your changes are still open and still unsaved.</div></body></html>"),
			TextAsWritten.inMarkup(file), TextAsWritten.inMarkup(reason));
	}

	static String notCreatedMessage(final String file, final String reason)
	{
		return String.format(
			Messages.getString("dialog.create.failed.message",
				"<html><body><div>The database could not be created.</div>"
					+ "<div>File: %1$s</div><div>Reason: %2$s</div>"
					+ "<div>Nothing was written. Correct the input and press OK again, or cancel."
					+ "</div></body></html>"),
			TextAsWritten.inMarkup(file), TextAsWritten.inMarkup(reason));
	}
}
