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
package io.github.astrapi69.mystic.crypt.ui;

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * The titles of the dialogs that open or create a database, in the language of the run, so that the
 * steps find them in a German run as well
 */
final class SignInTitles
{

	private SignInTitles()
	{
	}

	/** The sign-in dialog */
	static String signIn()
	{
		return Messages.getString("signin.dialog.title", "Enter your credentials");
	}

	/** The dialog that "New..." of the sign-in dialog leads to */
	static String newDatabase()
	{
		return Messages.getString("signin.create.dialog.title", "Create your master key");
	}

	/** The dialog that "Create key file..." opens */
	static String newKeyFile()
	{
		return Messages.getString("private.key.dialog.title", "Create new private key");
	}
}
