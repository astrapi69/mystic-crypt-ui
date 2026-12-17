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
package io.github.astrapi69.mystic.crypt.keepass;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The record a refused KeePass import leaves in the log, so that a report can be acted on: the
 * cause that was told, the types of the exceptions it ended with and their stack frames. Never the
 * message of an exception, which can hold the text of a vault, and never a password or a key
 */
public final class KeePassImportRefusalLog
{

	private static final Logger LOG = Logger.getLogger(KeePassImportRefusalLog.class.getName());

	/** The frames of each exception that are recorded */
	private static final int FRAMES = 15;

	private KeePassImportRefusalLog()
	{
	}

	/**
	 * Records a refusal at WARNING
	 *
	 * @param cause
	 *            the cause that the dialog tells
	 * @param refusal
	 *            what the import failed with
	 */
	public static void record(final KeePassImportCause cause, final Throwable refusal)
	{
		LOG.log(Level.WARNING, describe(cause, refusal));
	}

	/**
	 * What {@link #record} writes
	 *
	 * @param cause
	 *            the cause that the dialog tells
	 * @param refusal
	 *            what the import failed with
	 * @return the cause, the exception types from the outermost to the innermost, and their stack
	 *         frames; no message of an exception
	 */
	static String describe(final KeePassImportCause cause, final Throwable refusal)
	{
		StringBuilder text = new StringBuilder("KeePass import refused: cause ")
			.append(cause.kind());
		if (!cause.detail().isEmpty())
		{
			text.append(" (").append(cause.detail()).append(')');
		}
		List<Throwable> chain = KeePassImportCause.causeChain(refusal);
		for (Throwable each : chain)
		{
			text.append("\n  ").append(each.getClass().getName());
			StackTraceElement[] frames = each.getStackTrace();
			for (int index = 0; index < Math.min(FRAMES, frames.length); index++)
			{
				text.append("\n    at ").append(frames[index]);
			}
		}
		return text.toString();
	}
}
