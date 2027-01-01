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
package io.github.astrapi69.mystic.crypt.app.file.xml;

/**
 * A database with a password and a key file was opened with its key file alone: the key file opened
 * its key, and behind it lies the layer of the master password, the one of format 9.0 (#866) or the
 * one the releases before it wrote. The sign-in says so, instead of calling the content unreadable.
 * Its message is fixed, and it has no cause.
 */
public class VaultNeedsItsPasswordException extends IllegalStateException
{

	private static final long serialVersionUID = 1L;

	/** The refusal of a database with a password and a key file, opened with the key file alone */
	public VaultNeedsItsPasswordException()
	{
		super("The key file opened the key of the database, and behind it lies a password layer: "
			+ "the database needs its master password as well as the key file.");
	}
}
