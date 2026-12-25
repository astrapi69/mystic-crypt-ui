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
package io.github.astrapi69.mystic.crypt.signing;

import java.util.Objects;
import java.util.Optional;

import io.github.astrapi69.mystic.crypt.hardened.Hardening;

/**
 * How a signing through the hardened child ended
 *
 * @param outcome
 *            how it ended
 * @param detail
 *            the line of the child that says what was signed, or the reason it was not
 * @param hardening
 *            what the child reported about its protection, empty when no child reported
 */
public record SigningAnswer(Outcome outcome, String detail, Optional<Hardening> hardening) {

	/** How a signing ended */
	public enum Outcome
	{
		/** The signature was written: {@code sign-openpgp} ended with exit code 0 */
		SIGNED,

		/** The key cannot sign, for the reason given: exit code 1 */
		REFUSED,

		/** Something else prevented signing, for the reason given: exit code 2 and the rest */
		FAILED,

		/** A required protection of the child is missing, so no passphrase was sent */
		NOT_HARDENED
	}

	/**
	 * Checks that every part is given
	 *
	 * @param outcome
	 *            how it ended
	 * @param detail
	 *            what was signed, or why not
	 * @param hardening
	 *            what the child reported
	 */
	public SigningAnswer {
		Objects.requireNonNull(outcome, "outcome");
		Objects.requireNonNull(detail, "detail");
		Objects.requireNonNull(hardening, "hardening");
	}
}
