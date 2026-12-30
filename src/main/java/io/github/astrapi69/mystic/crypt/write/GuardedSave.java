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
package io.github.astrapi69.mystic.crypt.write;

import java.io.File;
import java.util.function.Consumer;
import java.util.logging.Level;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileStoreWorker;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import lombok.extern.java.Log;

/**
 * Writes the open vault and, when that fails, says so (#424).
 * <p>
 * Every way of saving goes through here: the menu item, Save As, and the Yes of the question before
 * closing. A failed write used to reach the user as nothing at all - the exception left the action
 * on the event thread, Swing printed it to standard error, and the vault was marked saved on the
 * way in. What a user saw was a save that had happened. What was on disk was the previous version,
 * and the next ending discarded the rest without asking.
 */
@Log
public final class GuardedSave
{

	private GuardedSave()
	{
	}

	/**
	 * Writes the vault and reports a failure to the user, naming the file and the reason. The
	 * reason is for the user to act on: a full disk, a directory somebody else owns and a share
	 * that went away are three different problems, and "Saving failed" tells them apart for none of
	 * them. Too little memory is such a failure as well, although Java reports it as an error: what
	 * the save had taken is free again, and the vault is as it was
	 *
	 * @param applicationModelBean
	 *            the open vault
	 * @param report
	 *            tells the user when the write failed
	 * @return true when the vault was written, false when it was not and the user has been told
	 */
	public static boolean writeOrTell(final ApplicationModelBean applicationModelBean,
		final FailedWriteReport report)
	{
		return writeOrTell(applicationModelBean, report, failure -> {
		});
	}

	/**
	 * Writes the vault to another file, which is the file of the vault from then on. When that
	 * fails, the vault keeps the file it had and the user is told: the next save, and the lock that
	 * may come while the user reads the message, go to a database that is there. An empty file the
	 * failed write left behind is removed, as {@link GuardedCreate} does it
	 *
	 * @param applicationModelBean
	 *            the open vault
	 * @param chosenFile
	 *            the file to write to
	 * @param report
	 *            tells the user when the write failed
	 * @return true when the vault was written, false when it was not and the user has been told
	 */
	public static boolean writeToOrTell(final ApplicationModelBean applicationModelBean,
		final File chosenFile, final FailedWriteReport report)
	{
		MasterPwFileModelBean signedInWith = applicationModelBean.getMasterPwFileModelBean();
		FileInfo fileBefore = signedInWith.getApplicationFileInfo();
		signedInWith.setApplicationFileInfo(FileInfo.toFileInfo(chosenFile));
		return writeOrTell(applicationModelBean, report, failure -> {
			GuardedCreate.removeWhenEmpty(signedInWith, failure);
			signedInWith.setApplicationFileInfo(fileBefore);
		});
	}

	private static boolean writeOrTell(final ApplicationModelBean applicationModelBean,
		final FailedWriteReport report, final Consumer<Throwable> beforeTheUserIsTold)
	{
		try
		{
			ApplicationXmlFileStoreWorker.storeApplicationFile(applicationModelBean);
			return true;
		}
		catch (RuntimeException | OutOfMemoryError failure)
		{
			log.log(Level.SEVERE, "the vault could not be written", failure);
			String notWritten = whereItWouldHaveGone(applicationModelBean);
			beforeTheUserIsTold.accept(failure);
			report.databaseNotSaved(notWritten, reasonOf(failure));
			return false;
		}
	}

	/**
	 * The file the write was aimed at, or a placeholder when the vault has no file yet. Named from
	 * the path alone: creating the file to name it threw again when the save had failed because the
	 * file could not be created, and the message never appeared (#512)
	 */
	static String whereItWouldHaveGone(final ApplicationModelBean applicationModelBean)
	{
		return pathOf(
			applicationModelBean == null ? null : applicationModelBean.getMasterPwFileModelBean());
	}

	/**
	 * The database file these settings name, from the path alone, or a placeholder when they name
	 * none: shared with the report of a failed creation (#944), which names its file the same way
	 */
	static String pathOf(final MasterPwFileModelBean masterPwFileModelBean)
	{
		if (masterPwFileModelBean == null || masterPwFileModelBean.getApplicationFileInfo() == null)
		{
			return Messages.getString("dialog.save.failed.no.file",
				"no file is set for this database");
		}
		return masterPwFileModelBean.getApplicationFileInfo().toFile().getAbsolutePath();
	}

	/**
	 * The innermost message, because the decorated ones on top of it say what wrapped the failure
	 * rather than what it was. Shared with the report of a failed creation (#944)
	 */
	static String reasonOf(final Throwable failure)
	{
		Throwable cause = failure;
		while (cause.getCause() != null)
		{
			cause = cause.getCause();
		}
		if (cause instanceof OutOfMemoryError)
		{
			return Messages.getString("dialog.save.failed.no.memory",
				"there is not enough memory to write the database. Remove a large attachment and "
					+ "save again, or start the application with more memory, for example with the "
					+ "Java option -Xmx4g");
		}
		String message = cause.getMessage();
		return message == null || message.isBlank()
			? cause.getClass().getSimpleName()
			: cause.getClass().getSimpleName() + ": " + message;
	}
}
