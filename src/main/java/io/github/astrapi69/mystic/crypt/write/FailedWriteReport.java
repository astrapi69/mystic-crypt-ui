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

/**
 * Tells the user that a database was not written.
 * <p>
 * {@link GuardedSave} and {@link GuardedCreate} know that a write failed, on which file and why.
 * How the user hears of it belongs to the user interface, which implements this (#1436).
 */
public interface FailedWriteReport
{

	/**
	 * The open database was not saved; its changes are still open and still unsaved
	 *
	 * @param file
	 *            the path of the file the save was aimed at, or a placeholder when none is set
	 * @param reason
	 *            why it failed, as {@link GuardedSave} names it
	 */
	void databaseNotSaved(String file, String reason);

	/**
	 * The new database was not created; nothing was written
	 *
	 * @param file
	 *            the path of the file it was to be written to, or a placeholder when none is set
	 * @param reason
	 *            why it failed, as {@link GuardedSave} names it
	 */
	void databaseNotCreated(String file, String reason);
}
