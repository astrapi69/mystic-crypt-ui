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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import javax.swing.JComponent;

/**
 * The answer a unit test gives to the password question of A2.2 (#804), where the dialog of the
 * application would wait for a click no unit test gives: a password, handed out as a fresh array on
 * every question so that the test can check the window overwrote each one, or Cancel. It records
 * what each question was asked for.
 */
final class TypedPassword implements PasswordQuestion
{

	/** The password typed at every question, or null for Cancel */
	private final char[] password;

	private final List<char[]> answers = new ArrayList<>();

	private final List<String> purposes = new ArrayList<>();

	private TypedPassword(final char[] password)
	{
		this.password = password;
	}

	/**
	 * Types the given password at every question
	 *
	 * @param password
	 *            the password; the test keeps its own array
	 * @return the answer
	 */
	static TypedPassword typing(final char[] password)
	{
		return new TypedPassword(password.clone());
	}

	/**
	 * Cancels every question
	 *
	 * @return the answer
	 */
	static TypedPassword cancelling()
	{
		return new TypedPassword(null);
	}

	@Override
	public Optional<char[]> ask(final JComponent parent, final String purpose)
	{
		purposes.add(purpose);
		if (password == null)
		{
			return Optional.empty();
		}
		char[] answer = password.clone();
		answers.add(answer);
		return Optional.of(answer);
	}

	/**
	 * @return what each question was asked for, in the order they were asked
	 */
	List<String> purposes()
	{
		return List.copyOf(purposes);
	}

	/**
	 * @return whether every array handed out to the window is zero-filled again
	 */
	boolean everyAnswerOverwritten()
	{
		return answers.stream().allMatch(answer -> Arrays.equals(answer, new char[answer.length]));
	}
}
