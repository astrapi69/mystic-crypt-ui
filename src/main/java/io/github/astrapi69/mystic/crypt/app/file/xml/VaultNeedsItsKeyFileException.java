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
 * A file that starts with the header of a Java serialization stream was opened with a master
 * password alone. That is how the layer of a key file begins in every release that wrote one, so
 * the database needs its key file as well, and the sign-in says so instead of calling the file no
 * database or the password wrong. A damaged or foreign file with the same four bytes gets the same
 * text, which the maintainer accepted (2026-12-17). Its message is fixed, and it has no cause.
 */
public class VaultNeedsItsKeyFileException extends IllegalStateException
{

	private static final long serialVersionUID = 1L;

	/** The refusal of a key-file database opened with a master password alone */
	public VaultNeedsItsKeyFileException()
	{
		super("The file starts with the header of a key file's layer: the database needs its key "
			+ "file as well as the master password.");
	}
}
