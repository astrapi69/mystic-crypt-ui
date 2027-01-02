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

import java.util.List;

/**
 * What a key server that took a public key still needs before it hands out all of it
 *
 * @param mailed
 *            the mail addresses the server has sent a mail to, with a link that has to be opened;
 *            empty when it waits for none
 * @param notMailed
 *            why no such mail could be asked for, empty when nothing went wrong
 */
record Publication(List<String> mailed, String notMailed) {

	/**
	 * Copies the list, so what was said cannot change afterwards
	 */
	Publication {
		mailed = List.copyOf(mailed);
	}

	/**
	 * What a server says that hands out the whole key at once
	 *
	 * @return a publication that waits for nothing
	 */
	static Publication complete()
	{
		return new Publication(List.of(), "");
	}
}
