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
 * How the signing of an {@link OpenPgpSigner} ended
 *
 * @param outcome
 *            how it ended
 * @param detail
 *            what was signed, or the reason it was not
 * @param notes
 *            what the user should know beside it, for example that the memory of the signing
 *            process could not be locked; empty when there is nothing
 */
public record OpenPgpSigningAnswer(Outcome outcome, String detail, List<String> notes) {

	/** How a signing ended */
	public enum Outcome
	{
		/** The signature was written */
		SIGNED,

		/** The key cannot sign, for the reason given */
		REFUSED,

		/** Something else prevented signing, for the reason given */
		FAILED,

		/** The signing process is not protected as it has to be, so it got no passphrase */
		NOT_HARDENED
	}

	/**
	 * Checks that every part is given
	 *
	 * @param outcome
	 *            how it ended
	 * @param detail
	 *            what was signed, or why not
	 * @param notes
	 *            what the user should know beside it, copied
	 */
	public OpenPgpSigningAnswer {
		Objects.requireNonNull(outcome, "outcome");
		Objects.requireNonNull(detail, "detail");
		notes = List.copyOf(notes);
	}
}
