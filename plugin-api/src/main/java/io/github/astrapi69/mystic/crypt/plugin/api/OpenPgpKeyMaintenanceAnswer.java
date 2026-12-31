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

import java.util.List;
import java.util.Objects;

/**
 * How a task of an {@link OpenPgpKeyMaintenance} ended
 *
 * @param outcome
 *            how it ended
 * @param detail
 *            what was made, or the reason nothing was
 * @param notes
 *            what the user should know beside it, for example that other accounts can read the file
 *            of the primary key; empty when there is nothing
 */
public record OpenPgpKeyMaintenanceAnswer(Outcome outcome, String detail, List<String> notes) {

	/** How a task ended */
	public enum Outcome
	{
		/** The new file was written */
		DONE,

		/** The key or its passphrase is refused, for the reason given */
		REFUSED,

		/** Something else prevented it, for the reason given */
		FAILED,

		/** The process is not protected as it has to be, so it got no passphrase */
		NOT_HARDENED
	}

	/**
	 * Checks that every part is given
	 *
	 * @param outcome
	 *            how it ended
	 * @param detail
	 *            what was made, or why nothing was
	 * @param notes
	 *            what the user should know beside it, copied
	 */
	public OpenPgpKeyMaintenanceAnswer {
		Objects.requireNonNull(outcome, "outcome");
		Objects.requireNonNull(detail, "detail");
		notes = List.copyOf(notes);
	}
}
