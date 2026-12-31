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
package io.github.astrapi69.mystic.crypt.hardened;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * How a task of the hardened child ended (mystic-crypt-ui#1447)
 *
 * @param outcome
 *            how it ended
 * @param detail
 *            what the command says it did, or the reason it did nothing
 * @param hardening
 *            what the child reported about its protection, empty when it reported nothing
 * @param remarks
 *            what a command that did its work warned of beside it, for example that other accounts
 *            can read the file of a key; empty when there is nothing
 */
public record ChildAnswer(Outcome outcome, String detail, Optional<Hardening> hardening,
	List<String> remarks) {

	/** How a task ended */
	public enum Outcome
	{
		/** The command did what it was asked to: exit code 0 */
		DONE,

		/** The key or its passphrase is refused, for the reason given: exit code 1 */
		REFUSED,

		/** Something else prevented it, for the reason given: exit code 2 and the rest */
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
	 *            what was done, or why not
	 * @param hardening
	 *            what the child reported
	 * @param remarks
	 *            what the command warned of, copied
	 */
	public ChildAnswer {
		Objects.requireNonNull(outcome, "outcome");
		Objects.requireNonNull(detail, "detail");
		Objects.requireNonNull(hardening, "hardening");
		remarks = List.copyOf(remarks);
	}

	/**
	 * An answer without a remark
	 *
	 * @param outcome
	 *            how it ended
	 * @param detail
	 *            what was done, or why not
	 * @param hardening
	 *            what the child reported
	 */
	public ChildAnswer(final Outcome outcome, final String detail,
		final Optional<Hardening> hardening)
	{
		this(outcome, detail, hardening, List.of());
	}
}
