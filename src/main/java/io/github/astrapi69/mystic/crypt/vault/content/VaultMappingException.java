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
package io.github.astrapi69.mystic.crypt.vault.content;

/**
 * Thrown by {@link VaultContentMapper} when the application's objects hold something the 9.0
 * document cannot carry and the mapper does not repair (docs/vault-content-9.0.md, 2.6 and decision
 * 21), or when a 9.0 document cannot be turned into the application's objects. Nothing is written
 * then: the user keeps the old file. The message names the object by its position and never quotes
 * a value, since a vault holds secrets.
 */
public class VaultMappingException extends IllegalArgumentException
{

	private static final long serialVersionUID = 1L;

	/**
	 * Creates the exception with the reason.
	 *
	 * @param message
	 *            what was refused and where
	 */
	public VaultMappingException(final String message)
	{
		super(message);
	}

	/**
	 * Creates the exception with the reason and the cause.
	 *
	 * @param message
	 *            what was refused and where
	 * @param cause
	 *            the underlying failure
	 */
	public VaultMappingException(final String message, final Throwable cause)
	{
		super(message, cause);
	}
}
