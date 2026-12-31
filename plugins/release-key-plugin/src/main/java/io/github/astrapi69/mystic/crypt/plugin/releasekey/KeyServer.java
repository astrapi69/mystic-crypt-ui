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

import java.io.IOException;
import java.util.Optional;

/**
 * A key server: it takes a public key and hands it out to everybody who asks for it. It never
 * forgets a key
 */
interface KeyServer
{

	/**
	 * The address it is reached at
	 *
	 * @return the address, without a path
	 */
	String address();

	/**
	 * Sends a public key, which the server merges into the copy it has
	 *
	 * @param armoredKey
	 *            the public key in ASCII armor
	 * @return what has to be done before the server hands out all of it
	 * @throws IOException
	 *             if the server does not take the key or gives no answer
	 */
	Publication publish(String armoredKey) throws IOException;

	/**
	 * Asks for the copy the server hands out
	 *
	 * @param fingerprint
	 *            the fingerprint of the primary key, upper case hex without spaces
	 * @return the copy, empty when the server has none
	 * @throws IOException
	 *             if the server fails or gives no answer
	 */
	Optional<byte[]> find(String fingerprint) throws IOException;
}
