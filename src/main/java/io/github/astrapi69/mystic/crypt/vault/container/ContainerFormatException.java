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
package io.github.astrapi69.mystic.crypt.vault.container;

/**
 * Thrown when a container is refused by {@link ContainerReader} or when {@link ContainerWriter}
 * would write one that its own reader refuses. It carries the {@link ContainerVerdict}; the message
 * is actionable and never holds JSON content, an attachment's bytes or a secret.
 */
public class ContainerFormatException extends IllegalArgumentException
{

	private static final long serialVersionUID = 1L;

	private final ContainerVerdict verdict;

	/**
	 * Creates the exception.
	 *
	 * @param verdict
	 *            why the container is refused
	 * @param message
	 *            what was refused and where
	 */
	public ContainerFormatException(final ContainerVerdict verdict, final String message)
	{
		super(message);
		this.verdict = verdict;
	}

	/**
	 * Creates the exception with the cause.
	 *
	 * @param verdict
	 *            why the container is refused
	 * @param message
	 *            what was refused and where
	 * @param cause
	 *            the refusal of the layer below
	 */
	public ContainerFormatException(final ContainerVerdict verdict, final String message,
		final Throwable cause)
	{
		super(message, cause);
		this.verdict = verdict;
	}

	/**
	 * Gives the verdict.
	 *
	 * @return why the container is refused
	 */
	public ContainerVerdict verdict()
	{
		return verdict;
	}
}
