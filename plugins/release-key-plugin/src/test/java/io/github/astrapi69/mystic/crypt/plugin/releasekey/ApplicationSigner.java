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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;

/**
 * The signer the application connects the plugin with, for the tests that sign for real. It is
 * loaded by its name: the plugin compiles against the plugin API alone, and the application is on
 * the class path of the tests only while they run
 */
final class ApplicationSigner
{

	private static final String SIGNER = "io.github.astrapi69.mystic.crypt.signing.SignerForPlugins";

	private ApplicationSigner()
	{
	}

	/**
	 * Loads the signer
	 *
	 * @return the signer, which starts the protected process of the application
	 */
	static OpenPgpSigner load()
	{
		try
		{
			return (OpenPgpSigner)Class.forName(SIGNER).getConstructor().newInstance();
		}
		catch (ReflectiveOperationException notThere)
		{
			throw new AssertionError("the application has no " + SIGNER, notThere);
		}
	}
}
