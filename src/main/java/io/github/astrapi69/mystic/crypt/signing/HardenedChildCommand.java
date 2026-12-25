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

import java.nio.file.Path;
import java.util.Map;

/**
 * The command the hardened child is started with (mystic-crypt-ui#1447)
 */
final class HardenedChildCommand
{

	/** The file in the work directory the child's standard error goes to */
	static final String ERROR_OUTPUT = "child-errors.txt";

	private HardenedChildCommand()
	{
	}

	/**
	 * The child that signs as the request says
	 *
	 * @param request
	 *            what to sign with which key
	 * @param workDirectory
	 *            the private directory of this signing
	 * @return the process builder, not started
	 */
	static ProcessBuilder forSigning(final SigningRequest request, final Path workDirectory)
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}

	/**
	 * The environment of the child: the given one without the variables a JVM takes options from
	 *
	 * @param parent
	 *            the environment of this process
	 * @return the child's environment
	 */
	static Map<String, String> childEnvironment(final Map<String, String> parent)
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}
}
