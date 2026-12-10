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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.util.Optional;

import javax.swing.JComponent;

/**
 * Asks for the password of the wallet at the click on an action, for that action only (A2.2 of
 * #804): Send LETH, Mine a Pun, Sweep One-Time Payments, Show a Balance and a mining node have no
 * password field. The window overwrites the answer once the action is done, whether it succeeded or
 * not.
 */
interface PasswordQuestion
{

	/**
	 * Asks for the password
	 *
	 * @param parent
	 *            the window
	 * @param purpose
	 *            what the password is asked for, as the window says it, for example "to read its
	 *            balance"
	 * @return a fresh array with the password typed, which the caller overwrites, or empty when the
	 *         person cancelled
	 */
	Optional<char[]> ask(JComponent parent, String purpose);
}
